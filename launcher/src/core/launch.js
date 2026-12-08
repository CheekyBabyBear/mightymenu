'use strict';
/**
 * Builds the JVM command line from a merged version JSON and starts the game.
 * The selected edition (NORMAL / NEXUS) is passed to the client mod through
 * -Dnexus.mode and a marker file in the instance directory.
 */
const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');
const paths = require('./paths');
const versions = require('./versions');
const loaders = require('./loaders');
const java = require('./java');
const config = require('./config');
const modrinth = require('./modrinth');
const pending = require('./pending');
const mods = require('./mods');
const clientUpdates = require('./clientUpdates');
const system = require('./system');
const { allowed } = require('./rules');
const log = require('./logger').scoped('launch');

const MODES = ['NORMAL', 'NEXUS'];

function substitute(str, vars) {
  return str.replace(/\$\{([^}]+)\}/g, (m, k) => (k in vars ? String(vars[k]) : m));
}

/** Flattens Mojang argument arrays (strings or {rules, value}) into strings. */
function flattenArgs(list, features) {
  const out = [];
  for (const a of list || []) {
    if (typeof a === 'string') out.push(a);
    else if (allowed(a.rules, features)) out.push(...(Array.isArray(a.value) ? a.value : [a.value]));
  }
  return out;
}

/** Pure function: returns { jvm, mainClass, game } so it can be unit tested. */
function buildArgs({ json, classpath, clientJar, nativesDir, logConfig, gameDir, account, memoryMb, minMemoryMb, extraJvm = [], extraGame = [], fullscreen = false, mode, width, height }) {
  const sep = process.platform === 'win32' ? ';' : ':';
  const cp = [...classpath, clientJar].filter((v, i, arr) => arr.indexOf(v) === i);
  const vars = {
    auth_player_name: account.name,
    version_name: json.id,
    game_directory: gameDir,
    assets_root: paths.assets(),
    game_assets: paths.assets(),
    assets_index_name: json.assetIndex ? json.assetIndex.id : json.assets,
    auth_uuid: account.id,
    auth_access_token: account.accessToken,
    auth_session: account.accessToken,
    clientid: account.clientId || '',
    auth_xuid: account.xuid || '',
    user_type: account.type === 'microsoft' ? 'msa' : 'legacy',
    user_properties: '{}',
    version_type: 'Nexus',
    natives_directory: nativesDir,
    launcher_name: 'nexus-launcher',
    launcher_version: '0.1.0',
    classpath: cp.join(sep),
    classpath_separator: sep,
    library_directory: paths.libraries(),
    resolution_width: width || 1280,
    resolution_height: height || 720,
  };
  const features = { is_demo_user: false, has_custom_resolution: Boolean(width && height) };
  let jvm;
  if (json.arguments && json.arguments.jvm) {
    jvm = flattenArgs(json.arguments.jvm, features).map((a) => substitute(a, vars));
  } else {
    jvm = [`-Djava.library.path=${nativesDir}`, '-cp', vars.classpath];
  }
  const pre = [`-Xmx${memoryMb}m`, `-Xms${Math.min(memoryMb, minMemoryMb || 1024)}m`, `-Dnexus.mode=${mode}`, '-Dnexus.launcher=1'];
  if (logConfig && json.logging && json.logging.client) pre.push(substitute(json.logging.client.argument, { path: logConfig }));
  let game;
  if (json.arguments && json.arguments.game) game = flattenArgs(json.arguments.game, features).map((a) => substitute(a, vars));
  else game = (json.minecraftArguments || '').split(' ').filter(Boolean).map((a) => substitute(a, vars));
  if (fullscreen) game.push('--fullscreen');
  return { jvm: [...pre, ...extraJvm, ...jvm], mainClass: json.mainClass, game: [...game, ...extraGame] };
}

/**
 * Vanilla's client log config prints log4j XML events (meant for launchers). This turns
 * them back into readable "[time] [thread/LEVEL] message" lines; other text passes through.
 */
