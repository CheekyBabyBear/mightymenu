'use strict';
/**
 * Modrinth .mrpack support (https://docs.modrinth.com/modpacks/format).
 * Parses modrinth.index.json, validates paths and download hosts, downloads files
 * with sha1/sha512 verification and applies overrides + client-overrides.
 */
const path = require('path');
const fs = require('fs');
const archive = require('../archive');
const http = require('../http');
const paths = require('../paths');
const config = require('../config');
const log = require('../logger').scoped('mrpack');
const { withoutAnswered } = require('./choice');

// Hosts allowed by the .mrpack spec for file downloads.
const ALLOWED_HOSTS = ['cdn.modrinth.com', 'github.com', 'raw.githubusercontent.com', 'gitlab.com'];

function loaderFromDeps(deps) {
  if (deps['fabric-loader']) return { loader: 'fabric', loaderVersion: deps['fabric-loader'] };
  if (deps['quilt-loader']) return { loader: 'quilt', loaderVersion: deps['quilt-loader'] };
  if (deps.neoforge) return { loader: 'neoforge', loaderVersion: deps.neoforge };
  if (deps.forge) return { loader: 'forge', loaderVersion: deps.forge };
  return { loader: 'vanilla', loaderVersion: null };
}

function hostAllowed(url) {
  try {
    const u = new URL(url);
    return u.protocol === 'https:' && ALLOWED_HOSTS.includes(u.hostname);
  } catch { return false; }
}

/** Reads and validates the index without extracting anything. */
async function parse(file) {
  const buf = await archive.readEntry(file, 'modrinth.index.json');
  if (!buf) throw new Error('Not a Modrinth pack: modrinth.index.json is missing');
  let index;
  try { index = JSON.parse(buf.toString('utf8')); } catch { throw new Error('modrinth.index.json is not valid JSON'); }
  const problems = [];
  if (index.formatVersion !== 1) problems.push(`Unsupported formatVersion ${index.formatVersion}`);
  if (index.game !== 'minecraft') problems.push(`Unsupported game ${index.game}`);
  const deps = index.dependencies || {};
  if (!deps.minecraft) problems.push('No Minecraft version in dependencies');
  const files = [];
  for (const f of index.files || []) {
    try { paths.safeJoin('/x', f.path); } catch { problems.push(`Unsafe path rejected: ${f.path}`); continue; }
    if (f.env && f.env.client === 'unsupported') continue;
    const url = (f.downloads || []).find(hostAllowed);
    if (!url) { problems.push(`No allowed download host for ${f.path}`); continue; }
    if (!f.hashes || (!f.hashes.sha1 && !f.hashes.sha512)) { problems.push(`No hash for ${f.path}`); continue; }
    files.push({ path: f.path, url, sha1: f.hashes.sha1, sha512: f.hashes.sha512, size: f.fileSize, optional: f.env && f.env.client === 'optional' });
  }
  const { loader, loaderVersion } = loaderFromDeps(deps);
  if (loader === 'forge') problems.push('Forge packs are not supported (Fabric, Quilt and NeoForge are)');
  return {
    format: 'mrpack', name: index.name || path.basename(file, '.mrpack'), version: index.versionId || '', summary: index.summary || '',
    mcVersion: deps.minecraft, loader, loaderVersion, files, problems,
  };
}

/** Installs a pack as a new instance. progress({stage, done, total}). */
async function install(file, { name, progress = () => {}, choice = {} } = {}) {
  const meta = await parse(file);
  if (!meta.mcVersion && choice.mcVersion) { meta.mcVersion = choice.mcVersion; meta.problems = withoutAnswered(meta.problems, { mcVersion: choice.mcVersion }); }
  const fatal = meta.problems.filter((p) => /Unsupported|No Minecraft|Forge/.test(p));
  if (fatal.length) throw new Error(fatal.join('; '));
  const inst = config.createInstance({ name: name || meta.name, mcVersion: meta.mcVersion, loader: meta.loader, loaderVersion: meta.loaderVersion, source: { type: 'mrpack', name: meta.name, version: meta.version } });
  const dir = config.instanceDir(inst.id);
  try {
    const jobs = meta.files.map((f) => ({ ...f, dest: paths.safeJoin(dir, f.path) }));
    await http.downloadAll(jobs, (d, t) => progress({ stage: 'Downloading pack files', done: d, total: t }), 8);
    progress({ stage: 'Applying overrides', done: 0, total: 1 });
    await archive.extract(file, dir, { prefix: 'overrides/' });
    await archive.extract(file, dir, { prefix: 'client-overrides/' });
    const report = await verify(inst.id, meta);
    config.updateInstance(inst.id, { withNexus: meta.loader === 'fabric', packFiles: meta.files.map((f) => ({ path: f.path, sha1: f.sha1, sha512: f.sha512 })) });
    log.info(`Installed ${meta.name} as ${inst.id} (${meta.files.length} files, ${report.bad.length} problems)`);
    return { instance: config.getInstance(inst.id), meta, report };
  } catch (e) {
    config.deleteInstance(inst.id);
    throw e;
  }
}

/** Re-hashes every pack file of an instance. */
async function verify(instanceId, meta) {
  const dir = config.instanceDir(instanceId);
  const files = meta ? meta.files : (config.getInstance(instanceId).packFiles || []);
  const bad = [];
  for (const f of files) {
    if (!(await http.isValid(paths.safeJoin(dir, f.path), { sha1: f.sha1, sha512: f.sha512 }))) bad.push(f.path);
  }
  return { checked: files.length, bad };
}

module.exports = { parse, install, verify, hostAllowed, loaderFromDeps, ALLOWED_HOSTS };
