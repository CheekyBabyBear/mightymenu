'use strict';
/** IPC surface between the renderer and the launcher core. Every handler validates its input. */
const { ipcMain, shell, dialog, safeStorage, app } = require('electron');
const fs = require('fs');
const path = require('path');
const paths = require('../core/paths');
const config = require('../core/config');
const versions = require('../core/versions');
const loaders = require('../core/loaders');
const auth = require('../core/auth');
const launcher = require('../core/launch');
const modrinth = require('../core/modrinth');
const packs = require('../core/packs/detect');
const nexuspack = require('../core/packs/nexuspack');
const mrpack = require('../core/packs/mrpack');
const updater = require('../core/updater');
const errors = require('../core/errors');
const system = require('../core/system');
const news = require('../core/news');
const skins = require('../core/skins');
const mods = require('../core/mods');
const baritone = require('../core/baritone');
const accountSwitcher = require('../core/accountSwitcher');
const discord = require('../core/discord');
const clientUpdates = require('../core/clientUpdates');
const java = require('../core/java');
const http = require('../core/http');
const { onLog } = require('../core/logger');
const log = require('../core/logger').scoped('ipc');

let running = null;
let runningInfo = null;
let signInAbort = null;

function str(v, name, max = 300) {
  if (typeof v !== 'string' || v.length > max) throw new Error(`Invalid ${name}`);
  return v;
}

