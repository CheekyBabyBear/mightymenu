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
  theme: 'nexus-dark',
};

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
function setSettings(patch) {
  const next = { ...getSettings(), ...patch };
  next.memoryMb = Math.max(1024, Math.min(65536, Number(next.memoryMb) || DEFAULTS.memoryMb));
  if (!['NORMAL', 'NEXUS'].includes(next.lastMode)) next.lastMode = 'NORMAL';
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
  const inst = { id, name: name || id, mcVersion, loader, loaderVersion, source, created: Date.now(), lastPlayed: 0, memoryMb: null, jvmArgs: '', withNexus: loader === 'fabric' };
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

module.exports = { getSettings, setSettings, listInstances, getInstance, createInstance, updateInstance, deleteInstance, instanceDir, readJson, writeJson };
