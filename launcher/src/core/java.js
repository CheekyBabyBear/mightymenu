'use strict';
/**
 * Java runtime management: uses Mojang's official runtime manifest so every version
 * gets the exact Java it was built for (21 for 1.21.x, 25 for 26.x), with an
 * option to use a user-provided java executable instead.
 */
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const paths = require('./paths');
const http = require('./http');
const log = require('./logger').scoped('java');

// Mojang's runtime index (override with NEXUS_RUNTIME_INDEX). When it is unavailable we fall
// back to Eclipse Temurin builds from the Adoptium API, verified by their published SHA-256.
const RUNTIME_INDEX = process.env.NEXUS_RUNTIME_INDEX || 'https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12d24/all.json';
const ADOPTIUM = 'https://api.adoptium.net/v3/assets/latest';

function platformKey() {
  if (process.platform === 'win32') return process.arch === 'arm64' ? 'windows-arm64' : process.arch === 'ia32' ? 'windows-x86' : 'windows-x64';
  if (process.platform === 'darwin') return process.arch === 'arm64' ? 'mac-os-arm64' : 'mac-os';
  return process.arch === 'ia32' ? 'linux-i386' : 'linux';
}

function javaExe(home) {
  if (process.platform === 'win32') return path.join(home, 'bin', 'javaw.exe');
  if (process.platform === 'darwin') return path.join(home, 'jre.bundle', 'Contents', 'Home', 'bin', 'java');
  return path.join(home, 'bin', 'java');
}

/** Returns the major version reported by a java executable, or null. */
function probe(exe) {
  try {
    const javaCli = exe.replace(/javaw\.exe$/i, 'java.exe');
    const out = execFileSync(javaCli, ['-version'], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'], timeout: 15000 });
    return parseMajor(out);
  } catch (e) {
    return parseMajor(String((e && e.stderr) || ''));
  }
}

function parseMajor(text) {
  const m = /version "(\d+)(?:\.(\d+))?/.exec(text);
  if (!m) return null;
  return m[1] === '1' ? Number(m[2]) : Number(m[1]);
}

/** Installs (or reuses) the Mojang runtime `component`, e.g. "java-runtime-delta". */
async function ensureRuntime(component, progress = () => {}, major = null) {
  const home = path.join(paths.runtimes(), component);
  const marker = path.join(home, '.nexus-complete');
  if (fs.existsSync(marker) && fs.existsSync(javaExe(home))) return javaExe(home);
  let index;
  try {
    index = await http.getJson(RUNTIME_INDEX);
  } catch (e) {
    if (!major) throw e;
    log.warn(`Mojang runtime index unavailable (${e.message.slice(0, 80)}); using Eclipse Temurin ${major}`);
    return ensureTemurin(major, progress);
  }
  const list = (index[platformKey()] || {})[component];
  if (!list || !list.length) throw new Error(`Mojang has no ${component} runtime for ${platformKey()}`);
  const manifest = await http.getJson(list[0].manifest.url);
  const jobs = [];
  for (const [rel, entry] of Object.entries(manifest.files)) {
    const dest = paths.safeJoin(home, rel);
    if (entry.type === 'directory') { paths.ensureDir(dest); continue; }
    if (entry.type !== 'file') continue; // links are not needed on Windows/Linux runtimes
    jobs.push({ url: entry.downloads.raw.url, dest, sha1: entry.downloads.raw.sha1, size: entry.downloads.raw.size, executable: entry.executable });
  }
  await http.downloadAll(jobs, (d, t) => progress({ stage: `Java runtime (${component})`, done: d, total: t }));
  if (process.platform !== 'win32') for (const j of jobs) if (j.executable) fs.chmodSync(j.dest, 0o755);
  fs.writeFileSync(marker, new Date().toISOString());
  log.info(`Installed Java runtime ${component}`);
  return javaExe(home);
}

function adoptiumOs() { return process.platform === 'win32' ? 'windows' : process.platform === 'darwin' ? 'mac' : 'linux'; }
function adoptiumArch() { return process.arch === 'x64' ? 'x64' : process.arch === 'arm64' ? 'aarch64' : 'x32'; }

function findJavaHome(dir) {
  // Temurin archives contain one top-level folder (jdk-21.0.x+y-jre); macOS adds Contents/Home.
  for (const d of fs.readdirSync(dir)) {
    const full = path.join(dir, d);
    if (!fs.statSync(full).isDirectory()) continue;
    for (const cand of [full, path.join(full, 'Contents', 'Home')]) {
      if (fs.existsSync(path.join(cand, 'bin', process.platform === 'win32' ? 'javaw.exe' : 'java'))) return cand;
    }
  }
  return null;
}

/** Downloads Eclipse Temurin JRE `major` from Adoptium, verified by SHA-256. */
async function ensureTemurin(major, progress = () => {}) {
  const home = path.join(paths.runtimes(), `temurin-${major}`);
  const marker = path.join(home, '.nexus-complete');
  if (fs.existsSync(marker)) {
    const jh = findJavaHome(home);
    if (jh) return path.join(jh, 'bin', process.platform === 'win32' ? 'javaw.exe' : 'java');
  }
  const url = `${ADOPTIUM}/${major}/hotspot?architecture=${adoptiumArch()}&image_type=jre&os=${adoptiumOs()}&vendor=eclipse`;
  let list = await http.getJson(url);
  if (!list.length) list = await http.getJson(url.replace('image_type=jre', 'image_type=jdk'));
  if (!list.length) throw new Error(`No Java ${major} runtime available for ${adoptiumOs()}-${adoptiumArch()}`);
  const pkg = list[0].binary.package;
  const archiveFile = path.join(paths.cache(), pkg.name);
  progress({ stage: `Downloading Java ${major}`, done: 0, total: 1 });
  await http.download(pkg.link, archiveFile, { sha256: pkg.checksum, size: pkg.size });
  fs.rmSync(home, { recursive: true, force: true });
  paths.ensureDir(home);
  progress({ stage: `Extracting Java ${major}`, done: 0, total: 1 });
  if (pkg.name.endsWith('.zip')) await require('./archive').extract(archiveFile, home);
  else execFileSync('tar', ['-xzf', archiveFile, '-C', home]);
  const jh = findJavaHome(home);
  if (!jh) throw new Error('Java archive did not contain a runtime');
  fs.writeFileSync(marker, list[0].release_name || new Date().toISOString());
  log.info(`Installed Temurin ${major} (${list[0].release_name})`);
  return path.join(jh, 'bin', process.platform === 'win32' ? 'javaw.exe' : 'java');
}

/**
 * Chooses the java executable for a version JSON.
 * settings.javaPath (if set and the right major version) wins; otherwise the Mojang runtime.
 */
async function forVersion(json, settings = {}, progress) {
  const need = (json.javaVersion && json.javaVersion.majorVersion) || 8;
  if (settings.javaPath) {
    const major = probe(settings.javaPath);
    if (major && major >= need) return settings.javaPath;
    log.warn(`Configured Java (${settings.javaPath}) is ${major}, need ${need}; using managed runtime`);
  }
  const component = (json.javaVersion && json.javaVersion.component) || 'jre-legacy';
  return ensureRuntime(component, progress, need);
}

module.exports = { forVersion, ensureRuntime, ensureTemurin, probe, parseMajor, platformKey };
