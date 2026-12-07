'use strict';
/** Minimal Modrinth API client: project versions, search, hash lookups. */
const path = require('path');
const http = require('./http');

const API = 'https://api.modrinth.com/v2';

async function projectVersions(slug, { gameVersion, loader } = {}) {
  const q = new URLSearchParams();
  if (gameVersion) q.set('game_versions', JSON.stringify([gameVersion]));
  if (loader) q.set('loaders', JSON.stringify([loader]));
  return http.getJson(`${API}/project/${encodeURIComponent(slug)}/version?${q}`);
}

async function search(query, { gameVersion, loader, type = 'mod', limit = 20, offset = 0 } = {}) {
  const facets = [[`project_type:${type}`]];
  if (gameVersion) facets.push([`versions:${gameVersion}`]);
  if (loader && type === 'mod') facets.push([`categories:${loader}`]);
  const q = new URLSearchParams({ query: query || '', limit: String(limit), offset: String(offset), facets: JSON.stringify(facets) });
  return http.getJson(`${API}/search?${q}`);
}

/** Downloads the newest compatible primary file of `slug` into `dir`. Returns the file path. */
async function installLatest(slug, dir, { gameVersion, loader }) {
  const versions = await projectVersions(slug, { gameVersion, loader });
  if (!versions.length) throw new Error(`${slug} has no build for ${loader} ${gameVersion}`);
  const v = versions.find((x) => x.version_type === 'release') || versions[0];
  const file = v.files.find((f) => f.primary) || v.files[0];
  if (!file || !file.hashes || !file.hashes.sha512) throw new Error(`${slug} has no published checksum; not installing it automatically`);
  if (new URL(file.url).hostname !== 'cdn.modrinth.com') throw new Error(`Unexpected download location for ${slug}; refusing`);
  const dest = path.join(dir, path.basename(file.filename));
  await http.download(file.url, dest, { sha512: file.hashes.sha512, size: file.size });
  return { dest, version: v };
}

module.exports = { projectVersions, search, installLatest, API };
