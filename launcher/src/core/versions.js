'use strict';
/**
 * Vanilla version installation: manifest, version JSON (with inheritsFrom merging),
 * client jar, libraries, legacy natives and assets. All files are hash-verified.
 */
const fs = require('fs');
const path = require('path');
const paths = require('./paths');
const http = require('./http');
const archive = require('./archive');
const { allowed, osName } = require('./rules');
const log = require('./logger').scoped('versions');

const MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
let manifestCache = null;

async function getManifest(force = false) {
  const cacheFile = path.join(paths.cache(), 'version_manifest_v2.json');
  if (manifestCache && !force) return manifestCache;
  try {
    manifestCache = await http.getJson(MANIFEST);
    paths.ensureDir(paths.cache());
    fs.writeFileSync(cacheFile, JSON.stringify(manifestCache));
  } catch (e) {
    if (!fs.existsSync(cacheFile)) throw e;
    log.warn(`Using cached manifest (offline?): ${e.message}`);
    manifestCache = JSON.parse(fs.readFileSync(cacheFile, 'utf8'));
  }
  return manifestCache;
}

function versionJsonPath(id) { return path.join(paths.versions(), id, `${id}.json`); }

/** Ensures the vanilla version JSON for `id` is on disk and returns it. */
async function fetchVanillaJson(id) {
  const file = versionJsonPath(id);
  const manifest = await getManifest().catch(() => null);
  const entry = manifest && manifest.versions.find((v) => v.id === id);
  if (entry) await http.download(entry.url, file, { sha1: entry.sha1 });
  if (!fs.existsSync(file)) throw new Error(`Unknown Minecraft version: ${id}`);
  return JSON.parse(fs.readFileSync(file, 'utf8'));
}

function readLocalJson(id) {
  const f = versionJsonPath(id);
  return fs.existsSync(f) ? JSON.parse(fs.readFileSync(f, 'utf8')) : null;
}

function libKey(name) {
  // group:artifact[:version][:classifier] -> group:artifact[:classifier]
  const parts = name.split(':');
  return [parts[0], parts[1], parts[3]].filter(Boolean).join(':');
}

/** Merges a child version JSON (e.g. Fabric) onto its parent. Child libraries win on conflicts. */
function merge(parent, child) {
  const out = { ...parent, ...child };
  const seen = new Set();
  out.libraries = [];
  for (const lib of [...(child.libraries || []), ...(parent.libraries || [])]) {
    const k = libKey(lib.name);
    if (seen.has(k)) continue;
    seen.add(k);
    out.libraries.push(lib);
  }
  if (parent.arguments || child.arguments) {
    out.arguments = {
      game: [...((parent.arguments || {}).game || []), ...((child.arguments || {}).game || [])],
      jvm: [...((parent.arguments || {}).jvm || []), ...((child.arguments || {}).jvm || [])],
    };
  }
  out.id = child.id;
  out.jar = parent.jar || parent.id;
  delete out.inheritsFrom;
  return out;
}

/** Resolves a version id (vanilla or local child) to a fully merged JSON. */
async function resolve(id) {
  let json = readLocalJson(id);
  if (!json) json = await fetchVanillaJson(id);
  else if (!json.inheritsFrom) json = await fetchVanillaJson(id).catch(() => json);
  if (json.inheritsFrom) {
    const parent = await resolve(json.inheritsFrom);
    return merge(parent, json);
  }
  json.jar = json.jar || json.id;
  return json;
}

function mavenPath(name) {
  const [group, artifact, version, classifier] = name.split(':');
  const ext = version.includes('@') ? version.split('@')[1] : 'jar';
  const ver = version.split('@')[0];
  const file = `${artifact}-${ver}${classifier ? `-${classifier}` : ''}.${ext}`;
  return [...group.split('.'), artifact, ver, file].join('/');
}

/**
 * Returns { classpath: [...], natives: [...], jobs: [...] } for the current OS.
 * natives are legacy native jars that must be extracted.
 */
