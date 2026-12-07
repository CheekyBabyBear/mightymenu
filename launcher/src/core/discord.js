'use strict';
/**
 * Optional Discord Rich Presence over Discord's local IPC pipe (no extra dependency, nothing
 * leaves the PC except to the Discord app). Needs a Discord application ID (Settings >
 * Discord); without one, or when Discord is closed, it quietly does nothing.
 */
const net = require('net');
const path = require('path');
const crypto = require('crypto');
const log = require('./logger').scoped('discord');

let sock = null, ready = false, clientId = null, pending = null;

function pipePath(i) {
  if (process.platform === 'win32') return `\\\\?\\pipe\\discord-ipc-${i}`;
  const base = process.env.XDG_RUNTIME_DIR || process.env.TMPDIR || process.env.TMP || '/tmp';
  return path.join(base, `discord-ipc-${i}`);
}

function encode(op, data) {
  const json = Buffer.from(JSON.stringify(data), 'utf8');
  const head = Buffer.alloc(8);
  head.writeInt32LE(op, 0);
  head.writeInt32LE(json.length, 4);
  return Buffer.concat([head, json]);
}

function connectOne(i) {
  return new Promise((resolve, reject) => {
    const s = net.createConnection(pipePath(i));
    s.once('connect', () => resolve(s));
    s.once('error', reject);
  });
}

async function connect(id) {
  if (sock && clientId === id) return;
  disconnect();
  clientId = id;
  for (let i = 0; i < 10; i++) {
    try { sock = await connectOne(i); break; } catch { /* try next pipe */ }
  }
  if (!sock) throw new Error('Discord is not running');
  sock.on('data', (buf) => {
    try {
      const op = buf.readInt32LE(0);
      const msg = JSON.parse(buf.subarray(8, 8 + buf.readInt32LE(4)).toString('utf8'));
      if (op === 1 && msg.evt === 'READY') { ready = true; if (pending) { send(pending); pending = null; } }
      if (msg.evt === 'ERROR') log.warn(`Discord: ${msg.data && msg.data.message}`);
    } catch { /* ignore malformed frames */ }
  });
  sock.on('close', () => { sock = null; ready = false; });
  sock.on('error', () => {});
  sock.write(encode(0, { v: 1, client_id: id }));
}

function send(activity) {
  if (!sock) return;
  sock.write(encode(1, { cmd: 'SET_ACTIVITY', args: { pid: process.pid, activity }, nonce: crypto.randomUUID() }));
}

/** Builds the activity text. Pure, so it can be tested. */
function activityFor({ version, mode, inGame, start }) {
  return {
    details: inGame ? `Playing NEXUS CLIENT ${version ? `· ${version}` : ''}`.trim() : 'In the NEXUS CLIENT launcher',
    state: `${mode === 'NEXUS' ? 'Nexus' : 'Normal'} mode`,
    timestamps: inGame && start ? { start: Math.floor(start / 1000) } : undefined,
    instance: false,
  };
}

async function update(settings, info) {
  if (!settings.discordRpc || !settings.discordClientId) { clear(); return { active: false, reason: settings.discordRpc ? 'Add a Discord application ID in Settings' : 'Turned off' }; }
  try {
    await connect(settings.discordClientId);
    const act = activityFor(info);
    if (ready) send(act); else pending = act;
    return { active: true };
  } catch (e) {
    return { active: false, reason: e.message };
  }
}

function clear() { if (sock && ready) send(null); }
function disconnect() { if (sock) { try { sock.destroy(); } catch { /* ignore */ } } sock = null; ready = false; }

module.exports = { update, clear, disconnect, activityFor, encode };