class Log4jXml {
  constructor() { this.buf = ''; }
  push(chunk) {
    this.buf += chunk;
    let out = '';
    for (;;) {
      const start = this.buf.indexOf('<log4j:Event');
      if (start < 0) {
        // Keep only a trailing fragment that could still become "<log4j:Event".
        const lt = this.buf.lastIndexOf('<');
        const keep = lt >= 0 && '<log4j:Event'.startsWith(this.buf.slice(lt)) ? lt : this.buf.length;
        out += this.buf.slice(0, keep);
        this.buf = this.buf.slice(keep);
        break;
      }
      if (start > 0) { out += this.buf.slice(0, start); this.buf = this.buf.slice(start); }
      const end = this.buf.indexOf('</log4j:Event>');
      if (end < 0) break;
      const ev = this.buf.slice(0, end + 14);
      this.buf = this.buf.slice(end + 14);
      const attr = (n) => (new RegExp(`${n}="([^"]*)"`).exec(ev) || [])[1] || '';
      const msg = (/<log4j:Message><!\[CDATA\[([\s\S]*?)\]\]><\/log4j:Message>/.exec(ev) || [])[1] || '';
      const thr = (/<log4j:Throwable><!\[CDATA\[([\s\S]*?)\]\]><\/log4j:Throwable>/.exec(ev) || [])[1];
      const t = new Date(Number(attr('timestamp')) || Date.now()).toTimeString().slice(0, 8);
      out += `[${t}] [${attr('thread')}/${attr('level')}] ${msg}\n${thr ? `${thr}\n` : ''}`;
    }
    return out;
  }
}

/**
 * Minecraft versions that use the client jar built for another patch of the same line
 * (the jars declare these ranges in their fabric.mod.json).
 */
const SHARED_TARGETS = {
  '26.1': '26.1.2', '26.1.1': '26.1.2',
  '1.21.9': '1.21.10', '1.21.6': '1.21.8', '1.21.7': '1.21.8', '1.21': '1.21.1',
  '1.20.5': '1.20.6', '1.20.3': '1.20.4', '1.20': '1.20.1',
};

/** The Minecraft version whose client jar runs on mcVersion. */
function modTargetFor(mcVersion) { return SHARED_TARGETS[mcVersion] || mcVersion; }

/** Locates the bundled Nexus client mod for a Minecraft version. */
function bundledModFor(mcVersion) {
  mcVersion = modTargetFor(mcVersion);
  const candidates = [
    process.env.NEXUS_MOD_DIR,
    process.resourcesPath && path.join(process.resourcesPath, 'mod'),
    path.join(__dirname, '..', '..', 'resources', 'mod'),
  ].filter(Boolean);
  for (const dir of candidates) {
    if (!fs.existsSync(dir)) continue;
    const jar = fs.readdirSync(dir).find((f) => f.endsWith(`+mc${mcVersion}.jar`) && !f.includes('-sources'));
    if (jar) return path.join(dir, jar);
  }
  return null;
}

async function prepareNexusMod(inst, gameDir) {
  const modsDir = paths.ensureDir(path.join(gameDir, 'mods'));
  for (const f of fs.readdirSync(modsDir)) if (/^nexus-client-.*\.jar$/.test(f)) fs.rmSync(path.join(modsDir, f));
  const pick = clientUpdates.jarFor(inst.mcVersion, bundledModFor(inst.mcVersion));
  const jar = pick && pick.file;
  if (!jar) { log.warn(`No bundled Nexus mod for ${inst.mcVersion}; launching without it`); return false; }
  fs.copyFileSync(jar, path.join(modsDir, path.basename(jar)));
  if (!fs.readdirSync(modsDir).some((f) => /^fabric-api-/.test(f))) {
    await modrinth.installLatest('fabric-api', modsDir, { gameVersion: inst.mcVersion, loader: 'fabric' });
  }
  return true;
}

/**
 * Full launch pipeline. Returns the child process.
 * hooks: { progress({stage,done,total}), line(text, stream), exit({code, crashReport}) }
 */
