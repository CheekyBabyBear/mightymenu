'use strict';
/**
 * Pack format detection and dispatch.
 *
 * DawnPack: no public specification for a "DawnPack" format could be found, so DawnPack
 * files (.dawnpack / .zip) are sniffed: if the archive carries a Modrinth index or a
 * NexusPack manifest it is handled by that importer, if it carries a dawnpack.json it
 * goes through dawnpack.js. Anything else is reported as unsupported, never guessed at.
 */
const archive = require('../archive');
const mrpack = require('./mrpack');
const nexuspack = require('./nexuspack');
const dawnpack = require('./dawnpack');
const { checkChoice, LOADERS } = require('./choice');

async function detect(file) {
  const names = new Set();
  await archive.forEachEntry(file, async (e) => { if (!e.fileName.includes('/')) names.add(e.fileName); });
  if (names.has('nexuspack.json')) return 'nexuspack';
  if (names.has('modrinth.index.json')) return 'mrpack';
  if (names.has('dawnpack.json')) return 'dawnpack';
  if (names.has('manifest.json')) return 'curseforge';
  return 'unknown';
}

/** Best guess of the Minecraft version from file names (e.g. sodium-fabric-0.6.0+mc1.21.4.jar). */
function guessVersion(names) {
  const count = new Map();
  for (const n of names) {
    const m = /(?:mc|[-_+])(1\.(?:[7-9]|[1-9]\d)(?:\.\d{1,2})?)(?=[-_+.](?:jar|zip)$|[-_+]|$)/i.exec(String(n).split('/').pop() || '');
    if (m) count.set(m[1], (count.get(m[1]) || 0) + 1);
  }
  let best = null;
  for (const [v, c] of count) if (!best || c > best[1]) best = [v, c];
  return best ? best[0] : null;
}

function annotate(r, fileNames) {
  r.needsVersion = !r.mcVersion;
  if (r.needsVersion) r.suggestedVersion = guessVersion(fileNames);
  return r;
}

async function inspect(file) {
  const format = await detect(file);
  return inspectRaw(file, format);
}

async function inspectRaw(file, format) {
  switch (format) {
    case 'nexuspack': {
      const r = await nexuspack.inspect(file);
      const loader = r.manifest.loader && r.manifest.loader.type;
      return { ...annotate({ format, name: r.manifest.name, version: r.manifest.version, mcVersion: r.manifest.minecraft, loader, files: (r.manifest.files || []).length, problems: r.problems, icon: r.icon, description: r.manifest.description }, (r.manifest.files || []).map((f) => f.path)), needsLoader: !LOADERS.includes(loader) };
    }
    case 'mrpack': { const r = await mrpack.parse(file); return annotate({ format, name: r.name, version: r.version, mcVersion: r.mcVersion, loader: r.loader, files: r.files.length, problems: r.problems, description: r.summary }, r.files.map((f) => f.path)); }
    case 'dawnpack': { const r = await dawnpack.parse(file); return annotate({ format, ...r, files: r.files.length }, r.files.map((f) => f.path)); }
    case 'curseforge': return { format, problems: ['CurseForge packs need a CurseForge API key to download mods and are not supported yet.'] };
    default: return { format, problems: ['Unrecognised pack: no nexuspack.json, modrinth.index.json or dawnpack.json found.'] };
  }
}

async function install(file, opts = {}) {
  opts = { ...opts, choice: checkChoice(opts.choice) };
  const format = await detect(file);
  if (format === 'nexuspack') return { format, ...(await nexuspack.install(file, opts)) };
  if (format === 'mrpack') return { format, ...(await mrpack.install(file, opts)) };
  if (format === 'dawnpack') return { format, ...(await dawnpack.install(file, opts)) };
  throw new Error((await inspect(file)).problems.join(' '));
}

module.exports = { detect, inspect, install, guessVersion };
