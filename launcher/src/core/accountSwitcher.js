'use strict';
/**
 * In-Game Account Switcher (IAS) support. Microsoft sign-in for Nexus happens in game through IAS,
 * which runs its own official Microsoft login; the launcher only offers to install it.
 *
 * Source: the IAS project on Modrinth. A file is only installed when Modrinth lists it for the
 * instance's Minecraft version and loader, it is served from cdn.modrinth.com under the IAS
 * project, and it matches the SHA-512 Modrinth publishes. Its required Fabric API dependency is
 * installed the same way when missing. Otherwise the player gets a plain message.
 */
const fs = require('fs');
const path = require('path');
const http = require('./http');
const paths = require('./paths');
const modrinth = require('./modrinth');
const log = require('./logger').scoped('ias');

const SLUG = 'in-game-account-switcher';
const PROJECT_ID = 'cudtvDnd';
const FABRIC_API_ID = 'P7dR8mSH';
const LOADERS = ['fabric', 'quilt'];

const isJar = (f) => /\.jar(\.disabled)?$/i.test(f);

function installedIn(modsDir) {
  if (!fs.existsSync(modsDir)) return null;
  return fs.readdirSync(modsDir).find((f) => isJar(f) && /^(IAS|in-?game-?account-?switcher)[-_+]/i.test(f)) || null;
}

function hasFabricApi(modsDir) {
  return fs.existsSync(modsDir) && fs.readdirSync(modsDir).some((f) => isJar(f) && /^fabric-api[-_+]/i.test(f));
}

/** Picks the newest release (else newest version) for the loader. Pure; null if none is safe. */
function pick(versions, loader) {
  const ok = (versions || []).filter((v) => v.project_id === PROJECT_ID && (v.loaders || []).includes(loader));
  const v = ok.find((x) => x.version_type === 'release') || ok[0];
  if (!v) return null;
  const file = (v.files || []).find((f) => f.primary) || (v.files || [])[0];
  if (!file || !file.hashes || !file.hashes.sha512) return null;
  if (!file.url || !file.url.startsWith(`https://cdn.modrinth.com/data/${PROJECT_ID}/`)) return null;
  if (!/^[\w.+-]+\.jar$/.test(file.filename)) return null;
  return {
    version: v.version_number, name: file.filename, url: file.url, sha512: file.hashes.sha512, size: file.size,
    needsFabricApi: (v.dependencies || []).some((d) => d.project_id === FABRIC_API_ID && d.dependency_type === 'required'),
  };
}

async function find(mcVersion, loader) {
  if (!LOADERS.includes(loader)) return null;
  return pick(await modrinth.projectVersions(SLUG, { gameVersion: mcVersion, loader }), loader);
}

async function install(modsDir, mcVersion, loader) {
  const already = installedIn(modsDir);
  if (already) return { installed: false, file: already, message: 'In-Game Account Switcher is already installed' };
  if (!LOADERS.includes(loader)) throw new Error('In-Game Account Switcher is only offered for Fabric and Quilt installations.');
  const hit = await find(mcVersion, loader);
  if (!hit) throw new Error(`In-Game Account Switcher has no verified build for ${loader} ${mcVersion} on Modrinth yet. You can still play with an offline name.`);
  paths.ensureDir(modsDir);
  let fabricApi = null;
  if (hit.needsFabricApi && !hasFabricApi(modsDir)) {
    const r = await modrinth.installLatest('fabric-api', modsDir, { gameVersion: mcVersion, loader });
    fabricApi = path.basename(r.dest);
  }
  await http.download(hit.url, path.join(modsDir, hit.name), { sha512: hit.sha512, size: hit.size });
  log.info(`Installed ${hit.name}${fabricApi ? ` and ${fabricApi}` : ''}`);
  return { installed: true, file: hit.name, version: hit.version, fabricApi };
}

module.exports = { install, find, pick, installedIn, SLUG, PROJECT_ID };
