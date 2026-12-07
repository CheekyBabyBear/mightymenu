'use strict';
const path = require('path');
const os = require('os');
const fs = require('fs');

/** Root data directory. Override with NEXUS_HOME (used by tests and portable installs). */
function root() {
  if (process.env.NEXUS_HOME) return path.resolve(process.env.NEXUS_HOME);
  const base = process.platform === 'win32'
    ? (process.env.APPDATA || path.join(os.homedir(), 'AppData', 'Roaming'))
    : process.platform === 'darwin'
      ? path.join(os.homedir(), 'Library', 'Application Support')
      : (process.env.XDG_DATA_HOME || path.join(os.homedir(), '.local', 'share'));
  return path.join(base, 'NexusClient');
}

const p = {
  root,
  versions: () => path.join(root(), 'versions'),
  libraries: () => path.join(root(), 'libraries'),
  assets: () => path.join(root(), 'assets'),
  runtimes: () => path.join(root(), 'runtimes'),
  instances: () => path.join(root(), 'instances'),
  natives: (id) => path.join(root(), 'natives', id),
  logs: () => path.join(root(), 'logs'),
  // Settings > Download location can move the cache (downloads in progress, news, skins).
  cache: () => {
    try {
      const cfg = JSON.parse(fs.readFileSync(path.join(root(), 'launcher.json'), 'utf8'));
      if (cfg.downloadDir && path.isAbsolute(cfg.downloadDir)) return cfg.downloadDir;
    } catch { /* default */ }
    return path.join(root(), 'cache');
  },
  config: () => path.join(root(), 'launcher.json'),
  accounts: () => path.join(root(), 'accounts.dat'),
};

function ensureDir(d) { fs.mkdirSync(d, { recursive: true }); return d; }

/**
 * Resolves `rel` inside `base` and refuses anything that would escape it
 * (absolute paths, drive letters, `..` segments, NUL bytes). Used for every
 * path that comes from an imported file.
 */
function safeJoin(base, rel) {
  if (typeof rel !== 'string' || rel.length === 0 || rel.includes('\0')) {
    throw new Error(`Unsafe path: ${JSON.stringify(rel)}`);
  }
  const norm = rel.replace(/\\/g, '/');
  if (norm.startsWith('/') || /^[a-zA-Z]:/.test(norm) || norm.split('/').some((s) => s === '..')) {
    throw new Error(`Unsafe path: ${rel}`);
  }
  const resolvedBase = path.resolve(base);
  const out = path.resolve(resolvedBase, norm);
  if (out !== resolvedBase && !out.startsWith(resolvedBase + path.sep)) {
    throw new Error(`Path escapes target directory: ${rel}`);
  }
  return out;
}

module.exports = { ...p, ensureDir, safeJoin };