function libraryPlan(json) {
  const classpath = [], natives = [], jobs = [];
  for (const lib of json.libraries || []) {
    if (!allowed(lib.rules)) continue;
    const dl = lib.downloads || {};
    if (dl.artifact || (!dl.classifiers && !lib.natives)) {
      const rel = (dl.artifact && dl.artifact.path) || mavenPath(lib.name);
      const dest = path.join(paths.libraries(), rel);
      const url = (dl.artifact && dl.artifact.url) || `${(lib.url || 'https://libraries.minecraft.net/').replace(/\/?$/, '/')}${rel}`;
      if (url) jobs.push({ url, dest, sha1: (dl.artifact && dl.artifact.sha1) || lib.sha1, size: (dl.artifact && dl.artifact.size) || lib.size });
      classpath.push(dest);
    }
    if (lib.natives && lib.natives[osName()]) {
      const cls = lib.natives[osName()].replace('${arch}', process.arch === 'ia32' ? '32' : '64');
      const art = dl.classifiers && dl.classifiers[cls];
      if (art) {
        const dest = path.join(paths.libraries(), art.path);
        jobs.push({ url: art.url, dest, sha1: art.sha1, size: art.size });
        natives.push({ file: dest, exclude: (lib.extract && lib.extract.exclude) || ['META-INF/'] });
      }
    }
  }
  return { classpath, natives, jobs };
}

async function assetPlan(json) {
  const idx = json.assetIndex;
  if (!idx) return { jobs: [], index: null };
  const idxFile = path.join(paths.assets(), 'indexes', `${idx.id}.json`);
  await http.download(idx.url, idxFile, { sha1: idx.sha1 });
  const index = JSON.parse(fs.readFileSync(idxFile, 'utf8'));
  const jobs = Object.values(index.objects).map(({ hash, size }) => ({
    url: `https://resources.download.minecraft.net/${hash.slice(0, 2)}/${hash}`,
    dest: path.join(paths.assets(), 'objects', hash.slice(0, 2), hash),
    sha1: hash, size,
  }));
  return { jobs, index };
}

/**
 * Installs everything a version needs. progress({ stage, done, total }).
 * Returns the merged version JSON plus resolved file locations.
 */
async function install(id, progress = () => {}) {
  progress({ stage: 'Resolving version', done: 0, total: 1 });
  const json = await resolve(id);
  const clientJar = path.join(paths.versions(), json.jar, `${json.jar}.jar`);
  const base = readLocalJson(json.jar) || json;
  const clientDl = (base.downloads || json.downloads || {}).client;
  if (clientDl) {
    progress({ stage: 'Downloading client', done: 0, total: 1 });
    await http.download(clientDl.url, clientJar, { sha1: clientDl.sha1, size: clientDl.size });
  }
  const libs = libraryPlan(json);
  await http.downloadAll(libs.jobs, (d, t) => progress({ stage: 'Libraries', done: d, total: t }));

  const nativesDir = paths.natives(json.id);
  if (libs.natives.length) {
    for (const n of libs.natives) {
      await archive.extract(n.file, nativesDir, { filter: (rel) => !n.exclude.some((ex) => rel.startsWith(ex)) });
    }
  }
  const assets = await assetPlan(json);
  await http.downloadAll(assets.jobs, (d, t) => progress({ stage: 'Assets', done: d, total: t }), 32);

  let logConfig = null;
  const lc = json.logging && json.logging.client;
  if (lc && lc.file) {
    logConfig = path.join(paths.assets(), 'log_configs', lc.file.id);
    await http.download(lc.file.url, logConfig, { sha1: lc.file.sha1, size: lc.file.size });
  }
  progress({ stage: 'Installed', done: 1, total: 1 });
  log.info(`Installed ${json.id} (${libs.classpath.length} libraries, ${assets.jobs.length} assets)`);
  return { json, clientJar, classpath: libs.classpath, nativesDir, logConfig };
}

function listInstalled() {
  const dir = paths.versions();
  if (!fs.existsSync(dir)) return [];
  return fs.readdirSync(dir).filter((id) => fs.existsSync(versionJsonPath(id)));
}

module.exports = { getManifest, resolve, install, merge, libraryPlan, mavenPath, listInstalled, versionJsonPath };