function register(win) {
  const send = (ch, data) => { if (!win.isDestroyed()) win.webContents.send(ch, data); };
  onLog((e) => send('log', e));

  if (safeStorage.isEncryptionAvailable()) {
    auth.setCipher({ encrypt: (s) => safeStorage.encryptString(s), decrypt: (b) => safeStorage.decryptString(b) });
  } else {
    log.warn('OS encryption unavailable: Microsoft accounts will not be saved between sessions');
    auth.load();
  }

  const handle = (ch, fn) => ipcMain.handle(ch, async (_e, ...args) => {
    try { return { ok: true, data: await fn(...args) }; } catch (err) {
      log.error(`${ch} failed`, err);
      const f = errors.friendly(err);
      return { ok: false, error: f.message, title: f.title, hint: f.hint };
    }
  });

  // ---- app / settings ----
  handle('app:info', () => ({ version: app.getVersion(), dataDir: paths.root(), platform: process.platform, running: Boolean(running) }));
  handle('settings:get', () => config.getSettings());
  handle('settings:set', (patch) => {
    const blocked = ['modes'];
    const clean = Object.fromEntries(Object.entries(patch || {}).filter(([k]) => config.SETTING_KEYS.includes(k) && !blocked.includes(k)));
    for (const [k, v] of Object.entries(clean)) {
      const def = config.DEFAULTS[k];
      if (def !== null && typeof def !== typeof v && !(def === null)) delete clean[k];
      else if (typeof v === 'string' && v.length > 2000) delete clean[k];
    }
    if (clean.downloadDir && !path.isAbsolute(clean.downloadDir)) throw new Error('Download location must be a full folder path');
    if ('openAtLogin' in clean && app.isPackaged) app.setLoginItemSettings({ openAtLogin: Boolean(clean.openAtLogin), args: clean.openAtLogin ? ['--hidden'] : [] });
    const next = config.setSettings(clean);
    refreshPresence();
    return next;
  });
  handle('settings:mode', (mode, patch) => config.setModeSettings(str(mode, 'mode', 10), patch || {}));
  handle('settings:modeGet', (mode) => config.modeSettings(str(mode, 'mode', 10)));
  handle('settings:reset', () => { const s = config.resetSettings(); refreshPresence(); return s; });
  handle('app:openLogs', () => shell.openPath(paths.ensureDir(paths.logs())));
  handle('dialog:folder', async () => {
    const r = await dialog.showOpenDialog(win, { properties: ['openDirectory', 'createDirectory'] });
    return r.canceled ? null : r.filePaths[0];
  });
  handle('dialog:file', async (kind) => {
    const filters = { jar: [{ name: 'Mod jar', extensions: ['jar'] }], png: [{ name: 'Skin (PNG)', extensions: ['png'] }] }[kind];
    if (!filters) throw new Error('Unknown file type');
    const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters });
    return r.canceled ? null : r.filePaths[0];
  });
  handle('download:cancel', () => { http.cancelAll(); return true; });

  // ---- system / performance ----
  handle('system:info', async () => {
    const s = config.getSettings();
    const mode = s.lastMode;
    let javaVersion = null;
    if (s.javaPath) javaVersion = java.probe(s.javaPath);
    return system.snapshot(paths.root(), { allocatedMb: config.modeSettings(mode, s).memoryMb, javaVersion, running: Boolean(running) });
  });
  handle('java:probe', (p) => ({ major: java.probe(str(p, 'path', 1000)) }));

  // ---- news ----
  handle('news:get', () => news.load(config.getSettings().newsUrl));
  handle('app:openDataDir', () => shell.openPath(paths.root()));
  handle('app:openPath', (p) => {
    const full = path.resolve(str(p, 'path', 1000));
    if (!full.startsWith(path.resolve(paths.root()))) throw new Error('Path outside data directory');
    return shell.openPath(full);
  });
  handle('dialog:javaPath', async () => {
    const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: process.platform === 'win32' ? [{ name: 'Java', extensions: ['exe'] }] : [] });
    return r.canceled ? null : r.filePaths[0];
  });

  // ---- versions ----
  handle('versions:manifest', async () => {
    const m = await versions.getManifest();
    return { latest: m.latest, versions: m.versions.map((v) => ({ id: v.id, type: v.type, releaseTime: v.releaseTime })) };
  });
  handle('versions:installed', () => versions.listInstalled());
  handle('versions:loaders', async (loader, game) => {
    str(game, 'game', 40);
    if (loader === 'fabric') return (await loaders.fabricLoaders(game)).slice(0, 30);
    if (loader === 'neoforge') return (await loaders.neoforgeVersions(game)).slice(0, 30).map((v) => ({ version: v, stable: !v.includes('beta') }));
    return [];
  });
  handle('versions:install', async (id) => {
    str(id, 'version', 80);
    return (await versions.install(id, (p) => send('progress', p))).json.id;
  });

  // ---- instances ----
  handle('instances:list', () => config.listInstances());
  handle('instances:create', (o) => config.createInstance({ name: str(o.name, 'name', 60), mcVersion: str(o.mcVersion, 'version', 40), loader: str(o.loader, 'loader', 20), loaderVersion: o.loaderVersion || null }));
  handle('instances:update', (id, patch) => {
    const allowed = ['name', 'memoryMb', 'jvmArgs', 'gameArgs', 'withNexus', 'loaderVersion'];
    return config.updateInstance(str(id, 'id', 80), Object.fromEntries(Object.entries(patch || {}).filter(([k]) => allowed.includes(k))));
  });
  handle('instances:delete', (id) => config.deleteInstance(str(id, 'id', 80)));
  handle('instances:open', (id) => shell.openPath(config.instanceDir(str(id, 'id', 80))));
  handle('instances:mods', (id) => {
    const dir = path.join(config.instanceDir(str(id, 'id', 80)), 'mods');
    if (!fs.existsSync(dir)) return [];
    return fs.readdirSync(dir).filter((f) => /\.jar(\.disabled)?$/.test(f)).map((f) => ({ file: f, enabled: !f.endsWith('.disabled'), size: fs.statSync(path.join(dir, f)).size }));
  });
  handle('instances:toggleMod', (id, file) => {
    const dir = path.join(config.instanceDir(str(id, 'id', 80)), 'mods');
    const src = paths.safeJoin(dir, str(file, 'file', 200));
    const dest = file.endsWith('.disabled') ? src.slice(0, -'.disabled'.length) : `${src}.disabled`;
    fs.renameSync(src, dest);
    return true;
  });
  handle('instances:removeMod', (id, file) => {
    const dir = path.join(config.instanceDir(str(id, 'id', 80)), 'mods');
    fs.rmSync(paths.safeJoin(dir, str(file, 'file', 200)));
    return true;
  });
  handle('instances:verify', (id) => mrpack.verify(str(id, 'id', 80)));
  handle('instances:crash', (id) => {
    const dir = path.join(config.instanceDir(str(id, 'id', 80)), 'crash-reports');
    if (!fs.existsSync(dir)) return [];
    return fs.readdirSync(dir).sort().reverse().slice(0, 20).map((f) => ({ file: f, text: fs.readFileSync(path.join(dir, f), 'utf8').slice(0, 200000) }));
  });

  // ---- mods (Modrinth) ----
  handle('mods:search', (q, game, loader, type) => modrinth.search(str(q || '', 'query', 100), { gameVersion: game, loader, type: type || 'mod' }));
  handle('mods:install', async (id, slug) => {
    const inst = config.getInstance(str(id, 'id', 80));
    if (!inst) throw new Error('No instance');
    const folder = { mod: 'mods', resourcepack: 'resourcepacks', shader: 'shaderpacks' };
    const project = await require('../core/http').getJson(`${modrinth.API}/project/${encodeURIComponent(str(slug, 'slug', 100))}`);
    const dir = paths.ensureDir(path.join(config.instanceDir(inst.id), folder[project.project_type] || 'mods'));
    const r = await modrinth.installLatest(slug, dir, { gameVersion: inst.mcVersion, loader: project.project_type === 'mod' ? inst.loader : undefined });
    return path.basename(r.dest);
  });

  // ---- packs ----
  handle('packs:pick', async () => {
    const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: [{ name: 'Modpacks', extensions: ['nexuspack', 'mrpack', 'dawnpack', 'zip'] }] });
    return r.canceled ? null : r.filePaths[0];
  });
  handle('packs:inspect', (file) => packs.inspect(str(file, 'file', 1000)));
  handle('packs:install', async (file, name, choice) => {
    const c = choice && typeof choice === 'object' ? { mcVersion: choice.mcVersion ? str(choice.mcVersion, 'mcVersion', 32) : undefined, loader: choice.loader ? str(choice.loader, 'loader', 16) : undefined } : {};
    const r = await packs.install(str(file, 'file', 1000), { name: name || undefined, choice: c, progress: (p) => send('progress', p) });
    return { format: r.format, instance: r.instance, report: r.report || null };
  });
  handle('packs:convert', async (file) => {
    const src = str(file, 'file', 1000);
    const r = await dialog.showSaveDialog(win, { defaultPath: path.basename(src).replace(/\.(mrpack|zip|dawnpack)$/i, '') + '.nexuspack', filters: [{ name: 'NexusPack', extensions: ['nexuspack'] }] });
    if (r.canceled) return null;
    return (await nexuspack.fromMrpack(src, r.filePath)).file;
  });
  handle('packs:create', async (id, opts) => {
    const inst = config.getInstance(str(id, 'id', 80));
    const r = await dialog.showSaveDialog(win, { defaultPath: `${(opts && opts.id) || inst.id}-${(opts && opts.version) || '1.0.0'}.nexuspack`, filters: [{ name: 'NexusPack', extensions: ['nexuspack'] }] });
    if (r.canceled) return null;
    let icon = null;
    if (opts && opts.pickIcon) {
      const ir = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: [{ name: 'PNG', extensions: ['png'] }] });
      if (!ir.canceled) icon = ir.filePaths[0];
    }
    const res = await nexuspack.create(inst.id, { ...opts, icon, out: r.filePath });
    return { file: res.file, embedded: res.embedded, remote: res.remote };
  });

  // ---- accounts ----
  handle('auth:list', () => auth.list());
  handle('auth:offline', (name) => auth.addOffline(str(name, 'name', 16)));
  handle('auth:select', (id) => auth.select(str(id, 'id', 64)));
  handle('auth:remove', (id) => auth.remove(str(id, 'id', 64)));
  handle('auth:microsoft', async () => {
    const clientId = config.getSettings().msaClientId;
    const dc = await auth.startDeviceCode(clientId);
    send('auth:code', { code: dc.user_code, url: dc.verification_uri, message: dc.message });
    shell.openExternal(dc.verification_uri);
    signInAbort = new AbortController();
    try { return await auth.pollDeviceCode(clientId, dc, { signal: signInAbort.signal }); } finally { signInAbort = null; }
  });
  handle('auth:cancel', () => { if (signInAbort) signInAbort.abort(); return true; });
  handle('auth:verify', (id) => auth.verify(str(id, 'id', 64)));

  // ---- skins ----
  const msAccount = async (id) => { const a = auth.getFull(str(id, 'id', 64)); if (!a) throw new Error('No account'); return auth.ensureFresh(a); };
  handle('skins:list', () => skins.list());
  handle('skins:add', (file, name, variant) => skins.add(str(file, 'file', 1000), name ? str(name, 'name', 40) : undefined, variant));
  handle('skins:update', (id, patch) => skins.update(str(id, 'id', 20), patch || {}));
  handle('skins:remove', (id) => skins.remove(str(id, 'id', 20)));
  handle('skins:apply', async (accountId, skinId) => skins.apply(await msAccount(accountId), str(skinId, 'id', 20)));
  handle('skins:reset', async (accountId) => skins.reset(await msAccount(accountId)));
  handle('skins:current', async (accountId) => {
    const a = auth.getFull(str(accountId, 'id', 64));
    if (!a || a.type !== 'microsoft') return null;
    try { return await skins.current(await auth.ensureFresh(a)); } catch { const c = skins.cached(a.id); return c ? { data: c, variant: 'classic' } : null; }
  });
  handle('skins:cached', (accountId) => skins.cached(str(accountId, 'id', 64)));

  // ---- launcher-side mod manager ----
  handle('mods:list', async (id) => {
    const inst = config.getInstance(str(id, 'id', 80));
    if (!inst) throw new Error('No instance');
    const list = await mods.list(inst.id);
    return { mods: list.map((m) => ({ ...m, normal: mods.isOnInMode(inst, 'NORMAL', m.base), nexus: mods.isOnInMode(inst, 'NEXUS', m.base) })), problems: mods.analyze(list.map((m) => ({ ...m, enabled: true })), inst.mcVersion), profiles: Object.keys(mods.profiles(inst.id)) };
  });
  handle('mods:setMode', (id, mode, base, on) => { mods.setModeEnabled(str(id, 'id', 80), str(mode, 'mode', 10), str(base, 'file', 200), Boolean(on)); return true; });
  handle('mods:import', (id, file) => mods.importJar(str(id, 'id', 80), str(file, 'file', 1000)));
  handle('mods:updates', (id) => mods.checkUpdates(str(id, 'id', 80)));
  handle('mods:applyUpdate', (id, upd) => mods.applyUpdate(str(id, 'id', 80), upd));
  handle('mods:saveProfile', (id, name) => mods.saveProfile(str(id, 'id', 80), str(name, 'name', 32)));
  handle('mods:applyProfile', (id, name) => mods.applyProfile(str(id, 'id', 80), str(name, 'name', 32)));
  handle('mods:deleteProfile', (id, name) => mods.deleteProfile(str(id, 'id', 80), str(name, 'name', 32)));
  handle('mods:fabricApi', async (id) => {
    const inst = config.getInstance(str(id, 'id', 80));
    const list = await mods.list(inst.id);
    const fa = list.find((m) => m.meta && m.meta.id === 'fabric-api');
    let latest = null;
    try { const v = await modrinth.projectVersions('fabric-api', { gameVersion: inst.mcVersion, loader: 'fabric' }); latest = v[0] ? v[0].version_number : null; } catch { /* offline */ }
    return { installed: fa ? fa.meta.version : null, file: fa ? fa.file : null, latest };
  });
  handle('mods:installFabricApi', async (id) => {
    const inst = config.getInstance(str(id, 'id', 80));
    const dir = paths.ensureDir(path.join(config.instanceDir(inst.id), 'mods'));
    const old = (await mods.list(inst.id)).find((m) => m.meta && m.meta.id === 'fabric-api');
    const r = await modrinth.installLatest('fabric-api', dir, { gameVersion: inst.mcVersion, loader: 'fabric' });
    if (old && path.join(dir, old.file) !== r.dest) fs.rmSync(path.join(dir, old.file), { force: true });
    return path.basename(r.dest);
  });

  // ---- Nexus Client versions, updates, rollback, backups ----
  const bundled = (mc) => launcher.bundledModFor(mc);
  handle('client:versions', (mc) => {
    const m = str(mc, 'mc', 20);
    const active = clientUpdates.jarFor(m, bundled(m));
    return { installed: clientUpdates.installed(bundled(m)).filter((x) => x.mc === m).map(({ file, ...rest }) => rest), active: active ? active.version : null };
  });
  handle('client:check', (mc) => clientUpdates.check(config.getSettings().clientFeedUrl, str(mc, 'mc', 20), bundled(mc)));
  handle('client:install', async (info) => {
    const ids = config.listInstances().filter((i) => i.mcVersion === info.mc && i.withNexus !== false).map((i) => i.id);
    return clientUpdates.install(info, { instanceIds: ids, progress: (p) => send('progress', p) });
  });
  handle('client:activate', (mc, version) => clientUpdates.activate(str(mc, 'mc', 20), str(version, 'version', 40), bundled(mc)));
  handle('client:rollback', (mc) => clientUpdates.rollback(str(mc, 'mc', 20), bundled(mc)));
  handle('backups:list', (id) => clientUpdates.listBackups(str(id, 'id', 80)));
  handle('backups:create', (id) => clientUpdates.backupInstance(str(id, 'id', 80)));
  handle('backups:restore', (id, file) => clientUpdates.restoreBackup(str(id, 'id', 80), str(file, 'file', 200)));
  handle('backups:open', () => shell.openPath(paths.ensureDir(path.join(paths.root(), 'backups'))));

  // ---- In-Game Account Switcher (Microsoft sign-in in game) ----
  handle('ias:status', (id) => {
    const inst = config.getInstance(str(id, 'id', 80));
    return { installed: accountSwitcher.installedIn(path.join(config.instanceDir(inst.id), 'mods')), supported: ['fabric', 'quilt'].includes(inst.loader), prompt: config.getSettings().accountSwitcherPrompt };
  });
  handle('ias:install', (id) => {
    const inst = config.getInstance(str(id, 'id', 80));
    return accountSwitcher.install(path.join(config.instanceDir(inst.id), 'mods'), inst.mcVersion, inst.loader);
  });

  // ---- Baritone ----
  handle('baritone:status', (id) => {
    const inst = config.getInstance(str(id, 'id', 80));
    return { installed: baritone.installedIn(path.join(config.instanceDir(inst.id), 'mods')), prompt: config.getSettings().baritonePrompt };
  });
  handle('baritone:install', (id) => {
    const inst = config.getInstance(str(id, 'id', 80));
    return baritone.install(path.join(config.instanceDir(inst.id), 'mods'), inst.mcVersion);
  });

  // ---- launch ----
  handle('game:launch', async (instanceId, mode) => {
    if (running) throw new Error('The game is already running');
    if (!launcher.MODES.includes(mode)) throw new Error('Pick NORMAL or NEXUS first');
    let account = auth.selectedFull();
    if (!account) throw new Error('Add an account on the Account page first');
    account = await auth.ensureFresh(account);
    running = await launcher.launch({
      instanceId: str(instanceId, 'instance', 80), mode, account,
      hooks: {
        progress: (p) => send('progress', p),
        line: (text, stream) => send('game:log', { text, stream }),
        exit: (r) => {
          running = null; runningInfo = null;
          send('game:exit', r);
          const st = config.getSettings();
          if (st.launchBehavior !== 'keep' || st.closeOnLaunch) { win.show(); win.restore(); }
          refreshPresence();
        },
      },
    });
    const inst = config.getInstance(instanceId);
    runningInfo = { version: inst && inst.mcVersion, mode, start: Date.now() };
    send('game:started', { pid: running.pid, mode });
    const st = config.getSettings();
    if (st.launchBehavior === 'hide' || st.closeOnLaunch) win.hide();
    else if (st.launchBehavior === 'minimize') win.minimize();
    refreshPresence();
    return { pid: running.pid };
  });
  handle('game:kill', () => { if (running) running.kill(); return true; });

  function refreshPresence() {
    const st = config.getSettings();
    const inst = config.getInstance(st.lastInstance || '') || {};
    discord.update(st, runningInfo ? { ...runningInfo, inGame: true } : { version: inst.mcVersion, mode: st.lastMode, inGame: false }).catch(() => {});
  }
  handle('discord:status', async () => {
    const st = config.getSettings();
    const inst = config.getInstance(st.lastInstance || '') || {};
    return discord.update(st, runningInfo ? { ...runningInfo, inGame: true } : { version: inst.mcVersion, mode: st.lastMode, inGame: false });
  });
  refreshPresence();

  // ---- updates ----
  handle('update:check', () => updater.check(config.getSettings().updateUrl, app.getVersion()));
}

module.exports = { register };
