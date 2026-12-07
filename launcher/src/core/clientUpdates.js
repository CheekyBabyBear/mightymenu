'use strict';
/**
 * NEXUS CLIENT (the in-game mod) installation, updates and rollback.
 *
 * Feed (Settings > Updates > Client feed URL, https): { versions: [{ version, mc: ["1.21.11"],
 * url, sha512, notes, date }] }. An update is: detect -> show notes -> download -> verify sha512
 * -> back up the instance's configs -> switch the active version. Older versions stay on disk so
 * Rollback can switch back. User data (config/, nexus/, saves) is never overwritten: only the mod
 * jar in mods/ is swapped at launch.
 */
const fs = require('fs');
const path = require('path');
const http = require('./http');
const paths = require('./paths');
const config = require('./config');
const archive = require('./archive');
const { newer } = require('./updater');
const log = require('./logger').scoped('client-update');

const clientDir = () => path.join(paths.root(), 'client');
const stateFile = () => path.join(clientDir(), 'state.json');
const backupsDir = () => path.join(paths.root(), 'backups');

function state() { return config.readJson(stateFile(), { active: {}, history: {} }); }
function saveState(s) { config.writeJson(stateFile(), s); }

function parseJarName(file) {
  const m = /^nexus-client-(.+)\+mc(.+)\.jar$/.exec(file);
  return m ? { version: m[1], mc: m[2] } : null;
}

/** All client jars we can use: bundled with the launcher plus downloaded ones. */
function installed(bundledJar) {
  const out = [];
  if (bundledJar) { const p = parseJarName(path.basename(bundledJar)); if (p) out.push({ ...p, file: bundledJar, source: 'bundled' }); }
  if (fs.existsSync(clientDir())) {
    for (const v of fs.readdirSync(clientDir())) {
      const d = path.join(clientDir(), v);
      if (!fs.statSync(d).isDirectory()) continue;
      for (const f of fs.readdirSync(d)) { const p = parseJarName(f); if (p) out.push({ ...p, file: path.join(d, f), source: 'downloaded' }); }
    }
  }
  return out;
}

/** The jar to launch for a Minecraft version: the active choice if present, else the newest. */
function jarFor(mc, bundledJar) {
  const all = installed(bundledJar).filter((x) => x.mc === mc);
  if (!all.length) return null;
  const want = state().active[mc];
  const hit = all.find((x) => x.version === want);
  if (hit) return hit;
  return all.sort((a, b) => (newer(a.version, b.version) ? -1 : 1))[0];
}

