'use strict';
/**
 * Microsoft -> Xbox Live -> XSTS -> Minecraft Services authentication (device code flow),
 * plus offline accounts for single-player/LAN. Tokens are encrypted at rest by a
 * caller-supplied cipher (Electron safeStorage in the app). Without a cipher, Microsoft
 * accounts live in memory only.
 *
 * Note: Minecraft Services only accepts Azure app client IDs that Mojang has approved.
 * Set yours under Settings > Account (or NEXUS_MSA_CLIENT_ID).
 */
const fs = require('fs');
const crypto = require('crypto');
const paths = require('./paths');
const http = require('./http');
const log = require('./logger').scoped('auth');

const SCOPE = 'XboxLive.signin offline_access';
const MS_BASE = 'https://login.microsoftonline.com/consumers/oauth2/v2.0';

let cipher = null; // { encrypt(str)->Buffer, decrypt(Buffer)->str }
let memory = { accounts: [], selected: null };

function setCipher(c) { cipher = c; load(); }

function load() {
  try {
    if (!fs.existsSync(paths.accounts())) return;
    const raw = fs.readFileSync(paths.accounts());
    let text;
    if (cipher) {
      // A file written without encryption (e.g. by the CLI) is plain JSON: read it and
      // re-save it encrypted.
      try { text = cipher.decrypt(raw); } catch { text = raw.toString('utf8'); JSON.parse(text); setImmediate(save); }
    } else {
      text = raw.toString('utf8');
      if (!text.trimStart().startsWith('{')) { log.warn('Saved accounts are encrypted; open the desktop app to use them'); return; }
    }
    memory = JSON.parse(text);
  } catch (e) { log.error('Could not read saved accounts', e); }
}

function save() {
  const persist = cipher ? memory : { ...memory, accounts: memory.accounts.filter((a) => a.type === 'offline') };
  const text = JSON.stringify(persist);
  paths.ensureDir(paths.root());
  fs.writeFileSync(paths.accounts(), cipher ? cipher.encrypt(text) : Buffer.from(text, 'utf8'));
}

function form(obj) { return new URLSearchParams(obj).toString(); }

async function postForm(url, body) {
  const res = await http.fetchWithRetry(url, { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body: form(body) });
  const json = await res.json().catch(() => ({}));
  return { ok: res.ok, json };
}

/** Step 1: returns { user_code, verification_uri, device_code, interval, expires_in, message }. */
async function startDeviceCode(clientId) {
  if (!clientId) throw new Error('No Microsoft client ID configured. Add an approved Azure app client ID in Settings.');
  const r = await postForm(`${MS_BASE}/devicecode`, { client_id: clientId, scope: SCOPE });
  if (!r.ok) throw new Error(`Device code request failed: ${r.json.error_description || r.json.error}`);
  return r.json;
}

/** Step 2: polls until the user finishes signing in, then completes the Minecraft login. */
async function pollDeviceCode(clientId, dc, { signal } = {}) {
  const deadline = Date.now() + dc.expires_in * 1000;
  let interval = (dc.interval || 5) * 1000;
  while (Date.now() < deadline) {
    if (signal && signal.aborted) throw new Error('Sign-in cancelled');
    await new Promise((r) => setTimeout(r, interval));
    const r = await postForm(`${MS_BASE}/token`, { grant_type: 'urn:ietf:params:oauth:grant-type:device_code', client_id: clientId, device_code: dc.device_code });
    if (r.ok) return completeLogin(clientId, r.json);
    if (r.json.error === 'authorization_pending') continue;
    if (r.json.error === 'slow_down') { interval += 5000; continue; }
    throw new Error(`Sign-in failed: ${r.json.error_description || r.json.error}`);
  }
  throw new Error('Sign-in code expired');
}

async function xboxChain(msAccessToken) {
  const xbl = await http.postJson('https://user.auth.xboxlive.com/user/authenticate', {
    Properties: { AuthMethod: 'RPS', SiteName: 'user.auth.xboxlive.com', RpsTicket: `d=${msAccessToken}` },
    RelyingParty: 'http://auth.xboxlive.com', TokenType: 'JWT',
  });
  let xsts;
  try {
    xsts = await http.postJson('https://xsts.auth.xboxlive.com/xsts/authorize', {
      Properties: { SandboxId: 'RETAIL', UserTokens: [xbl.Token] },
      RelyingParty: 'rp://api.minecraftservices.com/', TokenType: 'JWT',
    });
  } catch (e) {
    const code = e.body && e.body.XErr;
    const reasons = { 2148916233: 'This Microsoft account has no Xbox profile. Sign in at minecraft.net once to create one.', 2148916235: 'Xbox Live is not available in your country.', 2148916238: 'Child account: an adult must add it to a Microsoft family.' };
    throw new Error(reasons[code] || `Xbox authorization failed (${code || e.message})`);
  }
  const uhs = xsts.DisplayClaims.xui[0].uhs;
  const mc = await http.postJson('https://api.minecraftservices.com/authentication/login_with_xbox', { identityToken: `XBL3.0 x=${uhs};${xsts.Token}` });
  return { mcToken: mc.access_token, mcExpires: Date.now() + mc.expires_in * 1000, xuid: (xsts.DisplayClaims.xui[0].xid || '') };
}

