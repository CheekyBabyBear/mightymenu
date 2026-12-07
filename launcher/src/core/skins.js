'use strict';
/**
 * Skin customizer: a local skin library plus applying skins to a Microsoft account through the
 * official Minecraft Services API (the same calls minecraft.net makes). Offline names have no
 * Mojang profile, so they can only preview skins.
 */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const http = require('./http');
const paths = require('./paths');
const log = require('./logger').scoped('skins');

const API = 'https://api.minecraftservices.com/minecraft/profile';
const dir = () => paths.ensureDir(path.join(paths.root(), 'skins'));
const indexFile = () => path.join(dir(), 'skins.json');

/** Reads PNG width/height from the IHDR chunk; throws if the file is not a valid skin. Pure. */
function checkSkin(buf) {
  const sig = '89504e470d0a1a0a';
  if (buf.length < 24 || buf.subarray(0, 8).toString('hex') !== sig) throw new Error('Skins must be PNG files');
  const w = buf.readUInt32BE(16), h = buf.readUInt32BE(20);
  if (!(w === 64 && (h === 64 || h === 32))) throw new Error(`Skins must be 64x64 or 64x32 pixels (this one is ${w}x${h})`);
  if (buf.length > 1024 * 1024) throw new Error('Skin file too large');
  return { width: w, height: h };
}

function readIndex() { try { return JSON.parse(fs.readFileSync(indexFile(), 'utf8')); } catch { return []; } }
function writeIndex(list) { fs.writeFileSync(indexFile(), JSON.stringify(list, null, 2)); }

function list() {
  return readIndex().map((s) => {
    const file = path.join(dir(), s.file);
    return fs.existsSync(file) ? { ...s, data: `data:image/png;base64,${fs.readFileSync(file).toString('base64')}` } : null;
  }).filter(Boolean);
}

function add(srcFile, name, variant = 'classic') {
  const buf = fs.readFileSync(srcFile);
  checkSkin(buf);
  const id = crypto.createHash('sha1').update(buf).digest('hex').slice(0, 12);
  const file = `${id}.png`;
  fs.writeFileSync(path.join(dir(), file), buf);
  const entry = { id, file, name: String(name || path.basename(srcFile, '.png')).slice(0, 40), variant: variant === 'slim' ? 'slim' : 'classic', added: Date.now() };
  writeIndex([...readIndex().filter((s) => s.id !== id), entry]);
  return entry;
}

function update(id, patch) {
  const list0 = readIndex();
  const s = list0.find((x) => x.id === id);
  if (!s) throw new Error('No such skin');
  if (patch.name != null) s.name = String(patch.name).slice(0, 40);
  if (patch.variant) s.variant = patch.variant === 'slim' ? 'slim' : 'classic';
  writeIndex(list0);
  return s;
}

function remove(id) {
  const list0 = readIndex();
  const s = list0.find((x) => x.id === id);
  if (s) fs.rmSync(path.join(dir(), s.file), { force: true });
  writeIndex(list0.filter((x) => x.id !== id));
  return true;
}

function requireMs(account) {
  if (!account || account.type !== 'microsoft') throw new Error('Skins can only be applied to Microsoft accounts. Offline names have no Mojang profile.');
}

/** Uploads a library skin to the account. */
async function apply(account, id) {
  requireMs(account);
  const s = readIndex().find((x) => x.id === id);
  if (!s) throw new Error('No such skin');
  const buf = fs.readFileSync(path.join(dir(), s.file));
  checkSkin(buf);
  const form = new FormData();
  form.append('variant', s.variant);
  form.append('file', new Blob([buf], { type: 'image/png' }), 'skin.png');
  const res = await http.fetchWithRetry(`${API}/skins`, { method: 'POST', headers: { Authorization: `Bearer ${account.accessToken}` }, body: form });
  if (res.status === 401) throw new Error('Your Microsoft session expired. Please sign in again.');
  if (!res.ok) throw new Error(`Skin upload failed (HTTP ${res.status}): ${(await res.text()).slice(0, 200)}`);
  const profile = await res.json();
  log.info(`Applied skin ${s.name} to ${account.name}`);
  return activeSkin(profile);
}

async function reset(account) {
  requireMs(account);
  const res = await http.fetchWithRetry(`${API}/skins/active`, { method: 'DELETE', headers: { Authorization: `Bearer ${account.accessToken}` } });
  if (!res.ok) throw new Error(`Could not reset skin (HTTP ${res.status})`);
  return activeSkin(await res.json());
}

function activeSkin(profile) {
  const s = (profile.skins || []).find((x) => x.state === 'ACTIVE');
  return s ? { url: s.url, variant: (s.variant || 'CLASSIC').toLowerCase() } : null;
}

/** Current skin of an account as a data URL (cached). Microsoft: from the profile; offline: none. */
async function current(account) {
  if (!account || account.type !== 'microsoft') return null;
  const res = await http.fetchWithRetry(API, { headers: { Authorization: `Bearer ${account.accessToken}` } });
  if (!res.ok) return null;
  const skin = activeSkin(await res.json());
  if (!skin || !/^https?:\/\/textures\.minecraft\.net\//.test(skin.url)) return null;
  const cacheFile = path.join(paths.ensureDir(path.join(paths.cache(), 'skins')), `${account.id}.png`);
  const img = await http.fetchWithRetry(skin.url.replace(/^http:/, 'https:'));
  if (img.ok) fs.writeFileSync(cacheFile, Buffer.from(await img.arrayBuffer()));
  if (!fs.existsSync(cacheFile)) return null;
  return { variant: skin.variant, data: `data:image/png;base64,${fs.readFileSync(cacheFile).toString('base64')}` };
}

/** Last cached skin without network (for quick dashboard paint). */
function cached(accountId) {
  const f = path.join(paths.cache(), 'skins', `${accountId}.png`);
  return fs.existsSync(f) ? `data:image/png;base64,${fs.readFileSync(f).toString('base64')}` : null;
}

module.exports = { list, add, update, remove, apply, reset, current, cached, checkSkin };
