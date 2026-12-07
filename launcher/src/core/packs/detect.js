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

async function detect(file) {
  const names = new Set();
  await archive.forEachEntry(file, async (e) => { if (!e.fileName.includes('/')) names.add(e.fileName); });
  if (names.has('nexuspack.json')) return 'nexuspack';
  if (names.has('modrinth.index.json')) return 'mrpack';
  if (names.has('dawnpack.json')) return 'dawnpack';
  if (names.has('manifest.json')) return 'curseforge';
  return 'unknown';
}

async function inspect(file) {
  const format = await detect(file);
  switch (format) {
    case 'nexuspack': { const r = await nexuspack.inspect(file); return { format, name: r.manifest.name, version: r.manifest.version, mcVersion: r.manifest.minecraft, loader: r.manifest.loader && r.manifest.loader.type, files: (r.manifest.files || []).length, problems: r.problems, icon: r.icon, description: r.manifest.description }; }
    case 'mrpack': { const r = await mrpack.parse(file); return { format, name: r.name, version: r.version, mcVersion: r.mcVersion, loader: r.loader, files: r.files.length, problems: r.problems, description: r.summary }; }
    case 'dawnpack': { const r = await dawnpack.parse(file); return { format, ...r, files: r.files.length }; }
    case 'curseforge': return { format, problems: ['CurseForge packs need a CurseForge API key to download mods and are not supported yet.'] };
    default: return { format, problems: ['Unrecognised pack: no nexuspack.json, modrinth.index.json or dawnpack.json found.'] };
  }
}

async function install(file, opts) {
  const format = await detect(file);
  if (format === 'nexuspack') return { format, ...(await nexuspack.install(file, opts)) };
  if (format === 'mrpack') return { format, ...(await mrpack.install(file, opts)) };
  if (format === 'dawnpack') return { format, ...(await dawnpack.install(file, opts)) };
  throw new Error((await inspect(file)).problems.join(' '));
}

module.exports = { detect, inspect, install };
