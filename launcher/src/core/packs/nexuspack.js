'use strict';
/**
 * .nexuspack: Nexus Client's own pack format (zip).
 *
 *   nexuspack.json        manifest (see docs/NEXUSPACK.md)
 *   checksums.json        sha256 of every embedded file (integrity)
 *   icon.png              optional
 *   screenshots/*.png     optional
 *   overrides/...         embedded files copied into the instance
 *
 * Remote files (mods, resource packs, shader packs) are referenced by URL + sha512 and
 * downloaded from allow-listed hosts. Nothing inside a pack is ever executed.
 */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const archive = require('../archive');
const http = require('../http');
const paths = require('../paths');
const config = require('../config');
const mrpack = require('./mrpack');
const log = require('../logger').scoped('nexuspack');
const { withoutAnswered, LOADERS } = require('./choice');

const FORMAT_VERSION = 1;
const KINDS = ['mod', 'resourcepack', 'shaderpack', 'config', 'other'];
const ALLOWED_HOSTS = [...mrpack.ALLOWED_HOSTS, 'mediafilez.forgecdn.net', 'edge.forgecdn.net', 'maven.fabricmc.net'];
const KIND_DIRS = { mod: 'mods', resourcepack: 'resourcepacks', shaderpack: 'shaderpacks', config: 'config' };

function sha256(buf) { return crypto.createHash('sha256').update(buf).digest('hex'); }

function hostAllowed(url) {
  try { const u = new URL(url); return u.protocol === 'https:' && ALLOWED_HOSTS.includes(u.hostname); } catch { return false; }
}

/** Validates a manifest object. Returns an array of problems (empty = valid). */
function validateManifest(m) {
  const p = [];
  if (!m || typeof m !== 'object') return ['Manifest is not an object'];
  if (m.format !== 'nexuspack') p.push('format must be "nexuspack"');
  if (m.formatVersion !== FORMAT_VERSION) p.push(`Unsupported formatVersion ${m.formatVersion}`);
  if (!m.id || !/^[a-z0-9][a-z0-9._-]{0,63}$/.test(m.id)) p.push('id must be lowercase letters, digits, . _ -');
  if (!m.name) p.push('name is required');
  if (!m.version) p.push('version is required');
  if (!m.minecraft) p.push('minecraft version is required');
  if (!m.loader || !['vanilla', 'fabric', 'quilt', 'neoforge'].includes(m.loader.type)) p.push('loader.type must be vanilla, fabric, quilt or neoforge');
  if (m.nexus && m.nexus.defaultMode && !['NORMAL', 'NEXUS'].includes(m.nexus.defaultMode)) p.push('nexus.defaultMode must be NORMAL or NEXUS');
  for (const f of m.files || []) {
    try { paths.safeJoin('/x', f.path); } catch { p.push(`Unsafe path: ${f.path}`); continue; }
    if (!KINDS.includes(f.kind)) p.push(`Unknown kind ${f.kind} for ${f.path}`);
    if (!f.sha512 && !f.sha1) p.push(`Missing hash for ${f.path}`);
    if (!(f.downloads || []).some(hostAllowed)) p.push(`No allowed download host for ${f.path}`);
  }
  for (const d of m.dependencies || []) if (!d.id) p.push('Dependency without id');
  return p;
}

/** Reads manifest + checksums and verifies every embedded file's hash. */
async function inspect(file) {
  const entries = new Map();
  await archive.forEachEntry(file, async (e, read) => {
    if (e.fileName.endsWith('/')) return;
    if (e.fileName === 'nexuspack.json' || e.fileName === 'checksums.json' || e.fileName.startsWith('overrides/') || e.fileName === 'icon.png' || e.fileName.startsWith('screenshots/')) {
      entries.set(e.fileName, await read());
    }
  });
  if (!entries.has('nexuspack.json')) throw new Error('Not a NexusPack: nexuspack.json missing');
  let manifest, checksums = {};
  try { manifest = JSON.parse(entries.get('nexuspack.json').toString('utf8')); } catch { throw new Error('nexuspack.json is not valid JSON'); }
  try { if (entries.has('checksums.json')) checksums = JSON.parse(entries.get('checksums.json').toString('utf8')); } catch { throw new Error('checksums.json is not valid JSON'); }
  const problems = validateManifest(manifest);
  const integrity = { ok: [], mismatched: [], unlisted: [] };
  for (const [name, buf] of entries) {
    if (name === 'nexuspack.json' || name === 'checksums.json') continue;
    if (!checksums[name]) integrity.unlisted.push(name);
    else if (checksums[name] !== sha256(buf)) integrity.mismatched.push(name);
    else integrity.ok.push(name);
  }
  if (checksums['nexuspack.json'] && checksums['nexuspack.json'] !== sha256(entries.get('nexuspack.json'))) integrity.mismatched.push('nexuspack.json');
  if (integrity.mismatched.length) problems.push(`Integrity check failed: ${integrity.mismatched.join(', ')}`);
  if (integrity.unlisted.length) problems.push(`Files without checksums: ${integrity.unlisted.join(', ')}`);
  const icon = entries.has('icon.png') ? `data:image/png;base64,${entries.get('icon.png').toString('base64')}` : null;
  return { manifest, problems, integrity, icon };
}

