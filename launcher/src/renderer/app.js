'use strict';
/* Nexus launcher renderer. Talks to the main process only through window.nexus (preload). */
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const api = window.nexus;
const state = { settings: null, instances: [], manifest: null, mode: 'NORMAL', running: false, packFile: null, npFile: null, accounts: { accounts: [], selected: null } };

function el(tag, attrs = {}, ...children) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (k === 'class') e.className = v;
    else if (k.startsWith('on')) e.addEventListener(k.slice(2), v);
    else if (v !== false && v != null) e.setAttribute(k, v === true ? '' : v);
  }
  for (const c of children.flat()) if (c != null) e.append(c instanceof Node ? c : document.createTextNode(String(c)));
  return e;
}

let toastTimer;
function toast(msg, error = false) {
  const t = $('#toast');
  t.textContent = msg; t.className = `toast${error ? ' error' : ''}`; t.hidden = false;
  clearTimeout(toastTimer); toastTimer = setTimeout(() => (t.hidden = true), 4500);
}
async function call(ch, ...args) {
  try { return await api.invoke(ch, ...args); } catch (e) { toast(e.message, true); throw e; }
}
const fmtMb = (mb) => (mb >= 1024 ? `${(mb / 1024).toFixed(mb % 1024 ? 1 : 0)} GB` : `${mb} MB`);
const ago = (t) => { if (!t) return 'never'; const s = (Date.now() - t) / 1000; if (s < 3600) return `${Math.max(1, Math.round(s / 60))} min ago`; if (s < 86400) return `${Math.round(s / 3600)} h ago`; return `${Math.round(s / 86400)} d ago`; };

// ---------------- navigation ----------------
function go(page) {
  $$('#nav button').forEach((b) => b.classList.toggle('active', b.dataset.page === page));
  $$('.page').forEach((p) => p.classList.toggle('active', p.id === `page-${page}`));
  ({ home: renderHome, play: renderPlay, versions: renderVersions, modpacks: renderModpacks, mods: renderMods, settings: renderSettings, account: renderAccounts })[page]?.();
}
$$('#nav button').forEach((b) => b.addEventListener('click', () => go(b.dataset.page)));
$$('[data-goto]').forEach((b) => b.addEventListener('click', () => go(b.dataset.goto)));

// ---------------- edition ----------------
function setMode(mode, save = true) {
  state.mode = mode;
  document.body.className = `mode-${mode}`;
  $('#editionPill').textContent = `${mode} EDITION`;
  $$('.tile').forEach((t) => t.classList.toggle('selected', t.dataset.mode === mode));
  if (save) call('settings:set', { lastMode: mode });
}
$$('.tile').forEach((t) => t.addEventListener('click', () => setMode(t.dataset.mode)));

// ---------------- data ----------------
async function refreshInstances() { state.instances = await call('instances:list'); }
function fillInstanceSelect(sel, preferred) {
  sel.innerHTML = '';
  if (!state.instances.length) sel.append(el('option', { value: '' }, 'No instances. Create one on Versions'));
  for (const i of state.instances) sel.append(el('option', { value: i.id }, `${i.name}  •  ${i.mcVersion} ${i.loader}`));
  if (preferred && state.instances.some((i) => i.id === preferred)) sel.value = preferred;
}

function instanceItem(i, actions = true) {
  return el('div', { class: 'item' },
    el('div', { class: 'meta' }, el('b', {}, i.name), el('span', {}, `${i.mcVersion} • ${i.loader}${i.loaderVersion ? ' ' + i.loaderVersion : ''}${i.source ? ' • from ' + i.source.type : ''} • played ${ago(i.lastPlayed)}`)),
    i.lastMode ? el('span', { class: `tag ${i.lastMode}` }, i.lastMode) : null,
    actions ? [
      el('button', { class: 'btn small', onclick: () => { $('#playInstance').value = i.id; go('play'); fillInstanceSelect($('#playInstance'), i.id); } }, 'Play'),
      el('button', { class: 'btn small', onclick: () => call('instances:open', i.id) }, 'Folder'),
      el('button', { class: 'btn small danger', onclick: async () => { if (confirm(`Delete instance "${i.name}" and all its files? This cannot be undone.`)) { await call('instances:delete', i.id); await refreshInstances(); renderVersions(); } } }, 'Delete'),
    ] : null);
}

