'use strict';
/**
 * Launcher-side mod manager for an installation: reads fabric.mod.json from each jar, checks
 * dependencies and conflicts, imports jars, checks Modrinth for updates (by SHA-1, verified by
 * SHA-512 on install), named mod profiles, and per-mode enable lists so NORMAL and NEXUS can run
 * different mods from the same installation without touching each other.
 */
const fs = require('fs');
const path = require('path');
const yauzl = require('yauzl');
const http = require('./http');
const paths = require('./paths');
const config = require('./config');
const modrinth = require('./modrinth');
const log = require('./logger').scoped('mods');

const BUILTIN = new Set(['minecraft', 'java', 'fabricloader', 'fabric', 'quilt_loader']);
const modsDir = (id) => path.join(config.instanceDir(id), 'mods');
const baseName = (f) => f.replace(/\.disabled$/, '');

/** Reads one entry from a zip, stopping as soon as it is found. */
function readZipEntry(file, name, maxBytes = 512 * 1024) {
  return new Promise((resolve) => {
    yauzl.open(file, { lazyEntries: true, autoClose: true }, (err, zip) => {
      if (err) return resolve(null);
      let done = false;
      const finish = (v) => { if (!done) { done = true; try { zip.close(); } catch { /* ignore */ } resolve(v); } };
      zip.on('entry', (e) => {
        if (e.fileName !== name) return zip.readEntry();
        if (e.uncompressedSize > maxBytes) return finish(null);
        zip.openReadStream(e, (er, s) => {
          if (er) return finish(null);
          const chunks = [];
          s.on('data', (c) => chunks.push(c));
          s.on('end', () => finish(Buffer.concat(chunks)));
          s.on('error', () => finish(null));
        });
      });
      zip.on('end', () => finish(null));
      zip.on('error', () => finish(null));
      zip.readEntry();
    });
  });
}

async function meta(file) {
  const raw = await readZipEntry(file, 'fabric.mod.json');
  if (!raw) return null;
  try {
    // fabric.mod.json allows raw newlines inside strings in practice; strip control chars first.
    const j = JSON.parse(raw.toString('utf8').replace(/[\u0000-\u0008\u000b\u000c\u000e-\u001f]/g, ' '));
    const deps = (o) => (o && typeof o === 'object' ? o : {});
    const authors = (j.authors || []).map((a) => (typeof a === 'string' ? a : a && a.name)).filter(Boolean);
    return {
      id: String(j.id || ''), name: String(j.name || j.id || ''), version: String(j.version || ''),
      description: String(j.description || '').slice(0, 600), authors,
      depends: deps(j.depends), breaks: { ...deps(j.breaks), ...deps(j.conflicts) },
      provides: Array.isArray(j.provides) ? j.provides.map(String) : [],
      environment: j.environment || '*',
    };
  } catch { return null; }
}

async function list(instanceId) {
  const dir = modsDir(instanceId);
  if (!fs.existsSync(dir)) return [];
  const files = fs.readdirSync(dir).filter((f) => /\.jar(\.disabled)?$/i.test(f));
  const out = [];
  for (const f of files) {
    const full = path.join(dir, f);
    const m = await meta(full);
    out.push({ file: f, base: baseName(f), enabled: !f.endsWith('.disabled'), size: fs.statSync(full).size, meta: m });
  }
  return out.sort((a, b) => (a.meta?.name || a.file).localeCompare(b.meta?.name || b.file));
}

/** Pure: finds missing dependencies, conflicts and Minecraft-version mismatches. */
function analyze(mods, mcVersion) {
  const enabled = mods.filter((m) => m.enabled && m.meta);
  const present = new Set();
  for (const m of enabled) { present.add(m.meta.id); m.meta.provides.forEach((p) => present.add(p)); }
  const hasFabricApi = present.has('fabric-api') || present.has('fabric');
  const problems = [];
  for (const m of enabled) {
    for (const [dep, range] of Object.entries(m.meta.depends)) {
      if (dep === 'minecraft') {
        const r = Array.isArray(range) ? range.join(' ') : String(range);
        const mm = mcVersion.split('.').slice(0, 2).join('.');
        if (r !== '*' && !r.includes(mcVersion) && !r.includes(mm)) problems.push({ type: 'version', mod: m.meta.name, file: m.file, detail: `made for Minecraft ${r}, this installation is ${mcVersion}` });
        continue;
      }
      if (BUILTIN.has(dep)) continue;
      if (dep.startsWith('fabric-') && hasFabricApi) continue;
      if (!present.has(dep)) problems.push({ type: 'missing', mod: m.meta.name, file: m.file, detail: `needs "${dep}"${range && range !== '*' ? ` (${Array.isArray(range) ? range.join(' or ') : range})` : ''}` });
    }
    for (const bad of Object.keys(m.meta.breaks)) {
      const other = enabled.find((o) => o !== m && (o.meta.id === bad || o.meta.provides.includes(bad)));
      if (other) problems.push({ type: 'conflict', mod: m.meta.name, file: m.file, detail: `conflicts with ${other.meta.name}` });
    }
  }
  const ids = {};
  for (const m of enabled) (ids[m.meta.id] = ids[m.meta.id] || []).push(m);
  for (const [id, arr] of Object.entries(ids)) if (arr.length > 1) problems.push({ type: 'duplicate', mod: arr[0].meta.name, file: arr[1].file, detail: `${arr.length} copies of "${id}" are enabled` });
  return problems;
}