async function launch({ instanceId, mode, account, hooks = {} }) {
  const progress = hooks.progress || (() => {});
  if (!MODES.includes(mode)) throw new Error(`Unknown mode ${mode}`);
  const inst = config.getInstance(instanceId);
  if (!inst) throw new Error('Choose an instance first');
  if (!account) throw new Error('Add an account first (Account page)');
  const settings = config.getSettings();
  const modeCfg = config.modeSettings(mode, settings);
  const gameDir = config.instanceDir(inst.id);
  const d = system.disk(paths.root());
  if (d && d.free < 500 * 1024 * 1024) throw new Error(`Not enough disk space: only ${Math.round(d.free / 1048576)} MB free`);

  // Bootstrap Java for loader installers that need it (NeoForge), using the vanilla requirement.
  progress({ stage: 'Preparing Java', done: 0, total: 1 });
  const vanilla = await versions.resolve(inst.mcVersion);
  const javaPath = await java.forVersion(vanilla, { javaPath: settings.javaPath }, progress);

  progress({ stage: `Installing ${inst.loader}`, done: 0, total: 1 });
  const versionId = await loaders.install(inst.loader, inst.mcVersion, inst.loaderVersion, javaPath.replace(/javaw\.exe$/i, 'java.exe'), (l) => hooks.line && hooks.line(l, 'installer'));
  const installed = await versions.install(versionId, progress);

  progress({ stage: 'Applying mod changes', done: 0, total: 1 });
  const pend = pending.apply(gameDir);
  if (hooks.line && (pend.applied || pend.errors.length)) hooks.line(`[Nexus] Applied ${pend.applied} queued mod change(s) from the in-game Mod Manager\n`, 'installer');

  const switched = mods.applyMode(inst.id, mode);
  if (switched && hooks.line) hooks.line(`[Nexus] Switched ${switched} mod(s) for ${mode} mode\n`, 'installer');
  const problems = mods.analyze(await mods.list(inst.id), inst.mcVersion).filter((p) => p.type === 'conflict' || p.type === 'duplicate');
  if (problems.length) throw new Error(`Mod conflict: ${problems[0].mod} ${problems[0].detail}. Fix it on the Mods page.`);

  if (inst.withNexus !== false && inst.loader === 'fabric') {
    progress({ stage: 'Installing Nexus Client', done: 0, total: 1 });
    await prepareNexusMod(inst, gameDir);
  }
  fs.writeFileSync(path.join(paths.ensureDir(path.join(gameDir, 'nexus')), 'launch-mode.txt'), mode);

  const memoryMb = Math.min(inst.memoryMb || modeCfg.memoryMb, system.maxSafeMemoryMb());
  const extraJvm = `${modeCfg.jvmArgs || ''} ${inst.jvmArgs || ''}`.trim().split(/\s+/).filter(Boolean);
  const extraGame = `${settings.gameArgs || ''} ${inst.gameArgs || ''}`.trim().split(/\s+/).filter(Boolean);
  const args = buildArgs({ ...installed, gameDir, account, memoryMb, minMemoryMb: settings.minMemoryMb, extraJvm, extraGame, fullscreen: settings.fullscreen, width: settings.width, height: settings.height, mode });
  const javaExe = await java.forVersion(installed.json, { javaPath: settings.javaPath }, progress);

  log.info(`Launching ${inst.name} (${versionId}) in ${mode} mode with ${javaExe}`);
  const started = Date.now();
  const child = spawn(javaExe, [...args.jvm, args.mainClass, ...args.game], { cwd: gameDir, detached: false });
  config.updateInstance(inst.id, { lastPlayed: started, lastMode: mode });
  config.setSettings({ lastInstance: inst.id, lastMode: mode });
  config.setModeSettings(mode, { instance: inst.id });

  const logFile = fs.createWriteStream(path.join(paths.ensureDir(path.join(gameDir, 'logs')), 'nexus-launch.log'));
  const tail = [];
  const xml = new Log4jXml();
  const onData = (stream) => (d) => {
    const s = stream === 'stdout' ? xml.push(String(d)) : String(d);
    if (!s) return;
    logFile.write(s);
    tail.push(s); if (tail.length > 400) tail.shift();
    if (hooks.line) hooks.line(s, stream);
  };
  child.stdout.on('data', onData('stdout'));
  child.stderr.on('data', onData('stderr'));
  child.on('exit', (code) => {
    logFile.end();
    let crashReport = null;
    if (code !== 0) {
      const crashDir = path.join(gameDir, 'crash-reports');
      if (fs.existsSync(crashDir)) {
        const recent = fs.readdirSync(crashDir).map((f) => path.join(crashDir, f)).filter((f) => fs.statSync(f).mtimeMs >= started).sort().pop();
        if (recent) crashReport = { file: recent, text: fs.readFileSync(recent, 'utf8') };
      }
      if (!crashReport) crashReport = { file: null, text: tail.join('') };
    }
    log.info(`Game exited with code ${code}`);
    if (hooks.exit) hooks.exit({ code, crashReport });
  });
  progress({ stage: 'Running', done: 1, total: 1 });
  return child;
}

module.exports = { Log4jXml, launch, buildArgs, flattenArgs, substitute, bundledModFor, modTargetFor, MODES };