async function install(file, { name, progress = () => {}, choice = {} } = {}) {
  const { manifest: m, problems: found } = await inspect(file);
  const answered = {};
  if (!m.minecraft && choice.mcVersion) { m.minecraft = choice.mcVersion; answered.mcVersion = choice.mcVersion; }
  if (!(m.loader && LOADERS.includes(m.loader.type)) && choice.loader) { m.loader = { ...(m.loader || {}), type: choice.loader }; answered.loader = choice.loader; }
  const problems = withoutAnswered(found, answered);
  if (problems.length) throw new Error(`Invalid NexusPack: ${problems.join('; ')}`);
  const inst = config.createInstance({ name: name || m.name, mcVersion: m.minecraft, loader: m.loader.type, loaderVersion: m.loader.version || null, source: { type: 'nexuspack', id: m.id, name: m.name, version: m.version } });
  const dir = config.instanceDir(inst.id);
  try {
    const jobs = (m.files || []).filter((f) => !(f.env && f.env.client === 'unsupported')).map((f) => ({
      url: f.downloads.find(hostAllowed), dest: paths.safeJoin(dir, f.path), sha512: f.sha512, sha1: f.sha1, size: f.size,
    }));
    await http.downloadAll(jobs, (d, t) => progress({ stage: 'Downloading pack files', done: d, total: t }), 8);
    progress({ stage: 'Applying overrides', done: 0, total: 1 });
    await archive.extract(file, dir, { prefix: 'overrides/' });
    const icon = await archive.readEntry(file, 'icon.png');
    if (icon) fs.writeFileSync(path.join(dir, 'icon.png'), icon);
    config.updateInstance(inst.id, {
      withNexus: m.loader.type === 'fabric' && (m.nexus ? m.nexus.bundleClient !== false : true),
      defaultMode: (m.nexus && m.nexus.defaultMode) || null,
      packFiles: (m.files || []).map((f) => ({ path: f.path, sha1: f.sha1, sha512: f.sha512 })),
      description: m.description || '', author: m.author || '',
    });
    log.info(`Installed NexusPack ${m.id}@${m.version} as ${inst.id}`);
    return { instance: config.getInstance(inst.id), manifest: m };
  } catch (e) {
    config.deleteInstance(inst.id);
    throw e;
  }
}

function walk(dir, base = dir) {
  if (!fs.existsSync(dir)) return [];
  const out = [];
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, e.name);
    if (e.isDirectory()) out.push(...walk(full, base));
    else if (e.isFile()) out.push(path.relative(base, full).split(path.sep).join('/'));
  }
  return out;
}

/** Looks up files on Modrinth by sha512 so they can be referenced instead of embedded. */
async function modrinthLookup(hashes) {
  if (!hashes.length) return {};
  try {
    return await http.postJson('https://api.modrinth.com/v2/version_files', { hashes, algorithm: 'sha512' });
  } catch (e) {
    log.warn(`Modrinth lookup failed, embedding everything: ${e.message}`);
    return {};
  }
}

/**
 * Creates a .nexuspack from an instance. opts: { id, name, version, author, description,
 * include: ['mods','resourcepacks','shaderpacks','config', ...], screenshots: [paths], icon, defaultMode, out }
 */
