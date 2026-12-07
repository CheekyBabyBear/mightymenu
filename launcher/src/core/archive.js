'use strict';
/**
 * Safe zip handling for every imported archive (modpacks, NexusPacks, runtimes).
 * - Rejects zip-slip paths, absolute paths, symlinks.
 * - Caps entry count and total uncompressed size (zip-bomb protection).
 * - Never executes anything it extracts.
 */
const fs = require('fs');
const path = require('path');
const yauzl = require('yauzl');
const yazl = require('yazl');
const { safeJoin, ensureDir } = require('./paths');

const LIMITS = { maxEntries: 100000, maxTotalBytes: 8 * 1024 ** 3, maxEntryBytes: 2 * 1024 ** 3 };

function openZip(file) {
  return new Promise((resolve, reject) => {
    yauzl.open(file, { lazyEntries: true, autoClose: false, strictFileNames: false, validateEntrySizes: true }, (err, zip) => (err ? reject(err) : resolve(zip)));
  });
}

function isSymlink(entry) {
  const mode = (entry.externalFileAttributes >>> 16) & 0o170000;
  return mode === 0o120000;
}

/** Iterates entries: cb(entry, readBuffer) where readBuffer() resolves to the entry bytes. */
async function forEachEntry(file, cb, limits = LIMITS) {
  const zip = await openZip(file);
  let count = 0, total = 0;
  try {
    await new Promise((resolve, reject) => {
      zip.on('error', reject);
      zip.on('end', resolve);
      zip.on('entry', async (entry) => {
        try {
          if (++count > limits.maxEntries) throw new Error('Archive has too many entries');
          total += entry.uncompressedSize;
          if (entry.uncompressedSize > limits.maxEntryBytes || total > limits.maxTotalBytes) throw new Error('Archive is too large when extracted');
          if (isSymlink(entry)) throw new Error(`Archive contains a symlink: ${entry.fileName}`);
          const readBuffer = () => new Promise((res, rej) => {
            zip.openReadStream(entry, (e, s) => {
              if (e) return rej(e);
              const chunks = []; let n = 0;
              s.on('data', (c) => { n += c.length; if (n > limits.maxEntryBytes) { s.destroy(); rej(new Error('Entry too large')); } else chunks.push(c); });
              s.on('end', () => res(Buffer.concat(chunks)));
              s.on('error', rej);
            });
          });
          await cb(entry, readBuffer);
          zip.readEntry();
        } catch (e) { reject(e); }
      });
      zip.readEntry();
    });
  } finally { zip.close(); }
}

/** Reads one entry as a Buffer, or null if missing. */
async function readEntry(file, name) {
  let out = null;
  await forEachEntry(file, async (e, read) => { if (e.fileName === name) out = await read(); });
  return out;
}

/**
 * Extracts entries whose names start with `prefix` into `dest`, stripping the prefix.
 * filter(relName) can skip entries. Returns the list of written relative paths.
 */
async function extract(file, dest, { prefix = '', filter = () => true } = {}) {
  ensureDir(dest);
  const written = [];
  await forEachEntry(file, async (entry, read) => {
    const name = entry.fileName;
    if (!name.startsWith(prefix)) return;
    const rel = name.slice(prefix.length);
    if (!rel || !filter(rel)) return;
    const target = safeJoin(dest, rel);
    if (rel.endsWith('/')) { ensureDir(target); return; }
    ensureDir(path.dirname(target));
    fs.writeFileSync(target, await read());
    written.push(rel);
  });
  return written;
}

/** Creates a zip. files: [{ name, path? , data? }]. */
function createZip(outFile, files) {
  return new Promise((resolve, reject) => {
    const z = new yazl.ZipFile();
    for (const f of files) {
      const name = f.name.replace(/\\/g, '/');
      if (f.data != null) z.addBuffer(Buffer.isBuffer(f.data) ? f.data : Buffer.from(f.data), name);
      else z.addFile(f.path, name);
    }
    ensureDir(path.dirname(outFile));
    z.outputStream.pipe(fs.createWriteStream(outFile)).on('close', resolve).on('error', reject);
    z.end();
  });
}

module.exports = { forEachEntry, readEntry, extract, createZip, LIMITS };