// ---------------- home ----------------
async function renderHome() {
  await refreshInstances();
  const last = state.instances[0];
  $('#homeLast').textContent = last && last.lastPlayed ? `${last.name} (${last.mcVersion}) • ${ago(last.lastPlayed)}` : 'Nothing yet';
  const acc = state.accounts.accounts.find((a) => a.id === state.accounts.selected);
  $('#homeAccount').textContent = acc ? `${acc.name} (${acc.type})` : 'No account. Add one on the Account page';
  const box = $('#homeInstances'); box.innerHTML = '';
  if (!state.instances.length) box.append(el('div', { class: 'muted' }, 'No instances yet. Create one on the Versions page or import a modpack.'));
  state.instances.slice(0, 5).forEach((i) => box.append(instanceItem(i)));
}

// ---------------- play ----------------
async function renderPlay() {
  await refreshInstances();
  fillInstanceSelect($('#playInstance'), state.settings.lastInstance);
  const inst = state.instances.find((i) => i.id === $('#playInstance').value);
  if (inst && inst.defaultMode && !state.running) setMode(inst.defaultMode, false);
  const r = $('#playRam'); r.value = state.settings.memoryMb; $('#playRamLabel').textContent = fmtMb(Number(r.value));
}
$('#playRam').addEventListener('input', (e) => ($('#playRamLabel').textContent = fmtMb(Number(e.target.value))));
$('#playRam').addEventListener('change', async (e) => { state.settings = await call('settings:set', { memoryMb: Number(e.target.value) }); });
$('#playInstance').addEventListener('change', () => call('settings:set', { lastInstance: $('#playInstance').value }).then((s) => (state.settings = s)));

$('#launchBtn').addEventListener('click', async () => {
  const id = $('#playInstance').value;
  if (!id) return toast('Create or import an instance first', true);
  $('#launchBtn').disabled = true; $('#gameLog').textContent = '';
  $('#progressCard').hidden = false;
  try { await call('game:launch', id, state.mode); } catch { $('#launchBtn').disabled = false; $('#progressCard').hidden = true; }
});
$('#killBtn').addEventListener('click', () => call('game:kill'));
$('#crashBtn').addEventListener('click', async () => {
  const id = $('#playInstance').value; if (!id) return;
  const list = await call('instances:crash', id);
  $('#gameLog').textContent = list.length ? list.map((c) => `==== ${c.file} ====\n${c.text}`).join('\n\n') : 'No crash reports for this instance.';
});

api.on('progress', (p) => {
  $('#progressCard').hidden = false;
  $('#progressStage').textContent = p.stage;
  const pct = p.total ? Math.round((p.done / p.total) * 100) : 0;
  $('#progressPct').textContent = p.total > 1 ? `${p.done}/${p.total}` : '';
  $('#progressBar').style.width = `${pct}%`;
});
api.on('game:started', ({ mode }) => {
  state.running = true; $('#killBtn').disabled = false; $('#launchBtn').textContent = 'RUNNING';
  toast(`Minecraft started in ${mode} edition`);
});
let logBuf = '';
api.on('game:log', ({ text }) => {
  logBuf += text;
  if (logBuf.length > 200000) logBuf = logBuf.slice(-150000);
  const pre = $('#gameLog'); const atBottom = pre.scrollTop + pre.clientHeight >= pre.scrollHeight - 30;
  pre.textContent = logBuf; if (atBottom) pre.scrollTop = pre.scrollHeight;
});
api.on('game:exit', ({ code, crashReport }) => {
  state.running = false; $('#killBtn').disabled = true; $('#launchBtn').disabled = false; $('#launchBtn').textContent = 'LAUNCH'; $('#progressCard').hidden = true;
  if (code === 0 || code === null) toast('Game closed');
  else { toast(`Game crashed (exit code ${code}). Crash log shown below.`, true); if (crashReport) $('#gameLog').textContent = crashReport.text; }
});