async function create(instanceId, opts) {
  const inst = config.getInstance(instanceId);
  if (!inst) throw new Error('Instance not found');
  const dir = config.instanceDir(instanceId);
  const include = opts.include || ['mods', 'resourcepacks', 'shaderpacks', 'config'];
  const candidates = [];
  for (const folder of include) {
    if (folder.includes('..') || path.isAbsolute(folder)) throw new Error(`Bad folder ${folder}`);
    for (const rel of walk(path.join(dir, folder))) {
      const p = `${folder}/${rel}`;
      if (/^mods\/nexus-client-.*\.jar$/.test(p)) continue; // the launcher bundles the client itself
      if (/\.(log|tmp|lock)$/i.test(p)) continue;
      candidates.push(p);
    }
  }
  const hashed = candidates.map((p) => {
    const buf = fs.readFileSync(path.join(dir, p));
    return { p, buf, sha512: crypto.createHash('sha512').update(buf).digest('hex'), sha1: crypto.createHash('sha1').update(buf).digest('hex') };
  });
  const lookup = await modrinthLookup(hashed.filter((h) => /\.(jar|zip)$/i.test(h.p)).map((h) => h.sha512));
  const files = [], zipFiles = [], checksums = {};
  for (const h of hashed) {
    const v = lookup[h.sha512];
    const remote = v && v.files.find((f) => f.hashes.sha512 === h.sha512);
    if (remote && hostAllowed(remote.url)) {
      const kind = h.p.startsWith('mods/') ? 'mod' : h.p.startsWith('resourcepacks/') ? 'resourcepack' : h.p.startsWith('shaderpacks/') ? 'shaderpack' : 'other';
      files.push({ path: h.p, kind, sha512: h.sha512, sha1: h.sha1, size: h.buf.length, downloads: [remote.url], projectId: v.project_id, versionId: v.id });
    } else {
      const name = `overrides/${h.p}`;
      zipFiles.push({ name, data: h.buf });
      checksums[name] = sha256(h.buf);
    }
  }
  const manifest = {
    format: 'nexuspack', formatVersion: FORMAT_VERSION,
    id: opts.id || inst.id, name: opts.name || inst.name, version: opts.version || '1.0.0',
    author: opts.author || '', description: opts.description || '',
    minecraft: inst.mcVersion, loader: { type: inst.loader, version: inst.loaderVersion || null },
    nexus: { defaultMode: opts.defaultMode || null, bundleClient: true },
    files, dependencies: opts.dependencies || [],
    created: new Date().toISOString(), generator: 'nexus-launcher/0.1.0',
  };
  const problems = validateManifest(manifest);
  if (problems.length) throw new Error(problems.join('; '));
  const iconPath = opts.icon || (fs.existsSync(path.join(dir, 'icon.png')) ? path.join(dir, 'icon.png') : null);
  if (iconPath) { const b = fs.readFileSync(iconPath); zipFiles.push({ name: 'icon.png', data: b }); checksums['icon.png'] = sha256(b); manifest.icon = 'icon.png'; }
  manifest.screenshots = [];
  (opts.screenshots || []).forEach((s, i) => {
    const b = fs.readFileSync(s); const n = `screenshots/${i + 1}${path.extname(s) || '.png'}`;
    zipFiles.push({ name: n, data: b }); checksums[n] = sha256(b); manifest.screenshots.push(n);
  });
  const manifestBuf = Buffer.from(JSON.stringify(manifest, null, 2));
  checksums['nexuspack.json'] = sha256(manifestBuf);
  zipFiles.unshift({ name: 'nexuspack.json', data: manifestBuf });
  zipFiles.push({ name: 'checksums.json', data: JSON.stringify(checksums, null, 2) });
  const out = opts.out || path.join(paths.root(), 'exports', `${manifest.id}-${manifest.version}.nexuspack`);
  await archive.createZip(out, zipFiles);
  log.info(`Created ${out} (${files.length} remote, ${zipFiles.length} embedded entries)`);
  return { file: out, manifest, embedded: zipFiles.length, remote: files.length };
}

/** Converts a .mrpack into a .nexuspack without installing it. */
async function fromMrpack(file, out) {
  const meta = await mrpack.parse(file);
  const fatal = meta.problems.filter((p) => /Unsupported|No Minecraft|Forge/.test(p));
  if (fatal.length) throw new Error(fatal.join('; '));
  const zipFiles = [], checksums = {};
  await archive.forEachEntry(file, async (e, read) => {
    if (e.fileName.endsWith('/')) return;
    let rel = null;
    if (e.fileName.startsWith('overrides/')) rel = e.fileName.slice('overrides/'.length);
    else if (e.fileName.startsWith('client-overrides/')) rel = e.fileName.slice('client-overrides/'.length);
    if (!rel) return;
    paths.safeJoin('/x', rel);
    const buf = await read();
    const name = `overrides/${rel}`;
    zipFiles.push({ name, data: buf });
    checksums[name] = sha256(buf);
  });
  const kindOf = (p) => (p.startsWith('mods/') ? 'mod' : p.startsWith('resourcepacks/') ? 'resourcepack' : p.startsWith('shaderpacks/') ? 'shaderpack' : p.startsWith('config/') ? 'config' : 'other');
  const id = (meta.name || 'pack').toLowerCase().replace(/[^a-z0-9._-]+/g, '-').replace(/^-+|-+$/g, '').slice(0, 63) || 'pack';
  const manifest = {
    format: 'nexuspack', formatVersion: FORMAT_VERSION, id, name: meta.name, version: meta.version || '1.0.0',
    author: '', description: meta.summary, minecraft: meta.mcVersion, loader: { type: meta.loader, version: meta.loaderVersion },
    nexus: { defaultMode: null, bundleClient: true },
    files: meta.files.map((f) => ({ path: f.path, kind: kindOf(f.path), sha512: f.sha512, sha1: f.sha1, size: f.size, downloads: [f.url], env: f.optional ? { client: 'optional' } : undefined })),
    dependencies: [], convertedFrom: { format: 'mrpack', name: meta.name, version: meta.version },
    created: new Date().toISOString(), generator: 'nexus-launcher/0.1.0',
  };
  const manifestBuf = Buffer.from(JSON.stringify(manifest, null, 2));
  checksums['nexuspack.json'] = sha256(manifestBuf);
  zipFiles.unshift({ name: 'nexuspack.json', data: manifestBuf });
  zipFiles.push({ name: 'checksums.json', data: JSON.stringify(checksums, null, 2) });
  const target = out || path.join(paths.root(), 'exports', `${id}-${manifest.version}.nexuspack`);
  await archive.createZip(target, zipFiles);
  return { file: target, manifest };
}

module.exports = { inspect, install, create, fromMrpack, validateManifest, FORMAT_VERSION, KIND_DIRS };
