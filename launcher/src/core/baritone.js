'use strict';
/**
 * Installs Baritone into an instance when the player says yes. Source: the official
 * cabaletta/baritone GitHub releases. A jar is only used when its release names the
 * instance's Minecraft version and GitHub publishes a SHA-256 digest for it; the download is
 * verified against that digest. Otherwise the player is told there is no official build yet and
 * can import a jar they trust from the Mods page.
 */
const fs = require('fs');
const path = require('path');
const http = require('./http');
const paths = require('./paths');
const log = require('./logger').scoped('baritone');

const RELEASES = 'https://api.github.com/repos/cabaletta/baritone/releases?per_page=40';

function installedIn(modsDir) {
  if (!fs.existsSync(modsDir)) return null;
  return fs.readdirSync(modsDir).find((f) => /^baritone.*\.jar$/i.test(f)) || null;
}

/** Picks the Fabric standalone/api jar for mcVersion from a releases list. Pure. */
function pick(releases, mcVersion) {
  const esc = mcVersion.replace(/\./g, '\\.');
  const mentions = new RegExp(`(^|[^0-9.])${esc}([^0-9]|$)`);
  for (const r of releases) {
    if (r.draft || r.prerelease) continue;
    const text = `${r.name || ''} ${r.tag_name || ''} ${r.body || ''}`;
    if (!mentions.test(text)) continue;
    const assets = r.assets || [];
    const a = assets.find((x) => /^baritone-standalone-fabric-.*\.jar$/.test(x.name)) || assets.find((x) => /^baritone-api-fabric-.*\.jar$/.test(x.name));
    if (a) return { release: r.tag_name, name: a.name, url: a.browser_download_url, sha256: (a.digest || '').startsWith('sha256:') ? a.digest.slice(7) : null, size: a.size };
  }
  return null;
}

async function find(mcVersion) {
  const releases = await http.getJson(RELEASES, { headers: { Accept: 'application/vnd.github+json' } });
  return pick(releases, mcVersion);
}

async function install(modsDir, mcVersion) {
  const already = installedIn(modsDir);
  if (already) return { installed: false, file: already, message: 'Baritone is already installed' };
  const hit = await find(mcVersion);
  if (!hit) throw new Error(`There is no official Baritone build for Minecraft ${mcVersion} yet. You can import a Baritone jar you trust on the Mods page.`);
  if (!hit.sha256) throw new Error('This Baritone release has no published checksum, so the launcher will not install it automatically.');
  if (!/^https:\/\/github\.com\/cabaletta\/baritone\/releases\/download\//.test(hit.url)) throw new Error('Unexpected download location for Baritone; refusing.');
  const dest = path.join(paths.ensureDir(modsDir), hit.name);
  await http.download(hit.url, dest, { sha256: hit.sha256, size: hit.size });
  log.info(`Installed ${hit.name} (${hit.release})`);
  return { installed: true, file: hit.name, release: hit.release };
}

module.exports = { install, find, pick, installedIn };
