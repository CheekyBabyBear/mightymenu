'use strict';
/**
 * Mod loader installers. Each loader writes a child version JSON that inherits from vanilla.
 * Fabric and Quilt use their meta APIs (profile JSON). NeoForge needs its Java installer
 * (processors), which we run in "client install" mode against our data directory.
 */
const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');
const paths = require('./paths');
const http = require('./http');
const log = require('./logger').scoped('loaders');

const FABRIC_META = 'https://meta.fabricmc.net/v2';
const QUILT_META = 'https://meta.quiltmc.org/v3';
const NEOFORGE_MAVEN = 'https://maven.neoforged.net/releases/net/neoforged/neoforge';

async function fabricGameVersions() { return http.getJson(`${FABRIC_META}/versions/game`); }
async function fabricLoaders(game) {
  const list = await http.getJson(`${FABRIC_META}/versions/loader/${encodeURIComponent(game)}`);
  return list.map((x) => ({ version: x.loader.version, stable: x.loader.stable }));
}

async function installMetaProfile(meta, game, loaderVersion) {
  const profile = await http.getJson(`${meta}/versions/loader/${encodeURIComponent(game)}/${encodeURIComponent(loaderVersion)}/profile/json`);
  const file = path.join(paths.versions(), profile.id, `${profile.id}.json`);
  paths.ensureDir(path.dirname(file));
  fs.writeFileSync(file, JSON.stringify(profile, null, 2));
  log.info(`Installed loader profile ${profile.id}`);
  return profile.id;
}

async function installFabric(game, loaderVersion) {
  if (!loaderVersion) {
    const loaders = await fabricLoaders(game);
    if (!loaders.length) throw new Error(`Fabric does not support Minecraft ${game}`);
    loaderVersion = (loaders.find((l) => l.stable) || loaders[0]).version;
  }
  return installMetaProfile(FABRIC_META, game, loaderVersion);
}

async function installQuilt(game, loaderVersion) {
  if (!loaderVersion) {
    const list = await http.getJson(`${QUILT_META}/versions/loader/${encodeURIComponent(game)}`);
    if (!list.length) throw new Error(`Quilt does not support Minecraft ${game}`);
    loaderVersion = list[0].loader.version;
  }
  return installMetaProfile(QUILT_META, game, loaderVersion);
}

/** NeoForge versions are numbered from the MC version: 1.21.11 -> 21.11.x, 26.2 -> 26.2.x */
async function neoforgeVersions(game) {
  const res = await http.fetchWithRetry(`${NEOFORGE_MAVEN}/maven-metadata.xml`);
  const xml = await res.text();
  const all = [...xml.matchAll(/<version>([^<]+)<\/version>/g)].map((m) => m[1]);
  const parts = game.split('.');
  const prefix = parts[0] === '1' ? `${parts[1]}.${parts[2] || 0}.` : `${parts[0]}.${parts[1] || 0}.`;
  return all.filter((v) => v.startsWith(prefix)).reverse();
}

function ensureLauncherProfiles() {
  // The NeoForge installer refuses to run without this file.
  const f = path.join(paths.root(), 'launcher_profiles.json');
  if (!fs.existsSync(f)) fs.writeFileSync(f, JSON.stringify({ profiles: {} }));
}

async function installNeoForge(game, version, javaPath, onLine = () => {}) {
  if (!version) {
    const list = await neoforgeVersions(game);
    if (!list.length) throw new Error(`NeoForge does not support Minecraft ${game}`);
    version = list.find((v) => !v.includes('beta')) || list[0];
  }
  const id = `neoforge-${version}`;
  if (fs.existsSync(path.join(paths.versions(), id, `${id}.json`))) return id;
  const jar = path.join(paths.cache(), `neoforge-${version}-installer.jar`);
  await http.download(`${NEOFORGE_MAVEN}/${version}/neoforge-${version}-installer.jar`, jar);
  ensureLauncherProfiles();
  // Make sure the vanilla parent exists first so the installer can find the client jar.
  await require('./versions').install(game);
  await new Promise((resolve, reject) => {
    const p = spawn(javaPath, ['-jar', jar, '--install-client', paths.root()], { cwd: paths.cache() });
    p.stdout.on('data', (d) => onLine(String(d)));
    p.stderr.on('data', (d) => onLine(String(d)));
    p.on('exit', (code) => (code === 0 ? resolve() : reject(new Error(`NeoForge installer exited with ${code}`))));
    p.on('error', reject);
  });
  return id;
}

async function install(loader, game, loaderVersion, javaPath, onLine) {
  switch ((loader || 'vanilla').toLowerCase()) {
    case 'vanilla': return game;
    case 'fabric': return installFabric(game, loaderVersion);
    case 'quilt': return installQuilt(game, loaderVersion);
    case 'neoforge': return installNeoForge(game, loaderVersion, javaPath, onLine);
    default: throw new Error(`Unsupported loader: ${loader}`);
  }
}

module.exports = { install, installFabric, installQuilt, installNeoForge, fabricGameVersions, fabricLoaders, neoforgeVersions };
