'use strict';
/** Launcher settings + instance (profile) storage. */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const paths = require('./paths');

const DEFAULTS = {
  memoryMb: 4096,
  javaPath: '',
  jvmArgs: '',
  msaClientId: process.env.NEXUS_MSA_CLIENT_ID || '',
  closeOnLaunch: false,
  lastInstance: null,
  lastMode: 'NORMAL',
  autoUpdate: true,
  updateUrl: '',
  theme: 'christmas',
  // appearance
  christmasEffects: true,
  snowIntensity: 60,          // flakes, 0-150
  background: 'aurora',       // aurora | snowfield | night | plain
  accentColor: '',            // '' = mode colour, else #rrggbb
  animations: 'full',         // full | reduced | off
  language: 'en',
  // behaviour
  startMinimized: false,
  openAtLogin: false,
  launchBehavior: 'keep',     // keep | minimize | hide
  checkUpdatesOnStart: true,
  notifyUpdates: true,
  notifyGameExit: true,
  downloadDir: '',            // '' = default cache folder
  logLevel: 'info',           // info | debug
  // integrations
  discordRpc: false,
  discordClientId: '',
  newsUrl: '',
  clientFeedUrl: '',
  baritonePrompt: 'ask',      // ask | never
  accountSwitcherPrompt: 'ask', // ask | never: offer In-Game Account Switcher for offline launches
  // launch
  minMemoryMb: 1024,
  width: 1280,
  height: 720,
  fullscreen: false,
  gameArgs: '',
  // per-mode memory: { NORMAL: { instance, memoryMb, jvmArgs }, NEXUS: {...} }
  modes: { NORMAL: {}, NEXUS: {} },
};

const SETTING_KEYS = Object.keys(DEFAULTS);

function readJson(file, fallback) {
  try { return JSON.parse(fs.readFileSync(file, 'utf8')); } catch { return fallback; }
}
function writeJson(file, data) {
  paths.ensureDir(path.dirname(file));
  const tmp = `${file}.tmp`;
  fs.writeFileSync(tmp, JSON.stringify(data, null, 2));
  fs.renameSync(tmp, file);
}

function getSettings() { return { ...DEFAULTS, ...readJson(paths.config(), {}) }; }

/** Settings for one mode: per-mode overrides on top of the shared launch settings. */
function modeSettings(mode, s = getSettings()) {
  const m = (s.modes && s.modes[mode]) || {};
  return { instance: m.instance || s.lastInstance, memoryMb: m.memoryMb || s.memoryMb, jvmArgs: m.jvmArgs != null ? m.jvmArgs : s.jvmArgs };
}

function setModeSettings(mode, patch) {
  if (!['NORMAL', 'NEXUS'].includes(mode)) throw new Error('Unknown mode');
  const s = getSettings();
  const cur = (s.modes && s.modes[mode]) || {};
  const clean = {};
  if (patch.instance !== undefined) clean.instance = patch.instance ? String(patch.instance).slice(0, 80) : null;
  if (patch.memoryMb !== undefined) clean.memoryMb = Math.max(1024, Math.min(65536, Number(patch.memoryMb) || 4096));
  if (patch.jvmArgs !== undefined) clean.jvmArgs = String(patch.jvmArgs).slice(0, 2000);
  return setSettings({ modes: { ...s.modes, [mode]: { ...cur, ...clean } } });
}

function resetSettings() {
  const keep = readJson(paths.config(), {});
  // Keep things that are not preferences: the approved Microsoft client ID and last instance.
  writeJson(paths.config(), { msaClientId: keep.msaClientId || DEFAULTS.msaClientId, lastInstance: keep.lastInstance || null });
  return getSettings();
}
function setSettings(patch) {
  const next = { ...getSettings(), ...patch };
  next.memoryMb = Math.max(1024, Math.min(65536, Number(next.memoryMb) || DEFAULTS.memoryMb));
  if (!['NORMAL', 'NEXUS'].includes(next.lastMode)) next.lastMode = 'NORMAL';
  next.minMemoryMb = Math.max(512, Math.min(next.memoryMb, Number(next.minMemoryMb) || 1024));
  next.width = Math.max(640, Math.min(7680, Number(next.width) || 1280));
  next.height = Math.max(480, Math.min(4320, Number(next.height) || 720));
  next.snowIntensity = Math.max(0, Math.min(150, Number(next.snowIntensity) || 0));
  if (!['full', 'reduced', 'off'].includes(next.animations)) next.animations = 'full';
  if (!['keep', 'minimize', 'hide'].includes(next.launchBehavior)) next.launchBehavior = 'keep';
  if (!['ask', 'never'].includes(next.baritonePrompt)) next.baritonePrompt = 'ask';
  if (!['ask', 'never'].includes(next.accountSwitcherPrompt)) next.accountSwitcherPrompt = 'ask';
  if (next.accentColor && !/^#[0-9a-fA-F]{6}$/.test(next.accentColor)) next.accentColor = '';
  next.modes = { NORMAL: { ...(next.modes && next.modes.NORMAL) }, NEXUS: { ...(next.modes && next.modes.NEXUS) } };
  writeJson(paths.config(), next);
  return next;
}

// ---------- Instances ----------
function instanceDir(id) { return path.join(paths.instances(), id); }
function instanceFile(id) { return path.join(instanceDir(id), 'nexus-instance.json'); }

function listInstances() {
  const dir = paths.instances();
  if (!fs.existsSync(dir)) return [];
  return fs.readdirSync(dir).map((id) => readJson(instanceFile(id), null)).filter(Boolean)
    .sort((a, b) => (b.lastPlayed || 0) - (a.lastPlayed || 0));
}

function getInstance(id) { return readJson(instanceFile(id), null); }

function slug(name) {
  return (name || 'instance').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '').slice(0, 40) || 'instance';
}

function createInstance({ name, mcVersion, loader = 'fabric', loaderVersion = null, source = null }) {
  if (!mcVersion) throw new Error('Minecraft version is required');
  let id = slug(name);
  while (fs.existsSync(instanceDir(id))) id = `${slug(name)}-${crypto.randomBytes(2).toString('hex')}`;
  const inst = { id, name: name || id, mcVersion, loader, loaderVersion, source, created: Date.now(), lastPlayed: 0, memoryMb: null, jvmArgs: '', gameArgs: '', gameDir: '', withNexus: loader === 'fabric' };
  paths.ensureDir(path.join(instanceDir(id), 'mods'));
  writeJson(instanceFile(id), inst);
  return inst;
}

function updateInstance(id, patch) {
  const inst = getInstance(id);
  if (!inst) throw new Error(`No instance ${id}`);
  const next = { ...inst, ...patch, id };
  writeJson(instanceFile(id), next);
  return next;
}

function deleteInstance(id) {
  const dir = instanceDir(id);
  if (!fs.existsSync(instanceFile(id))) throw new Error('Not an instance directory');
  fs.rmSync(dir, { recursive: true, force: true });
}

module.exports = { DEFAULTS, SETTING_KEYS, modeSettings, setModeSettings, resetSettings, getSettings, setSettings, listInstances, getInstance, createInstance, updateInstance, deleteInstance, instanceDir, readJson, writeJson };