// ---------------- versions ----------------
async function loadManifest() {
  if (!state.manifest) state.manifest = await call('versions:manifest');
  const sel = $('#newVersion'); const snaps = $('#showSnapshots').checked; const prev = sel.value;
  sel.innerHTML = '';
  for (const v of state.manifest.versions) if (v.type === 'release' || (snaps && v.type === 'snapshot')) sel.append(el('option', { value: v.id }, v.id + (v.id === state.manifest.latest.release ? '  (latest)' : '')));
  sel.value = prev || (state.manifest.versions.some((v) => v.id === '1.21.11') ? '1.21.11' : state.manifest.latest.release);
  updateLoaderVersions();
}
async function updateLoaderVersions() {
  const loader = $('#newLoader').value, game = $('#newVersion').value;
  const sel = $('#newLoaderVersion'); sel.innerHTML = ''; sel.append(el('option', { value: '' }, 'Latest stable'));
  const note = $('#versionNote');
  note.textContent = loader === 'fabric' ? (game === '1.21.11' ? 'Nexus Client is bundled for this version.' : 'Nexus Client is currently built for 1.21.11; other Fabric versions launch without it.') : loader === 'vanilla' ? 'Vanilla launches without Nexus Client.' : 'Nexus Client needs Fabric; this loader launches without it.';
  if (loader === 'vanilla' || loader === 'quilt' || !game) return;
  try {
    const list = await api.invoke('versions:loaders', loader, game);
    if (!list.length) note.textContent = `${loader} has no builds for ${game}.`;
    list.forEach((l) => sel.append(el('option', { value: l.version }, l.version + (l.stable ? '' : ' (beta)'))));
  } catch (e) { note.textContent = e.message; }
}
$('#showSnapshots').addEventListener('change', loadManifest);
$('#newVersion').addEventListener('change', updateLoaderVersions);
$('#newLoader').addEventListener('change', updateLoaderVersions);
$('#createInstance').addEventListener('click', async () => {
  const mcVersion = $('#newVersion').value; const loader = $('#newLoader').value;
  const name = $('#newName').value.trim() || `${loader === 'vanilla' ? 'Vanilla' : loader[0].toUpperCase() + loader.slice(1)} ${mcVersion}`;
  const inst = await call('instances:create', { name, mcVersion, loader, loaderVersion: $('#newLoaderVersion').value || null });
  toast(`Created ${inst.name}`); $('#newName').value = '';
  await refreshInstances(); renderVersions();
});
async function renderVersions() {
  loadManifest().catch(() => {});
  await refreshInstances();
  const box = $('#instanceList'); box.innerHTML = '';
  if (!state.instances.length) box.append(el('div', { class: 'muted' }, 'No instances yet.'));
  state.instances.forEach((i) => box.append(instanceItem(i)));
}