async function importJar(instanceId, src) {
  if (!/\.jar$/i.test(src)) throw new Error('Only .jar mod files can be imported');
  const m = await meta(src);
  if (!m) throw new Error('This file is not a Fabric mod (no fabric.mod.json inside)');
  const dest = path.join(paths.ensureDir(modsDir(instanceId)), path.basename(src));
  if (fs.existsSync(dest)) throw new Error(`${path.basename(src)} is already installed`);
  fs.copyFileSync(src, dest);
  log.info(`Imported ${path.basename(src)} into ${instanceId}`);
  return { file: path.basename(dest), meta: m };
}

async function checkUpdates(instanceId) {
  const inst = config.getInstance(instanceId);
  const mods = await list(instanceId);
  const byHash = {};
  for (const m of mods) byHash[await http.hashFile(path.join(modsDir(instanceId), m.file), 'sha1')] = m;
  const hashes = Object.keys(byHash);
  if (!hashes.length) return [];
  const res = await http.postJson(`${modrinth.API}/version_files/update`, { hashes, algorithm: 'sha1', loaders: [inst.loader], game_versions: [inst.mcVersion] });
  const out = [];
  for (const [hash, v] of Object.entries(res)) {
    const file = (v.files || []).find((f) => f.primary) || (v.files || [])[0];
    if (!file || file.hashes.sha1 === hash) continue;
    out.push({ file: byHash[hash].file, name: byHash[hash].meta?.name || byHash[hash].file, current: byHash[hash].meta?.version, latest: v.version_number, url: file.url, filename: file.filename, sha512: file.hashes.sha512, size: file.size });
  }
  return out;
}

async function applyUpdate(instanceId, upd) {
  if (!upd || !/^https:\/\/cdn\.modrinth\.com\//.test(upd.url) || !upd.sha512) throw new Error('Refusing an update that is not a verified Modrinth download');
  const dir = modsDir(instanceId);
  const oldFull = paths.safeJoin(dir, upd.file);
  const dest = paths.safeJoin(dir, path.basename(upd.filename));
  await http.download(upd.url, dest, { sha512: upd.sha512, size: upd.size });
  if (oldFull !== dest) fs.rmSync(oldFull, { force: true });
  return path.basename(dest);
}

// ---- named mod profiles ----
const profFile = (id) => path.join(config.instanceDir(id), 'nexus-mod-profiles.json');
function profiles(id) { return config.readJson(profFile(id), {}); }
async function saveProfile(id, name) {
  if (!/^[\w \-]{1,32}$/.test(name)) throw new Error('Profile names: letters, digits, spaces, _ and -');
  const p = profiles(id);
  p[name] = (await list(id)).filter((m) => m.enabled).map((m) => m.base);
  config.writeJson(profFile(id), p);
  return p;
}
function deleteProfile(id, name) { const p = profiles(id); delete p[name]; config.writeJson(profFile(id), p); return p; }
function applyEnabledSet(id, enabledBases) {
  const dir = modsDir(id);
  if (!fs.existsSync(dir)) return 0;
  let changed = 0;
  for (const f of fs.readdirSync(dir).filter((x) => /\.jar(\.disabled)?$/i.test(x))) {
    const base = baseName(f), want = enabledBases.has(base), is = !f.endsWith('.disabled');
    if (want === is) continue;
    fs.renameSync(path.join(dir, f), path.join(dir, want ? base : `${base}.disabled`));
    changed++;
  }
  return changed;
}
async function applyProfile(id, name) {
  const p = profiles(id)[name];
  if (!p) throw new Error('No such profile');
  return applyEnabledSet(id, new Set(p));
}

// ---- per-mode enable lists ----
/** Mods off by default in NORMAL mode (automation belongs to NEXUS). */
const NORMAL_OFF = [/^baritone/i];

function modeDisabled(inst, mode) {
  const mm = (inst.modeMods || {})[mode];
  if (mm && Array.isArray(mm.disabled)) return new Set(mm.disabled);
  return null;
}

function isOnInMode(inst, mode, base) {
  const set = modeDisabled(inst, mode);
  if (set) return !set.has(base);
  return !(mode === 'NORMAL' && NORMAL_OFF.some((re) => re.test(base)));
}

function setModeEnabled(id, mode, base, on) {
  const inst = config.getInstance(id);
  const mods = fs.existsSync(modsDir(id)) ? fs.readdirSync(modsDir(id)).filter((x) => /\.jar(\.disabled)?$/i.test(x)).map(baseName) : [];
  const set = modeDisabled(inst, mode) || new Set(mods.filter((b) => !isOnInMode(inst, mode, b)));
  if (on) set.delete(base); else set.add(base);
  const modeMods = { ...(inst.modeMods || {}), [mode]: { disabled: [...set] } };
  return config.updateInstance(id, { modeMods });
}

/** Called right before launch: enables exactly the mods that are on for this mode. */
function applyMode(id, mode) {
  const inst = config.getInstance(id);
  const dir = modsDir(id);
  if (!fs.existsSync(dir)) return 0;
  const bases = fs.readdirSync(dir).filter((x) => /\.jar(\.disabled)?$/i.test(x)).map(baseName);
  return applyEnabledSet(id, new Set(bases.filter((b) => isOnInMode(inst, mode, b))));
}

module.exports = { list, meta, analyze, importJar, checkUpdates, applyUpdate, profiles, saveProfile, deleteProfile, applyProfile, setModeEnabled, isOnInMode, applyMode, readZipEntry };
