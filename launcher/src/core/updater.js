'use strict';
/**
 * Update checker. Reads a JSON feed: { version, notes, url, sha512 } (url = installer).
 * The launcher downloads the installer, verifies the sha512 and asks the user before
 * running it. Without a configured feed URL this reports "no feed configured".
 */
const path = require('path');
const http = require('./http');
const paths = require('./paths');

function newer(a, b) {
  const pa = String(a).split(/[.-]/).map((x) => parseInt(x, 10) || 0);
  const pb = String(b).split(/[.-]/).map((x) => parseInt(x, 10) || 0);
  for (let i = 0; i < Math.max(pa.length, pb.length); i++) {
    if ((pa[i] || 0) !== (pb[i] || 0)) return (pa[i] || 0) > (pb[i] || 0);
  }
  return false;
}

async function check(feedUrl, current) {
  if (!feedUrl) return { available: false, reason: 'No update feed configured (Settings > Updates).' };
  if (!/^https:\/\//.test(feedUrl)) throw new Error('Update feed must use https');
  const feed = await http.getJson(feedUrl);
  if (!feed.version || !newer(feed.version, current)) return { available: false, current, latest: feed.version };
  return { available: true, current, latest: feed.version, notes: feed.notes || '', url: feed.url, sha512: feed.sha512 };
}

async function download(info) {
  if (!info.sha512) throw new Error('Update has no checksum; refusing to download');
  const dest = path.join(paths.cache(), 'updates', path.basename(new URL(info.url).pathname));
  await http.download(info.url, dest, { sha512: info.sha512 });
  return dest;
}

module.exports = { check, download, newer };