// ---------------- modpacks ----------------
function packSummary(info, target) {
  target.innerHTML = '';
  target.append(el('div', { class: 'item' },
    info.icon ? el('img', { src: info.icon, width: 44, height: 44 }) : null,
    el('div', { class: 'meta' }, el('b', {}, `${info.name || 'Unknown pack'} ${info.version || ''}`), el('span', {}, `${info.format} • Minecraft ${info.mcVersion || '?'} • ${info.loader || '?'} • ${info.files ?? 0} files`), info.description ? el('span', {}, info.description) : null)));
  if (info.problems && info.problems.length) target.append(el('ul', { class: 'problems' }, info.problems.map((p) => el('li', {}, p))));
}
async function choosePack(file) {
  state.packFile = file;
  const info = await call('packs:inspect', file);
  packSummary(info, $('#packInfo'));
  $('#convertPack').disabled = info.format !== 'mrpack';
  if (['mrpack', 'nexuspack', 'dawnpack'].includes(info.format)) {
    $('#packInfo').append(el('div', { class: 'row gap' }, el('input', { id: 'packName', placeholder: 'Instance name (optional)', value: info.name || '' }),
      el('button', { class: 'btn primary', onclick: () => installPack(file) }, 'Install')));
  }
}
async function installPack(file) {
  const name = $('#packName') ? $('#packName').value.trim() : '';
  toast('Installing pack...');
  const r = await call('packs:install', file, name);
  toast(`Installed ${r.instance.name}${r.report && r.report.bad.length ? ` (${r.report.bad.length} files failed verification)` : ''}`);
  await refreshInstances(); state.settings = await call('settings:set', { lastInstance: r.instance.id });
  $('#progressCard').hidden = true;
  renderModpacks();
}
$('#pickPack').addEventListener('click', async () => { const f = await call('packs:pick'); if (f) choosePack(f); });
$('#convertPack').addEventListener('click', async () => { const out = await call('packs:convert', state.packFile); if (out) toast(`Saved ${out}`); });
const drop = $('#packDrop');
drop.addEventListener('dragover', (e) => { e.preventDefault(); drop.classList.add('dragover'); });
drop.addEventListener('dragleave', () => drop.classList.remove('dragover'));
drop.addEventListener('drop', (e) => { e.preventDefault(); drop.classList.remove('dragover'); const f = e.dataTransfer.files[0]; const p = f && api.pathForFile(f); if (p) choosePack(p); });
function resultCard(hit, buttonLabel, onClick) {
  return el('div', { class: 'result' }, el('img', { src: hit.icon_url || '', alt: '' }),
    el('div', { class: 'meta' }, el('b', {}, hit.title), el('p', {}, hit.description), el('div', { class: 'row gap' },
      el('span', { class: 'tag' }, `${Intl.NumberFormat('en', { notation: 'compact' }).format(hit.downloads)} downloads`),
      el('button', { class: 'btn small', onclick: onClick }, buttonLabel))));
}
$('#mpGo').addEventListener('click', async () => {
  const r = await call('mods:search', $('#mpSearch').value, null, null, 'modpack');
  const box = $('#mpResults'); box.innerHTML = '';
  r.hits.forEach((h) => box.append(resultCard(h, 'Open page', () => window.open(`https://modrinth.com/modpack/${h.slug}`))));
});

// ---------------- modpack export ----------------
let exportId = null;
async function renderModpacks() {
  await refreshInstances();
  const box = $('#packList'); box.innerHTML = '';
  if (!state.instances.length) box.append(el('div', { class: 'muted' }, 'No modpacks yet. Import one above or create an instance on the Versions page.'));
  for (const i of state.instances) {
    const from = i.source ? `${i.source.type}${i.source.version ? ' ' + i.source.version : ''}` : 'custom instance';
    box.append(el('div', { class: `item selectable${i.id === exportId ? ' selected' : ''}`, onclick: () => selectForExport(i.id) },
      el('div', { class: 'meta' }, el('b', {}, i.name), el('span', {}, `${i.mcVersion} • ${i.loader} • ${from}`)),
      el('button', { class: 'btn small', onclick: (e) => { e.stopPropagation(); selectForExport(i.id); } }, 'Export')));
  }
  if (exportId && !state.instances.some((i) => i.id === exportId)) closeExport();
}
function selectForExport(id) {
  const i = state.instances.find((x) => x.id === id); if (!i) return;
  exportId = id;
  $('#exportTitle').textContent = `Export "${i.name}"`;
  $('#npId').value = (i.source && i.source.id) || i.id;
  $('#npName').value = i.name;
  $('#npVersion').value = (i.source && i.source.version) || '1.0.0';
  $('#npAuthor').value = i.author || '';
  $('#npDesc').value = i.description || '';
  $('#npMode').value = i.defaultMode || '';
  $('#npResult').innerHTML = '';
  $('#exportPanel').hidden = false;
  renderModpacks();
  $('#exportPanel').scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}
