'use strict';
const fs = require('fs');
const path = require('path');
const paths = require('./paths');

const listeners = new Set();
let stream = null;

function open() {
  if (stream) return;
  try {
    paths.ensureDir(paths.logs());
    stream = fs.createWriteStream(path.join(paths.logs(), 'launcher.log'), { flags: 'a' });
  } catch { /* logging must never crash the launcher */ }
}

function write(level, scope, msg) {
  const line = `[${new Date().toISOString()}] [${level}] [${scope}] ${msg}`;
  open();
  if (stream) stream.write(line + '\n');
  if (process.env.NEXUS_DEBUG || level !== 'DEBUG') console.log(line);
  for (const l of listeners) { try { l({ level, scope, msg, line }); } catch { /* ignore */ } }
}

function scoped(scope) {
  return {
    debug: (m) => write('DEBUG', scope, m),
    info: (m) => write('INFO', scope, m),
    warn: (m) => write('WARN', scope, m),
    error: (m, e) => write('ERROR', scope, e ? `${m}: ${e.stack || e}` : m),
  };
}

module.exports = { scoped, onLog: (fn) => { listeners.add(fn); return () => listeners.delete(fn); } };
