'use strict';
/** System information for the Performance page and safe memory recommendations. */
const os = require('os');
const fs = require('fs');
const { execFile } = require('child_process');

let lastCpu = null;

function cpuSample() {
  const t = os.cpus().reduce((a, c) => {
    const tot = Object.values(c.times).reduce((x, y) => x + y, 0);
    return { idle: a.idle + c.times.idle, total: a.total + tot };
  }, { idle: 0, total: 0 });
  let usage = null;
  if (lastCpu) {
    const dt = t.total - lastCpu.total, di = t.idle - lastCpu.idle;
    usage = dt > 0 ? Math.round(100 * (1 - di / dt)) : null;
  }
  lastCpu = t;
  return usage;
}

let gpuCache = null;
function gpus() {
  if (gpuCache) return Promise.resolve(gpuCache);
  return new Promise((resolve) => {
    if (process.platform !== 'win32') {
      execFile('sh', ['-c', 'lspci 2>/dev/null | grep -Ei "vga|3d" | cut -d: -f3'], { timeout: 5000 }, (e, out) => resolve(gpuCache = (out || '').split('\n').map((s) => s.trim()).filter(Boolean)));
      return;
    }
    execFile('powershell.exe', ['-NoProfile', '-Command', '(Get-CimInstance Win32_VideoController).Name'], { timeout: 8000, windowsHide: true }, (e, out) => {
      resolve(gpuCache = (out || '').split(/\r?\n/).map((s) => s.trim()).filter(Boolean));
    });
  });
}

function disk(dir) {
  try {
    const s = fs.statfsSync(dir);
    return { free: s.bavail * s.bsize, total: s.blocks * s.bsize };
  } catch { return null; }
}

/** Recommends Minecraft memory: half of RAM, between 2 and 8 GB, always leaving 2 GB for Windows. */
function recommendMemoryMb(totalBytes = os.totalmem()) {
  const totalMb = Math.floor(totalBytes / 1048576);
  const rec = Math.min(8192, Math.max(2048, Math.floor(totalMb / 2 / 512) * 512));
  return Math.max(1024, Math.min(rec, totalMb - 2048));
}

function maxSafeMemoryMb(totalBytes = os.totalmem()) {
  return Math.max(1024, Math.floor(totalBytes / 1048576) - 2048);
}

async function snapshot(dataDir, { allocatedMb, javaVersion, running } = {}) {
  const total = os.totalmem(), free = os.freemem();
  const recs = [];
  const rec = recommendMemoryMb(total);
  if (allocatedMb > maxSafeMemoryMb(total)) recs.push(`You allocate ${allocatedMb} MB but only ${Math.floor(total / 1048576)} MB is installed. Lower it to about ${rec} MB.`);
  else if (allocatedMb < 2048) recs.push(`2048 MB or more is recommended (suggested: ${rec} MB).`);
  else if (allocatedMb > 10240) recs.push('More than 10 GB rarely helps and can cause longer GC pauses.');
  const d = disk(dataDir);
  if (d && d.free < 2 * 1024 ** 3) recs.push('Less than 2 GB free on the game drive. Installs and updates may fail.');
  const usage = cpuSample();
  if (usage != null && usage > 85) recs.push('CPU is very busy. Close other programs before playing.');
  recs.push('Enable Dynamic FPS and Entity Culling in the client for steadier frame times.');
  return {
    cpu: { model: (os.cpus()[0] || {}).model || 'Unknown', cores: os.cpus().length, usage },
    gpus: await gpus(),
    memory: { total, free, allocatedMb, recommendedMb: rec, maxSafeMb: maxSafeMemoryMb(total) },
    javaVersion: javaVersion || null,
    disk: d,
    running: Boolean(running),
    recommendations: recs,
  };
}

module.exports = { snapshot, recommendMemoryMb, maxSafeMemoryMb, disk, cpuSample, gpus };