function closeExport() { exportId = null; $('#exportPanel').hidden = true; renderModpacks(); }
$('#exportClose').addEventListener('click', closeExport);
$('#npCreate').addEventListener('click', async () => {
  if (!exportId) return;
  const opts = {
    id: $('#npId').value.trim().toLowerCase() || undefined, name: $('#npName').value.trim() || undefined, version: $('#npVersion').value.trim() || '1.0.0',
    author: $('#npAuthor').value.trim(), description: $('#npDesc').value.trim(), defaultMode: $('#npMode').value || null,
    include: $$('[data-inc]').filter((c) => c.checked).map((c) => c.dataset.inc), pickIcon: $('#npIcon').checked,
  };
  const r = await call('packs:create', exportId, opts);
  if (r) { $('#npResult').innerHTML = ''; $('#npResult').append(el('div', { class: 'item' }, el('div', { class: 'meta' }, el('b', {}, 'Exported'), el('span', {}, `${r.file} • ${r.remote} downloaded, ${r.embedded} embedded`)))); toast('NexusPack exported'); }
});

// ---------------- mods ----------------
async function renderMods() { await refreshInstances(); fillInstanceSelect($('#modInstance'), state.settings.lastInstance); renderInstalledMods(); }
async function renderInstalledMods() {
  const id = $('#modInstance').value; const box = $('#installedMods'); box.innerHTML = '';
  if (!id) return;
  const mods = await call('instances:mods', id);
  if (!mods.length) box.append(el('div', { class: 'muted' }, 'No mods installed. Nexus Client and Fabric API are added automatically at launch.'));
  for (const m of mods) box.append(el('div', { class: 'item' }, el('div', { class: 'meta' }, el('b', {}, m.file.replace(/\.disabled$/, '')), el('span', {}, `${(m.size / 1024).toFixed(0)} KB`)),
    el('span', { class: 'tag' }, m.enabled ? 'enabled' : 'disabled'),
    el('button', { class: 'btn small', onclick: async () => { await call('instances:toggleMod', id, m.file); renderInstalledMods(); } }, m.enabled ? 'Disable' : 'Enable'),
    el('button', { class: 'btn small danger', onclick: async () => { if (confirm(`Remove ${m.file}?`)) { await call('instances:removeMod', id, m.file); renderInstalledMods(); } } }, 'Remove')));
}
$('#modInstance').addEventListener('change', renderInstalledMods);
$('#modGo').addEventListener('click', async () => {
  const inst = state.instances.find((i) => i.id === $('#modInstance').value);
  const type = $('#modType').value;
  const r = await call('mods:search', $('#modSearch').value, inst && inst.mcVersion, inst && inst.loader, type);
  const box = $('#modResults'); box.innerHTML = '';
  if (!r.hits.length) box.append(el('div', { class: 'muted' }, 'No results for this version/loader.'));
  r.hits.forEach((h) => box.append(resultCard(h, 'Install', async () => {
    if (!inst) return toast('Pick an instance', true);
    const f = await call('mods:install', inst.id, h.slug); toast(`Installed ${f}`); renderInstalledMods();
  })));
});
$('#modSearch').addEventListener('keydown', (e) => e.key === 'Enter' && $('#modGo').click());
$('#verifyBtn').addEventListener('click', async () => {
  const id = $('#modInstance').value; if (!id) return;
  const r = await call('instances:verify', id);
  toast(r.checked ? (r.bad.length ? `${r.bad.length} of ${r.checked} pack files changed or missing: ${r.bad.slice(0, 3).join(', ')}` : `All ${r.checked} pack files verified`) : 'This instance has no pack files to verify');
});

// ---------------- settings ----------------
async function renderSettings() {
  const s = state.settings;
  $('#setRam').value = s.memoryMb; $('#setJava').value = s.javaPath; $('#setJvm').value = s.jvmArgs;
  $('#setClose').checked = s.closeOnLaunch; $('#setClient').value = s.msaClientId; $('#setFeed').value = s.updateUrl; $('#setAuto').checked = s.autoUpdate;
  const info = await call('app:info'); $('#dataDir').textContent = info.dataDir;
}
$('#pickJava').addEventListener('click', async () => { const p = await call('dialog:javaPath'); if (p) $('#setJava').value = p; });
$('#saveSettings').addEventListener('click', async () => {
  state.settings = await call('settings:set', { memoryMb: Number($('#setRam').value), javaPath: $('#setJava').value.trim(), jvmArgs: $('#setJvm').value.trim(), closeOnLaunch: $('#setClose').checked, msaClientId: $('#setClient').value.trim(), updateUrl: $('#setFeed').value.trim(), autoUpdate: $('#setAuto').checked });
  toast('Settings saved');
});
$('#openData').addEventListener('click', () => call('app:openDataDir'));
async function checkUpdates(show) {
  try {
    const r = await api.invoke('update:check');
    const text = r.available ? `Update ${r.latest} available` : r.reason || `Up to date (${r.current || ''})`;
    $('#homeUpdate').textContent = text; $('#updateResult').textContent = text; if (show) toast(text);
  } catch (e) { $('#homeUpdate').textContent = `Update check failed: ${e.message}`; if (show) toast(e.message, true); }
}
$('#checkUpdate').addEventListener('click', () => checkUpdates(true));