async function check(feedUrl, mc, bundledJar) {
  const current = jarFor(mc, bundledJar);
  if (!feedUrl) return { available: false, current: current && current.version, reason: 'No client update feed configured' };
  if (!/^https:\/\//.test(feedUrl)) throw new Error('Client feed must use https');
  const feed = await http.getJson(feedUrl);
  const cands = (feed.versions || []).filter((v) => Array.isArray(v.mc) && v.mc.includes(mc) && v.url && v.version);
  cands.sort((a, b) => (newer(a.version, b.version) ? -1 : 1));
  const latest = cands[0];
  if (!latest || (current && !newer(latest.version, current.version))) return { available: false, current: current && current.version, latest: latest && latest.version };
  return { available: true, current: current && current.version, latest: latest.version, notes: latest.notes || '', date: latest.date || '', url: latest.url, sha512: latest.sha512 || null, mc };
}

/** Zips an instance's settings (config/, nexus/, options.txt, servers.dat). Never includes saves. */
async function backupInstance(instanceId, label = 'manual') {
  const base = config.instanceDir(instanceId);
  const files = [];
  const walk = (rel) => {
    const full = path.join(base, rel);
    if (!fs.existsSync(full)) return;
    const st = fs.statSync(full);
    if (st.isDirectory()) { for (const f of fs.readdirSync(full)) walk(path.join(rel, f)); return; }
    if (st.size > 20 * 1024 * 1024 || /[\\/]backups[\\/]/.test(rel)) return;
    files.push({ name: rel.replace(/\\/g, '/'), path: full });
  };
  ['config', 'nexus', 'options.txt', 'servers.dat'].forEach(walk);
  const stamp = new Date().toISOString().replace(/[:T]/g, '-').slice(0, 19);
  const out = path.join(paths.ensureDir(backupsDir()), `${instanceId}-${stamp}-${label}.zip`);
  await archive.createZip(out, files);
  return { file: out, count: files.length };
}

function listBackups(instanceId) {
  if (!fs.existsSync(backupsDir())) return [];
  return fs.readdirSync(backupsDir()).filter((f) => f.startsWith(`${instanceId}-`) && f.endsWith('.zip')).sort().reverse()
    .map((f) => ({ file: f, size: fs.statSync(path.join(backupsDir(), f)).size }));
}

/** Restores a backup into its instance after taking a safety backup of the current state. */
async function restoreBackup(instanceId, file) {
  const zip = paths.safeJoin(backupsDir(), file);
  if (!path.basename(zip).startsWith(`${instanceId}-`)) throw new Error('Backup belongs to another installation');
  await backupInstance(instanceId, 'before-restore');
  const allowed = (rel) => /^(config\/|nexus\/|options\.txt$|servers\.dat$)/.test(rel);
  const written = await archive.extract(zip, config.instanceDir(instanceId), { filter: allowed });
  return { restored: written.length };
}

async function install(info, { instanceIds = [], progress = () => {} } = {}) {
  if (!info || !info.url || !info.version) throw new Error('No update selected');
  if (!info.sha512) throw new Error('This update has no checksum; refusing to install it.');
  if (!/^https:\/\//.test(info.url)) throw new Error('Update URL must use https');
  for (const id of instanceIds) { progress({ stage: `Backing up ${id}`, done: 0, total: 1 }); await backupInstance(id, `before-${info.version}`); }
  const dest = path.join(clientDir(), info.version, `nexus-client-${info.version}+mc${info.mc}.jar`);
  progress({ stage: `Downloading Nexus Client ${info.version}`, done: 0, total: 1 });
  await http.download(info.url, dest, { sha512: info.sha512 });
  const s = state();
  const prev = s.active[info.mc] || null;
  s.history[info.mc] = [...(s.history[info.mc] || []).filter((v) => v !== prev && v !== info.version), ...(prev ? [prev] : [])].slice(-5);
  s.active[info.mc] = info.version;
  saveState(s);
  log.info(`Nexus Client ${info.version} installed for ${info.mc} (previous: ${prev || 'bundled'})`);
  return { version: info.version, previous: prev };
}

/** Switches to a specific installed version (used for rollback). */
function activate(mc, version, bundledJar) {
  if (!installed(bundledJar).some((x) => x.mc === mc && x.version === version)) throw new Error(`Version ${version} is not installed`);
  const s = state();
  const prev = s.active[mc];
  if (prev && prev !== version) s.history[mc] = [...(s.history[mc] || []).filter((v) => v !== prev && v !== version), prev].slice(-5);
  s.active[mc] = version;
  saveState(s);
  return { active: version, previous: prev || null };
}

function rollback(mc, bundledJar) {
  const s = state();
  const hist = (s.history[mc] || []).slice();
  const all = installed(bundledJar).filter((x) => x.mc === mc);
  while (hist.length) {
    const v = hist.pop();
    if (all.some((x) => x.version === v)) return activate(mc, v, bundledJar);
  }
  const current = jarFor(mc, bundledJar);
  const other = all.filter((x) => !current || x.version !== current.version).sort((a, b) => (newer(a.version, b.version) ? -1 : 1))[0];
  if (!other) throw new Error('No earlier version to roll back to');
  return activate(mc, other.version, bundledJar);
}

module.exports = { installed, jarFor, check, install, activate, rollback, backupInstance, listBackups, restoreBackup, parseJarName };