async function completeLogin(clientId, msToken) {
  const { mcToken, mcExpires, xuid } = await xboxChain(msToken.access_token);
  let profile;
  try {
    profile = await http.getJson('https://api.minecraftservices.com/minecraft/profile', { headers: { Authorization: `Bearer ${mcToken}` } });
  } catch (e) {
    throw new Error('This account does not own Minecraft: Java Edition (no profile found).');
  }
  const account = {
    type: 'microsoft', id: profile.id, name: profile.name, xuid,
    accessToken: mcToken, expires: mcExpires, refreshToken: msToken.refresh_token, clientId,
    skin: (profile.skins || []).find((s) => s.state === 'ACTIVE')?.url || null,
  };
  upsert(account);
  log.info(`Signed in as ${account.name}`);
  return publicAccount(account);
}

/** Refreshes a Microsoft account's Minecraft token if it is close to expiring. */
async function ensureFresh(account) {
  if (account.type !== 'microsoft') return account;
  if (account.expires - Date.now() > 5 * 60 * 1000) return account;
  const r = await postForm(`${MS_BASE}/token`, { grant_type: 'refresh_token', client_id: account.clientId, refresh_token: account.refreshToken, scope: SCOPE });
  if (!r.ok) throw new Error('Your Microsoft session expired. Please sign in again.');
  const { mcToken, mcExpires, xuid } = await xboxChain(r.json.access_token);
  Object.assign(account, { accessToken: mcToken, expires: mcExpires, refreshToken: r.json.refresh_token || account.refreshToken, xuid });
  upsert(account);
  return account;
}

function offlineUuid(name) {
  const md5 = crypto.createHash('md5').update(`OfflinePlayer:${name}`).digest();
  md5[6] = (md5[6] & 0x0f) | 0x30; md5[8] = (md5[8] & 0x3f) | 0x80;
  return md5.toString('hex');
}

function addOffline(name) {
  if (!/^[A-Za-z0-9_]{3,16}$/.test(name)) throw new Error('Offline names must be 3-16 letters, digits or underscores.');
  const account = { type: 'offline', id: offlineUuid(name), name, accessToken: '0', xuid: '' };
  upsert(account);
  return publicAccount(account);
}

function upsert(account) {
  memory.accounts = memory.accounts.filter((a) => a.id !== account.id);
  memory.accounts.push(account);
  memory.selected = account.id;
  save();
}

function status(a) {
  if (a.type !== 'microsoft') return 'offline';
  if (a.expires - Date.now() > 0) return 'active';
  return a.refreshToken ? 'refresh' : 'expired';
}
function publicAccount(a) { return { type: a.type, id: a.id, name: a.name, skin: a.skin || null, status: status(a) }; }
function getFull(id) { return memory.accounts.find((a) => a.id === id) || null; }
/** Re-checks a Microsoft account now (refreshes tokens if needed). */
async function verify(id) {
  const a = getFull(id);
  if (!a) throw new Error('No such account');
  if (a.type !== 'microsoft') return publicAccount(a);
  a.expires = Math.min(a.expires, Date.now()); // force a refresh
  try { await ensureFresh(a); } catch (e) { a.refreshToken = a.refreshToken || null; upsertQuiet(a); throw e; }
  return publicAccount(a);
}
function upsertQuiet(account) { const sel = memory.selected; upsert(account); memory.selected = sel; save(); }
function list() { return { accounts: memory.accounts.map(publicAccount), selected: memory.selected }; }
function select(id) { if (memory.accounts.some((a) => a.id === id)) { memory.selected = id; save(); } return list(); }
function remove(id) { memory.accounts = memory.accounts.filter((a) => a.id !== id); if (memory.selected === id) memory.selected = memory.accounts[0]?.id || null; save(); return list(); }
function selectedFull() { return memory.accounts.find((a) => a.id === memory.selected) || null; }

module.exports = { getFull, verify, setCipher, load, startDeviceCode, pollDeviceCode, ensureFresh, addOffline, list, select, remove, selectedFull, offlineUuid };