// ---------------- accounts ----------------
async function renderAccounts() {
  state.accounts = await call('auth:list');
  const box = $('#accountList'); box.innerHTML = '';
  if (!state.accounts.accounts.length) box.append(el('div', { class: 'muted' }, 'No accounts yet.'));
  for (const a of state.accounts.accounts) {
    const sel = a.id === state.accounts.selected;
    box.append(el('div', { class: 'item' }, el('img', { src: `https://mc-heads.net/avatar/${a.type === 'microsoft' ? a.id : 'MHF_Steve'}/36`, width: 36, height: 36, alt: '' }),
      el('div', { class: 'meta' }, el('b', {}, a.name), el('span', {}, a.type === 'microsoft' ? 'Microsoft account' : 'Offline: singleplayer, LAN, offline-mode servers')),
      sel ? el('span', { class: 'tag NEXUS' }, 'ACTIVE') : el('button', { class: 'btn small', onclick: async () => { state.accounts = await call('auth:select', a.id); renderAccounts(); } }, 'Use'),
      el('button', { class: 'btn small danger', onclick: async () => { state.accounts = await call('auth:remove', a.id); renderAccounts(); } }, 'Remove')));
  }
  const acc = state.accounts.accounts.find((a) => a.id === state.accounts.selected);
  $('#navAccountName').textContent = acc ? acc.name : 'Account';
}
$('#addOffline').addEventListener('click', async () => { await call('auth:offline', $('#offlineName').value.trim()); $('#offlineName').value = ''; renderAccounts(); });
$('#msLogin').addEventListener('click', async () => {
  $('#msLogin').disabled = true; $('#msCancel').hidden = false;
  try { const a = await call('auth:microsoft'); toast(`Signed in as ${a.name}`); renderAccounts(); }
  catch { /* toast shown */ } finally { $('#msLogin').disabled = false; $('#msCancel').hidden = true; $('#msCode').hidden = true; }
});
$('#msCancel').addEventListener('click', () => call('auth:cancel'));
api.on('auth:code', ({ code, url }) => {
  const box = $('#msCode'); box.hidden = false; box.innerHTML = '';
  box.append(el('div', {}, 'Go to ', el('b', { class: 'small' }, url), ' (opened in your browser) and enter:'), el('b', {}, code));
});

// ---------------- boot ----------------
(async function boot() {
  state.settings = await call('settings:get');
  setMode(state.settings.lastMode || 'NORMAL', false);
  state.accounts = await call('auth:list');
  await renderAccounts();
  await renderHome();
  if (state.settings.autoUpdate) checkUpdates(false); else $('#homeUpdate').textContent = 'Automatic checks off';
})();

// Winter snowfall (pure CSS animation, 60 flakes; hidden when the OS asks for reduced motion)
(() => {
  const box = document.getElementById('snow');
  if (!box) return;
  for (let i = 0; i < 60; i++) {
    const f = document.createElement('i');
    const size = 2 + Math.random() * 4;
    f.style.left = (Math.random() * 100) + 'vw';
    f.style.width = f.style.height = size + 'px';
    f.style.opacity = (0.35 + Math.random() * 0.55).toFixed(2);
    f.style.animationDuration = (8 + Math.random() * 14) + 's';
    f.style.animationDelay = (-Math.random() * 20) + 's';
    f.style.setProperty('--drift', (Math.random() * 80 - 40) + 'px');
    box.appendChild(f);
  }
})();
