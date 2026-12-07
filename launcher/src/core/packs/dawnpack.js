'use strict';
/**
 * DawnPack importer.
 *
 * There is no public DawnPack specification, so this implements the provisional layout
 * documented in docs/DAWNPACK.md and is meant to be adjusted once a real sample is available:
 *
 *   dawnpack.json  { name, version, author?, description?, minecraft, loader: {type, version?},
 *                    mods: [{ file, url, sha1|sha512, size? }], dependencies?: [{ id, version? }] }
 *   overrides/...  copied into the instance
 *
 * Mod entries are downloaded with hash verification from the same allow-listed hosts
 * as NexusPacks. No scripts are run.
 */
const archive = require('../archive');
const http = require('../http');
const paths = require('../paths');
const config = require('../config');

const { withoutAnswered } = require('./choice');
const ALLOWED_HOSTS = ['cdn.modrinth.com', 'github.com', 'raw.githubusercontent.com', 'gitlab.com', 'mediafilez.forgecdn.net', 'edge.forgecdn.net'];
function hostAllowed(url) { try { const u = new URL(url); return u.protocol === 'https:' && ALLOWED_HOSTS.includes(u.hostname); } catch { return false; } }

async function parse(file) {
  const buf = await archive.readEntry(file, 'dawnpack.json');
  if (!buf) throw new Error('dawnpack.json missing');
  let m; try { m = JSON.parse(buf.toString('utf8')); } catch { throw new Error('dawnpack.json is not valid JSON'); }
  const problems = [];
  if (!m.minecraft) problems.push('minecraft version missing');
  const loader = (m.loader && m.loader.type) || 'vanilla';
  if (!['vanilla', 'fabric', 'quilt', 'neoforge'].includes(loader)) problems.push(`Unsupported loader ${loader}`);
  const files = [];
  for (const mod of m.mods || []) {
    const rel = `mods/${mod.file}`;
    try { paths.safeJoin('/x', rel); } catch { problems.push(`Unsafe file name ${mod.file}`); continue; }
    if (!hostAllowed(mod.url)) { problems.push(`Download host not allowed for ${mod.file}`); continue; }
    if (!mod.sha1 && !mod.sha512) { problems.push(`No hash for ${mod.file}`); continue; }
    files.push({ path: rel, url: mod.url, sha1: mod.sha1, sha512: mod.sha512, size: mod.size });
  }
  return { name: m.name || 'DawnPack', version: m.version || '', author: m.author || '', description: m.description || '', mcVersion: m.minecraft, loader, loaderVersion: (m.loader && m.loader.version) || null, files, dependencies: m.dependencies || [], problems };
}

async function install(file, { name, progress = () => {}, choice = {} } = {}) {
  const meta = await parse(file);
  if (!meta.mcVersion && choice.mcVersion) { meta.mcVersion = choice.mcVersion; meta.problems = withoutAnswered(meta.problems, choice); }
  if (meta.problems.length) throw new Error(meta.problems.join('; '));
  const inst = config.createInstance({ name: name || meta.name, mcVersion: meta.mcVersion, loader: meta.loader, loaderVersion: meta.loaderVersion, source: { type: 'dawnpack', name: meta.name, version: meta.version } });
  const dir = config.instanceDir(inst.id);
  try {
    await http.downloadAll(meta.files.map((f) => ({ ...f, dest: paths.safeJoin(dir, f.path) })), (d, t) => progress({ stage: 'Downloading mods', done: d, total: t }), 8);
    await archive.extract(file, dir, { prefix: 'overrides/' });
    config.updateInstance(inst.id, { packFiles: meta.files.map((f) => ({ path: f.path, sha1: f.sha1, sha512: f.sha512 })) });
    return { instance: config.getInstance(inst.id), meta };
  } catch (e) { config.deleteInstance(inst.id); throw e; }
}

module.exports = { parse, install };
