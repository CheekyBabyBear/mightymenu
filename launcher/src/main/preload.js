'use strict';
const { contextBridge, ipcRenderer, webUtils } = require('electron');

const CHANNELS = ['progress', 'log', 'game:log', 'game:exit', 'game:started', 'auth:code'];

contextBridge.exposeInMainWorld('nexus', {
  pathForFile: (file) => webUtils.getPathForFile(file),
  invoke: async (channel, ...args) => {
    const r = await ipcRenderer.invoke(channel, ...args);
    // Errors cross the context bridge as plain messages, so pack the friendly fields into JSON.
    if (!r.ok) throw new Error(`NXERR:${JSON.stringify({ message: r.error, title: r.title, hint: r.hint })}`);
    return r.data;
  },
  on: (channel, fn) => {
    if (!CHANNELS.includes(channel)) throw new Error(`Unknown channel ${channel}`);
    const h = (_e, data) => fn(data);
    ipcRenderer.on(channel, h);
    return () => ipcRenderer.removeListener(channel, h);
  },
});
