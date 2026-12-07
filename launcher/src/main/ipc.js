'use strict';
/** IPC surface between the renderer and the launcher core. Every handler validates its input. */
const { ipcMain, shell, dialog, safeStorage, app } = require('electron');
const fs = require('fs');
const path = require('path');
const paths = require('../core/paths');
const config = require('../core/config');
const versions = require('../core/versions');
const loaders = require('../core/loaders');
const auth = require('../core/auth');
const launcher = require('../core/launch');
const modrinth = require('../core/modrinth');
const packs = require('../core/packs/detect');
const nexuspack = require('../core/packs/nexuspack');
const mrpack = require('../core/packs/mrpack');
const updater = require('../core/updater');
const { onLog } = require('../core/logger');
const log = require('../core/logger').scoped('ipc');

let running = null;
let signInAbort = null;

function str(v, name, max = 300) {
  if (typeof v !== 'string' || v.length > max) throw new Error(`Invalid ${name}`);
  return v;
}

function register(win) {
  const send = (ch, data) => { if (!win.isDestroyed()) win.webContents.send(ch, data); };
  onLog((e) => send('log', e));

  if (safeStorage.isEncryptionAvailable()) {
    auth.setCipher({ encrypt: (s) => safeStorage.encryptString(s), decrypt: (b) => safeStorage.decryptString(b) });
  } else {
    log.warn('OS encryption unavailable: Microsoft accounts will not be saved between sessions');
    auth.load();
  }

  const handle = (ch, fn) => ipcMain.handle(ch, async (_e, ...args) => {
    try { return { ok: true, data: await fn(...args) }; } catch (err) { log.error(`${ch} failed`, err); return { ok: false, error: err.message }; }
  });

  // ---- app / settings ----
  handle('app:info', () => ({ version: app.getVersion(), dataDir: paths.root(), platform: process.platform, running: Boolean(running) }));
  handle('settings:get', () => config.getSettings());
  handle('settings:set', (patch) => {
    const allowed = ['memoryMb', 'javaPath', 'jvmArgs', 'msaClientId', 'closeOnLaunch', 'lastInstance', 'lastMode', 'autoUpdate', 'updateUrl', 'theme'];
    const clean = Object.fromEntries(Object.entries(patch || {}).filter(([k]) => allowed.includes(k)));
    return config.setSettings(clean);
  });
  handle('app:openDataDir', () => shell.openPath(paths.root()));
  handle('app:openPath', (p) => {
    const full = path.resolve(str(p, 'path', 1000));
    if (!full.startsWith(path.resolve(paths.root()))) throw new Error('Path outside data directory');
    return shell.openPath(full);
  });
  handle('dialog:javaPath', async () => {
    const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: process.platform === 'win32' ? [{ name: 'Java', extensions: ['exe'] }] : [] });
    return r.canceled ? null : r.filePaths[0];
  });

  // ---- versions ----
  handle('versions:manifest', async () => {
    const m = await versions.getManifest();
    return { latest: m.latest, versions: m.versions.map((v) => ({ id: v.id, type: v.type, releaseTime: v.releaseTime })) };
  });
  handle('versions:installed', () => versions.listInstalled());
  handle('versions:loaders', async (loader, game) => {
    str(game, 'game', 40);
    if (loader === 'fabric') return (await loaders.fabricLoaders(game)).slice(0, 30);
    if (loader === 'neoforge') return (await loaders.neoforgeVersions(game)).slice(0, 30).map((v) => ({ version: v, stable: !v.includes('beta') }));
    return [];
  });
  handle('versions:install', async (id) => {
    str(id, 'version', 80);
    return (await versions.install(id, (p) => send('progress', p))).json.id;
  });

  // ---- instances ----
  handle('instances:list', () => config.listInstances());
  handle('instances:create', (o) => config.createInstance({ name: str(o.name, 'name', 60), mcVersion: str(o.mcVersion, 'version', 40), loader: str(o.loader, 'loader', 20), loaderVersion: o.loaderVersion || null }));
  handle('instances:update', (id, patch) => {
    const allowed = ['name', 'memoryMb', 'jvmArgs', 'withNexus', 'loaderVersion'];
    return config.updateInstance(str(id, 'id', 80), Object.fromEntries(Object.entries(patch || {}).filter(([k]) => allowed.includes(k))));
  });
  handle('instances:delete', (id) => config.deleteInstance(str(id, 'id', 80)));
  handle('instances:open', (id) => shell.openPath(config.instanceDir(str(id, 'id', 80))));
  handle('instances:mods', (id) => {
    const dir = path.join(config.instanceDir(str(id, 'id', 80)), 'mods');
    if (!fs.existsSync(dir)) return [];
    return fs.readdirSync(dir).filter((f) => /\.jar(\.disabled)?$/.test(f)).map((f) => ({ file: f, enabled: !f.endsWith('.disabled'), size: fs.statSync(path.join(dir, f)).size }));
  });
  handle('instances:toggleMod', (id, file) => {
    const dir = path.join(config.instanceDir(str(id, 'id', 80)), 'mods');
    const src = paths.safeJoin(dir, str(file, 'file', 200));
    const dest = file.endsWith('.disabled') ? src.slice(0, -'.disabled'.length) : `${src}.disabled`;
    fs.renameSync(src, dest);
    return true;
  });
  handle('instances:removeMod', (id, file) => {
    const dir = path.join(config.instanceDir(str(id, 'id', 80)), 'mods');
    fs.rmSync(paths.safeJoin(dir, str(file, 'file', 200)));
    return true;
  });
  handle('instances:verify', (id) => mrpack.verify(str(id, 'id', 80)));
  handle('instances:crash', (id) => {
    const dir = path.join(config.instanceDir(str(id, 'id', 80)), 'crash-reports');
    if (!fs.existsSync(dir)) return [];
    return fs.readdirSync(dir).sort().reverse().slice(0, 20).map((f) => ({ file: f, text: fs.readFileSync(path.join(dir, f), 'utf8').slice(0, 200000) }));
  });

  // ---- mods (Modrinth) ----
  handle('mods:search', (q, game, loader, type) => modrinth.search(str(q || '', 'query', 100), { gameVersion: game, loader, type: type || 'mod' }));
  handle('mods:install', async (id, slug) => {
    const inst = config.getInstance(str(id, 'id', 80));
    if (!inst) throw new Error('No instance');
    const folder = { mod: 'mods', resourcepack: 'resourcepacks', shader: 'shaderpacks' };
    const project = await require('../core/http').getJson(`${modrinth.API}/project/${encodeURIComponent(str(slug, 'slug', 100))}`);
    const dir = paths.ensureDir(path.join(config.instanceDir(inst.id), folder[project.project_type] || 'mods'));
    const r = await modrinth.installLatest(slug, dir, { gameVersion: inst.mcVersion, loader: project.project_type === 'mod' ? inst.loader : undefined });
    return path.basename(r.dest);
  });

  // ---- packs ----
  handle('packs:pick', async () => {
    const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: [{ name: 'Modpacks', extensions: ['nexuspack', 'mrpack', 'dawnpack', 'zip'] }] });
    return r.canceled ? null : r.filePaths[0];
  });
  handle('packs:inspect', (file) => packs.inspect(str(file, 'file', 1000)));
  handle('packs:install', async (file, name) => {
    const r = await packs.install(str(file, 'file', 1000), { name: name || undefined, progress: (p) => send('progress', p) });
    return { format: r.format, instance: r.instance, report: r.report || null };
  });
  handle('packs:convert', async (file) => {
    const src = str(file, 'file', 1000);
    const r = await dialog.showSaveDialog(win, { defaultPath: path.basename(src).replace(/\.(mrpack|zip|dawnpack)$/i, '') + '.nexuspack', filters: [{ name: 'NexusPack', extensions: ['nexuspack'] }] });
    if (r.canceled) return null;
    return (await nexuspack.fromMrpack(src, r.filePath)).file;
  });
  handle('packs:create', async (id, opts) => {
    const inst = config.getInstance(str(id, 'id', 80));
    const r = await dialog.showSaveDialog(win, { defaultPath: `${(opts && opts.id) || inst.id}-${(opts && opts.version) || '1.0.0'}.nexuspack`, filters: [{ name: 'NexusPack', extensions: ['nexuspack'] }] });
    if (r.canceled) return null;
    let icon = null;
    if (opts && opts.pickIcon) {
      const ir = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: [{ name: 'PNG', extensions: ['png'] }] });
      if (!ir.canceled) icon = ir.filePaths[0];
    }
    const res = await nexuspack.create(inst.id, { ...opts, icon, out: r.filePath });
    return { file: res.file, embedded: res.embedded, remote: res.remote };
  });

  // ---- accounts ----
  handle('auth:list', () => auth.list());
  handle('auth:offline', (name) => auth.addOffline(str(name, 'name', 16)));
  handle('auth:select', (id) => auth.select(str(id, 'id', 64)));
  handle('auth:remove', (id) => auth.remove(str(id, 'id', 64)));
  handle('auth:microsoft', async () => {
    const clientId = config.getSettings().msaClientId;
    const dc = await auth.startDeviceCode(clientId);
    send('auth:code', { code: dc.user_code, url: dc.verification_uri, message: dc.message });
    shell.openExternal(dc.verification_uri);
    signInAbort = new AbortController();
    try { return await auth.pollDeviceCode(clientId, dc, { signal: signInAbort.signal }); } finally { signInAbort = null; }
  });
  handle('auth:cancel', () => { if (signInAbort) signInAbort.abort(); return true; });

  // ---- launch ----
  handle('game:launch', async (instanceId, mode) => {
    if (running) throw new Error('The game is already running');
    if (!launcher.MODES.includes(mode)) throw new Error('Pick NORMAL or NEXUS first');
    let account = auth.selectedFull();
    if (!account) throw new Error('Add an account on the Account page first');
    account = await auth.ensureFresh(account);
    running = await launcher.launch({
      instanceId: str(instanceId, 'instance', 80), mode, account,
      hooks: {
        progress: (p) => send('progress', p),
        line: (text, stream) => send('game:log', { text, stream }),
        exit: (r) => { running = null; send('game:exit', r); if (config.getSettings().closeOnLaunch) win.show(); },
      },
    });
    send('game:started', { pid: running.pid, mode });
    if (config.getSettings().closeOnLaunch) win.hide();
    return { pid: running.pid };
  });
  handle('game:kill', () => { if (running) running.kill(); return true; });

  // ---- updates ----
  handle('update:check', () => updater.check(config.getSettings().updateUrl, app.getVersion()));
}

module.exports = { register };
