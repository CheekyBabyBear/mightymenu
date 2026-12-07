'use strict';
const { app, BrowserWindow, shell, Menu } = require('electron');
const path = require('path');
const { register } = require('./ipc');

app.setAppUserModelId('dev.nexus.launcher');

function createWindow() {
  const win = new BrowserWindow({
    width: 1180, height: 740, minWidth: 980, minHeight: 620,
    backgroundColor: '#060b14', frame: false, titleBarStyle: 'hidden',
    titleBarOverlay: process.platform === 'win32' ? { color: '#060b14', symbolColor: '#c8c8d8', height: 36 } : undefined,
    show: false,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true, nodeIntegration: false, sandbox: true,
    },
  });
  Menu.setApplicationMenu(null);
  // External links open in the user's browser, never inside the launcher.
  win.webContents.setWindowOpenHandler(({ url }) => { if (/^https:\/\//.test(url)) shell.openExternal(url); return { action: 'deny' }; });
  win.webContents.on('will-navigate', (e) => e.preventDefault());
  register(win);
  win.loadFile(path.join(__dirname, '..', 'renderer', 'index.html'));
  const cfg = require('../core/config').getSettings();
  const hidden = process.argv.includes('--hidden');
  win.once('ready-to-show', () => { if (hidden) return; if (cfg.startMinimized) win.showInactive(), win.minimize(); else win.show(); });
  if (hidden) {
    // Started with Windows: live in the tray until clicked.
    const { Tray, nativeImage } = require('electron');
    const icon = nativeImage.createFromPath(path.join(__dirname, '..', '..', 'resources', 'icon.png'));
    const tray = new Tray(icon.isEmpty() ? nativeImage.createEmpty() : icon.resize({ width: 16, height: 16 }));
    tray.setToolTip('Nexus Client');
    tray.on('click', () => { win.show(); tray.destroy(); });
  }
  if (process.env.NEXUS_CAPTURE_DIR) capturePages(win, process.env.NEXUS_CAPTURE_DIR);
  return win;
}

/** Dev aid: screenshots every page to NEXUS_CAPTURE_DIR, then quits (used for UI checks). */
function capturePages(win, dir) {
  const fs = require('fs');
  fs.mkdirSync(dir, { recursive: true });
  win.webContents.once('did-finish-load', async () => {
    const wait = (ms) => new Promise((r) => setTimeout(r, ms));
    await wait(2500);
    for (const page of ['home', 'accounts', 'versions', 'mods', 'modpacks', 'launch', 'performance', 'news', 'settings']) {
      await win.webContents.executeJavaScript(`document.querySelector('[data-page="${page}"]').click()`);
      await wait(page === 'versions' || page === 'performance' ? 2500 : 900);
      if (page === 'home') {
        fs.writeFileSync(path.join(dir, 'home-normal.png'), (await win.webContents.capturePage()).toPNG());
        await win.webContents.executeJavaScript(`document.querySelector('[data-mode="NEXUS"]').click()`);
        await wait(700);
      }
      fs.writeFileSync(path.join(dir, `${page}.png`), (await win.webContents.capturePage()).toPNG());

    }
    app.quit();
  });
}

// Capture mode runs beside a normal copy of the app: own profile, no single-instance lock.
if (process.env.NEXUS_CAPTURE_DIR) app.setPath('userData', path.join(process.env.NEXUS_CAPTURE_DIR, '.profile'));
const lock = process.env.NEXUS_CAPTURE_DIR ? true : app.requestSingleInstanceLock();
if (!lock) app.quit();
else {
  app.whenReady().then(createWindow);
  app.on('window-all-closed', () => app.quit());
}
