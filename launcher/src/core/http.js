'use strict';
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { ensureDir } = require('./paths');
const log = require('./logger').scoped('http');

const UA = 'NexusLauncher/0.2';

// One shared cancel switch for the current install/download batch (the UI's Cancel button).
let controller = new AbortController();
function cancelAll() { controller.abort(new Error('Download cancelled')); controller = new AbortController(); }
function signal() { return controller.signal; }

async function fetchWithRetry(url, opts = {}, tries = 4) {
  let last;
  for (let i = 0; i < tries; i++) {
    try {
      const res = await fetch(url, { signal: signal(), ...opts, headers: { 'User-Agent': UA, ...(opts.headers || {}) } });
      if (res.status >= 500 || res.status === 429) throw new Error(`HTTP ${res.status} for ${url}`);
      return res;
    } catch (e) {
      last = e;
      if (e.name === 'AbortError' || /cancelled/.test(e.message)) throw new Error('Download cancelled');
      await new Promise((r) => setTimeout(r, 400 * 2 ** i));
    }
  }
  throw last;
}

async function getJson(url, opts) {
  const res = await fetchWithRetry(url, opts);
  if (!res.ok) throw new Error(`HTTP ${res.status} for ${url}: ${(await res.text()).slice(0, 300)}`);
  return res.json();
}

async function postJson(url, body, headers = {}) {
  const res = await fetchWithRetry(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...headers },
    body: JSON.stringify(body),
  });
  const text = await res.text();
  let json; try { json = text ? JSON.parse(text) : {}; } catch { json = { raw: text }; }
  if (!res.ok) { const e = new Error(`HTTP ${res.status} for ${url}: ${text.slice(0, 300)}`); e.status = res.status; e.body = json; throw e; }
  return json;
}

function hashFile(file, algo = 'sha1') {
  return new Promise((resolve, reject) => {
    const h = crypto.createHash(algo);
    fs.createReadStream(file).on('data', (d) => h.update(d)).on('end', () => resolve(h.digest('hex'))).on('error', reject);
  });
}

/** True when `file` exists and matches the expected hash (or size, if no hash is known). */
async function isValid(file, { sha1, sha256, sha512, size } = {}) {
  let st;
  try { st = fs.statSync(file); } catch { return false; }
  if (size != null && st.size !== size) return false;
  if (sha256) return (await hashFile(file, 'sha256')) === sha256.toLowerCase();
  if (sha512) return (await hashFile(file, 'sha512')) === sha512.toLowerCase();
  if (sha1) return (await hashFile(file, 'sha1')) === sha1.toLowerCase();
  return true;
}

/**
 * Downloads `url` to `dest` atomically and verifies the hash. Skips work when the file is already
 * valid. Streams to `<dest>.part` and resumes a partial file with an HTTP Range request when the
 * server supports it. A failed integrity check deletes the partial file.
 */
async function download(url, dest, expect = {}) {
  if (await isValid(dest, expect)) return false;
  ensureDir(path.dirname(dest));
  const tmp = `${dest}.part`;
  let have = 0;
  try { have = fs.statSync(tmp).size; } catch { have = 0; }
  if (expect.size != null && have >= expect.size) { fs.rmSync(tmp, { force: true }); have = 0; }
  const res = await fetchWithRetry(url, have > 0 ? { headers: { Range: `bytes=${have}-` } } : {});
  if (!res.ok) throw new Error(`HTTP ${res.status} downloading ${url}`);
  const append = have > 0 && res.status === 206;
  const out = fs.createWriteStream(tmp, { flags: append ? 'a' : 'w' });
  try {
    for await (const chunk of res.body) {
      if (!out.write(chunk)) await new Promise((r) => out.once('drain', r));
    }
  } finally {
    await new Promise((r) => out.end(r));
  }
  if (!(await isValid(tmp, expect))) {
    fs.rmSync(tmp, { force: true });
    throw new Error(`Integrity check failed for ${url}`);
  }
  fs.renameSync(tmp, dest);
  return true;
}

/**
 * Runs download jobs with bounded concurrency. Each job: { url, dest, sha1?, sha512?, size? }.
 * onProgress(done, total, job) is called after each job.
 */
async function downloadAll(jobs, onProgress = () => {}, concurrency = 16) {
  let i = 0, done = 0;
  const sig = signal();
  const errors = [];
  async function worker() {
    while (i < jobs.length) {
      const job = jobs[i++];
      if (sig.aborted) break;
      try { await download(job.url, job.dest, job); } catch (e) { errors.push(e); if (/cancelled/.test(e.message)) break; log.error(`download failed ${job.url}`, e); }
      onProgress(++done, jobs.length, job);
    }
  }
  await Promise.all(Array.from({ length: Math.min(concurrency, jobs.length || 1) }, worker));
  if (errors.some((e) => /cancelled/.test(e.message))) throw new Error('Download cancelled');
  if (errors.length) throw new Error(`${errors.length} download(s) failed; first: ${errors[0].message}`);
}

module.exports = { getJson, postJson, download, downloadAll, hashFile, isValid, fetchWithRetry, cancelAll, signal, UA };
