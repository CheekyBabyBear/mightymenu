'use strict';
/**
 * News and changelog from a structured manifest, so announcements change without a new launcher
 * release. Order: remote feed (Settings > Updates > News URL, https only) -> last good cached
 * copy -> the manifest bundled with the launcher.
 *
 * Manifest: { schema: 1, latestClient, supported: ["1.21.11"], items: [{ id, date, type, title, body, tags }] }
 * type is one of: update, feature, fix, versions, compat, announcement, community.
 */
const fs = require('fs');
const path = require('path');
const http = require('./http');
const paths = require('./paths');
const log = require('./logger').scoped('news');

const TYPES = ['update', 'feature', 'fix', 'versions', 'compat', 'announcement', 'community'];

function bundled() {
  const file = path.join(__dirname, '..', '..', 'resources', 'news.json');
  try { return JSON.parse(fs.readFileSync(file, 'utf8')); } catch { return { schema: 1, items: [] }; }
}

function validate(m) {
  if (!m || typeof m !== 'object' || !Array.isArray(m.items)) throw new Error('Bad news manifest');
  const items = m.items.filter((i) => i && typeof i.title === 'string').slice(0, 100).map((i) => ({
    id: String(i.id || i.title).slice(0, 80),
    date: String(i.date || '').slice(0, 30),
    type: TYPES.includes(i.type) ? i.type : 'announcement',
    title: String(i.title).slice(0, 160),
    body: String(i.body || '').slice(0, 4000),
    tags: Array.isArray(i.tags) ? i.tags.map(String).slice(0, 8) : [],
  }));
  items.sort((a, b) => b.date.localeCompare(a.date));
  return { schema: 1, latestClient: m.latestClient ? String(m.latestClient) : null, supported: Array.isArray(m.supported) ? m.supported.map(String) : [], items };
}

async function load(url) {
  const cache = path.join(paths.cache(), 'news.json');
  if (url) {
    try {
      if (!/^https:\/\//.test(url)) throw new Error('News URL must use https');
      const m = validate(await http.getJson(url));
      paths.ensureDir(path.dirname(cache));
      fs.writeFileSync(cache, JSON.stringify(m));
      return { ...m, source: 'online' };
    } catch (e) { log.warn(`News feed unavailable: ${e.message}`); }
    try { return { ...validate(JSON.parse(fs.readFileSync(cache, 'utf8'))), source: 'cached' }; } catch { /* fall through */ }
  }
  return { ...validate(bundled()), source: 'bundled' };
}

module.exports = { load, validate, TYPES };
