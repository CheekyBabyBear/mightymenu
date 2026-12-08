"use strict";
/* Nexus launcher renderer. Talks to the main process only through window.nexus (preload). */
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const api = window.nexus;
const state = { settings: null, instances: [], manifest: null, mode: 'NORMAL', running: false, packFile: null, accounts: { accounts: [], selected: null }, news: null, skinBack: false, perfTimer: null, cpuHist: [] };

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

// ---------------- errors, toasts, modal ----------------
function parseErr(e) {
  const m = String((e && e.message) || e);
  const i = m.indexOf('NXERR:');
  if (i >= 0) { try { return JSON.parse(m.slice(i + 6)); } catch { /* fall through */ } }
  return { message: m.replace(/^Error invoking remote method '[^']+': (Error: )?/, ''), title: 'Something went wrong', hint: null };
}
let toastTimer;
function toast(msg, error = false) {
  const tEl = $('#toast');
  tEl.textContent = msg; tEl.className = `toast${error ? ' error' : ''}`; tEl.hidden = false;
  clearTimeout(toastTimer); toastTimer = setTimeout(() => (tEl.hidden = true), 4500);
}
function modal(title, body, actions = [{ label: 'OK' }]) {
  return new Promise((resolve) => {
    $('#modalTitle').textContent = title;
    const b = $('#modalBody'); b.innerHTML = '';
    if (body instanceof Node) b.append(body); else b.textContent = body;
    const a = $('#modalActions'); a.innerHTML = '';
    for (const act of actions) a.append(el('button', { class: `btn${act.primary ? ' primary' : ''}${act.danger ? ' danger' : ''}`, onclick: () => { $('#modal').hidden = true; resolve(act.value !== undefined ? act.value : act.label); } }, act.label));
    $('#modal').hidden = false;
  });
}
function showError(e) {
  const f = parseErr(e);
  if (/cancelled/i.test(f.message)) { toast('Cancelled'); return; }
  modal(f.title || 'Error', el('div', {}, el('p', {}, f.message), f.hint ? el('p', { class: 'small' }, f.hint) : null),
    [{ label: 'Open logs', value: 'logs' }, { label: 'OK', primary: true }]).then((v) => { if (v === 'logs') api.invoke('app:openLogs'); });
}
async function call(ch, ...args) {
  try { return await api.invoke(ch, ...args); } catch (e) { showError(e); throw e; }
}
async function quiet(ch, ...args) { try { return await api.invoke(ch, ...args); } catch { return null; } }
const fmtMb = (mb) => (mb >= 1024 ? `${(mb / 1024).toFixed(mb % 1024 ? 1 : 0)} GB` : `${mb} MB`);
const fmtBytes = (b) => (b == null ? '-' : b >= 1024 ** 3 ? `${(b / 1024 ** 3).toFixed(1)} GB` : `${Math.round(b / 1048576)} MB`);
const ago = (tm) => { if (!tm) return 'never'; const s = (Date.now() - tm) / 1000; if (s < 3600) return `${Math.max(1, Math.round(s / 60))} min ago`; if (s < 86400) return `${Math.round(s / 3600)} h ago`; return `${Math.round(s / 86400)} d ago`; };
function notify(title, body) { try { new Notification(title, { body }); } catch { /* notifications unavailable */ } }

// ---------------- navigation ----------------
const renderers = {};
function go(page) {
  $$('#nav button').forEach((b) => b.classList.toggle('active', b.dataset.page === page));
  $$('.page').forEach((p) => p.classList.toggle('active', p.id === `page-${page}`));
  if (page !== 'performance' && state.perfTimer) { clearInterval(state.perfTimer); state.perfTimer = null; }
  renderers[page]?.();
}
$$('#nav button').forEach((b) => b.addEventListener('click', () => go(b.dataset.page)));
$$('[data-goto]').forEach((b) => b.addEventListener('click', () => go(b.dataset.goto)));
$('#navAccount').addEventListener('click', () => go('accounts'));

// ---------------- appearance ----------------
function applyAppearance() {
  const s = state.settings;
  document.body.className = `mode-${state.mode} theme-${s.theme} bg-${s.background} anim-${s.animations}${s.christmasEffects ? ' xmas' : ''}`;
  document.body.style.setProperty('--accent-custom', s.accentColor || '');
  if (s.accentColor) { document.body.style.setProperty('--accent', s.accentColor); document.body.style.setProperty('--accent2', s.accentColor); }
  else { document.body.style.removeProperty('--accent'); document.body.style.removeProperty('--accent2'); }
  buildSnow(s.christmasEffects && s.animations !== 'off' ? s.snowIntensity : 0);
  window.applyI18n(s.language || 'en');
}
function buildSnow(n) {
  const box = $('#snow'); box.innerHTML = '';
  for (let i = 0; i < n; i++) {
    const f = document.createElement('i');
    const size = 2 + Math.random() * 4;
    f.style.left = `${Math.random() * 100}vw`;
    f.style.width = f.style.height = `${size}px`;
    f.style.opacity = (0.35 + Math.random() * 0.55).toFixed(2);
    f.style.animationDuration = `${8 + Math.random() * 14}s`;
    f.style.animationDelay = `${-Math.random() * 20}s`;
    f.style.setProperty('--drift', `${Math.random() * 80 - 40}px`);
    box.appendChild(f);
  }
}

// ---------------- mode ----------------
async function setMode(mode, save = true) {
  state.mode = mode;
  applyAppearance();
  $('#editionPill').textContent = `${mode} MODE`;
  $('#launchSub').textContent = `${mode} MODE`;
  $$('.mode-card').forEach((tl) => tl.classList.toggle('selected', tl.dataset.mode === mode));
  $$('.modeName').forEach((x) => (x.textContent = mode));
  if (save) state.settings = await call('settings:set', { lastMode: mode });
  const ms = await quiet('settings:modeGet', mode);
  if (ms) {
    if (ms.instance && state.instances.some((i) => i.id === ms.instance)) $('#playInstance').value = ms.instance;
    $('#playRam').value = ms.memoryMb; $('#playRamLabel').textContent = fmtMb(ms.memoryMb);
  }
  renderDashChips();
}
$$('.mode-card').forEach((tl) => tl.addEventListener('click', () => setMode(tl.dataset.mode)));

// ---------------- data ----------------
async function refreshInstances() { state.instances = await call('instances:list'); }
function fillInstanceSelect(sel, preferred) {
  const prev = sel.value;
  sel.innerHTML = '';
  if (!state.instances.length) sel.append(el('option', { value: '' }, 'No installations. Create one on Versions'));
  for (const i of state.instances) sel.append(el('option', { value: i.id }, `${i.name}  •  ${i.mcVersion} ${i.loader}`));
  const want = preferred || prev;
  if (want && state.instances.some((i) => i.id === want)) sel.value = want;
}
const selectedAccount = () => state.accounts.accounts.find((a) => a.id === state.accounts.selected) || null;

async function skinFor(acc) {
  if (!acc || acc.type !== 'microsoft') return null;
  return quiet('skins:cached', acc.id);
}

// ---------------- home ----------------
function greeting() {
  const d = new Date(), h = d.getHours();
  if (d.getMonth() === 11 && d.getDate() >= 20 && d.getDate() <= 26) return t('welcome.xmas');
  return t(h < 12 ? 'welcome.morning' : h < 18 ? 'welcome.afternoon' : 'welcome.evening');
}
async function renderDashChips() {
  const acc = selectedAccount();
  $('#welcome').textContent = `${greeting()}${acc ? `, ${acc.name}` : ''}`;
  $('#dashUser').textContent = acc ? `${acc.name} · ${acc.type === 'microsoft' ? 'Microsoft' : 'Offline'}` : 'No account';
  const inst = state.instances.find((i) => i.id === $('#playInstance').value);
  $('#dashVersion').textContent = inst ? `Minecraft ${inst.mcVersion} · ${inst.loader}` : 'No installation';
  $('#dashJava').textContent = state.settings.javaPath ? 'Java: custom' : 'Java: managed (auto)';
  if (inst) {
    const cv = await quiet('client:versions', inst.mcVersion);
    $('#dashClient').textContent = cv && cv.active ? `Nexus Client ${cv.active}` : 'Nexus Client: not available for this version';
  } else $('#dashClient').textContent = 'Nexus Client: -';
  const src = await skinFor(acc);
  window.SkinView.body($('#dashSkin'), src, { name: acc && acc.name });
  window.SkinView.head($('#navHead'), src, acc && acc.name);
  $('#navAccountName').textContent = acc ? acc.name : 'No account';
  $('#navAccountType').textContent = acc ? (acc.type === 'microsoft' ? (acc.status === 'expired' ? 'Sign-in expired' : 'Microsoft') : 'Offline') : 'Add one';
}
function newsItem(n, big = false) {
  return el('div', { class: `news-item ${n.type}` }, el('div', { class: 'row between' }, el('b', {}, n.title), el('span', { class: `tag type-${n.type}` }, n.type)),
    el('div', { class: 'small muted' }, n.date), big || n.body.length < 140 ? el('p', {}, n.body) : el('p', {}, `${n.body.slice(0, 140)}...`));
}
async function loadNews() { state.news = await quiet('news:get') || { items: [] }; return state.news; }
renderers.home = async function renderHome() {
  await refreshInstances();
  fillInstanceSelect($('#playInstance'), (await quiet('settings:modeGet', state.mode) || {}).instance || state.settings.lastInstance);
  const last = state.instances.filter((i) => i.lastPlayed).sort((a, b) => b.lastPlayed - a.lastPlayed)[0];
  $('#homeLast').textContent = last ? `${last.name} · ${ago(last.lastPlayed)}` : 'Nothing yet';
  $('#homeGame').textContent = state.running ? 'Running' : 'Not running';
  renderDashChips();
  const n = state.news || await loadNews();
  const box = $('#homeNews'); box.innerHTML = '';
  n.items.slice(0, 3).forEach((x) => box.append(newsItem(x)));
  if (!n.items.length) box.append(el('div', { class: 'muted' }, 'No news yet.'));
  const ch = n.items.find((x) => x.type === 'update') || n.items[0];
  $('#homeChangelog').textContent = ch ? `${ch.title}: ${ch.body}` : '';
  const inst = state.instances.find((i) => i.id === $('#playInstance').value);
  if (inst && state.settings.clientFeedUrl) {
    const c = await quiet('client:check', inst.mcVersion);
    $('#homeClientUpdate').textContent = c ? (c.available ? `Update ${c.latest} available (Versions page)` : `Up to date (${c.current || '-'})`) : 'Check failed';
  } else $('#homeClientUpdate').textContent = inst ? 'No update feed set' : '-';
};
$('#playRam').addEventListener('input', (e) => ($('#playRamLabel').textContent = fmtMb(Number(e.target.value))));
$('#playRam').addEventListener('change', async (e) => { await call('settings:mode', state.mode, { memoryMb: Number(e.target.value) }); });
$('#playInstance').addEventListener('change', async () => { await call('settings:mode', state.mode, { instance: $('#playInstance').value }); renderDashChips(); });

/** With an offline name, offer In-Game Account Switcher so the player can sign in to Microsoft in game. */
async function maybeAccountSwitcher(inst) {
  const acc = selectedAccount();
  if (!acc || acc.type !== 'offline' || state.settings.accountSwitcherPrompt === 'never') return true;
  const st = await quiet('ias:status', inst.id);
  if (!st || !st.supported || st.installed) return true;
  const never = el('input', { type: 'checkbox', id: 'iasNever' });
  const body = el('div', {}, el('p', {}, `You're launching with the offline name ${acc.name}. Install In-Game Account Switcher so you can sign in to your Microsoft account inside Minecraft?`),
    el('p', { class: 'small' }, 'It comes from Modrinth for this exact Minecraft version and is checked against the published SHA-512. In game, open Accounts on the Nexus main menu. Without it, online-mode servers will not let you join.'),
    el('label', { class: 'check' }, never, " Don't ask again"));
  const choice = await modal('Sign in to Microsoft in game?', body, [{ label: 'Not now', value: 'no' }, { label: 'Cancel launch', value: 'cancel' }, { label: 'Yes, install', value: 'yes', primary: true }]);
  if ($('#iasNever') && $('#iasNever').checked) state.settings = await call('settings:set', { accountSwitcherPrompt: 'never' });
  if (choice === 'cancel') return false;
  if (choice === 'yes') {
    try { await installIas(inst.id); }
    catch (e) { const f = parseErr(e); return modal('Account switcher not installed', f.message, [{ label: 'Cancel launch', value: false }, { label: 'Launch without it', value: true, primary: true }]); }
  }
  return true;
}
async function maybeBaritone(inst) {
  if (state.mode !== 'NEXUS' || inst.loader !== 'fabric' || state.settings.baritonePrompt === 'never') return true;
  const st = await quiet('baritone:status', inst.id);
  if (!st || st.installed) return true;
  const never = el('input', { type: 'checkbox', id: 'barNever' });
  const body = el('div', {}, el('p', {}, 'NEXUS mode can use Baritone for pathing, mining and building. Install it into this installation?'),
    el('p', { class: 'small' }, 'Only an official Baritone release for this Minecraft version is installed, and only after its checksum is verified. Baritone stays off in NORMAL mode.'),
    el('label', { class: 'check' }, never, ' Don\'t ask again'));
  const choice = await modal('Install Baritone?', body, [{ label: 'Not now', value: 'no' }, { label: 'Cancel launch', value: 'cancel' }, { label: 'Yes, install', value: 'yes', primary: true }]);
  if ($('#barNever') && $('#barNever').checked) state.settings = await call('settings:set', { baritonePrompt: 'never' });
  if (choice === 'cancel') return false;
  if (choice === 'yes') {
    try { const r = await api.invoke('baritone:install', inst.id); toast(r.installed ? `Installed ${r.file}` : r.message); }
    catch (e) { const f = parseErr(e); const go2 = await modal('Baritone not installed', f.message, [{ label: 'Cancel launch', value: false }, { label: 'Launch without it', value: true, primary: true }]); return go2; }
  }
  return true;
}
$('#launchBtn').addEventListener('click', async () => {
  const id = $('#playInstance').value;
  if (!id) return showError(new Error('Choose an instance first'));
  if (!selectedAccount()) return showError(new Error('Add an account first'));
  const inst = state.instances.find((i) => i.id === id);
  if (!(await maybeAccountSwitcher(inst))) return;
  if (!(await maybeBaritone(inst))) return;
  $('#launchBtn').disabled = true; $('#gameLog').textContent = ''; logBuf = '';
  $('#progressCard').hidden = false;
  try { await call('game:launch', id, state.mode); } catch { $('#launchBtn').disabled = false; $('#progressCard').hidden = true; }
});
$('#cancelBtn').addEventListener('click', () => call('download:cancel'));
$('#killBtn').addEventListener('click', () => call('game:kill'));
$('#logsBtn').addEventListener('click', () => call('app:openLogs'));
$('#crashBtn').addEventListener('click', async () => {
  const id = $('#playInstance').value; if (!id) return;
  const list = await call('instances:crash', id);
  $('#gameLog').textContent = list.length ? list.map((c) => `==== ${c.file} ====\n${c.text}`).join('\n\n') : 'No crash reports for this installation.';
});
api.on('progress', (p) => {
  $('#progressCard').hidden = false;
  $('#progressStage').textContent = p.stage;
  const pct = p.total ? Math.round((p.done / p.total) * 100) : 0;
  $('#progressPct').textContent = p.total > 1 ? `${p.done}/${p.total}` : '';
  $('#progressBar').style.width = `${pct}%`;
  $('#cancelBtn').hidden = p.stage === 'Running';
});
api.on('game:started', ({ mode }) => {
  state.running = true; $('#killBtn').disabled = false; $('#launchBtn').querySelector('span').textContent = 'RUNNING';
  $('#homeGame').textContent = 'Running'; $('#progressCard').hidden = true;
  toast(`Minecraft started in ${mode} mode`);
});
let logBuf = '';
api.on('game:log', ({ text }) => {
  logBuf += text;
  if (logBuf.length > 200000) logBuf = logBuf.slice(-150000);
  const pre = $('#gameLog'); const atBottom = pre.scrollTop + pre.clientHeight >= pre.scrollHeight - 30;
  pre.textContent = logBuf; if (atBottom) pre.scrollTop = pre.scrollHeight;
});
api.on('game:exit', ({ code, crashReport }) => {
  state.running = false; $('#killBtn').disabled = true; $('#launchBtn').disabled = false; $('#launchBtn').querySelector('span').textContent = t('home.launch'); $('#progressCard').hidden = true;
  $('#homeGame').textContent = 'Not running';
  if (code === 0 || code === null) { toast('Game closed'); if (state.settings.notifyGameExit) notify('Nexus Client', 'Minecraft closed'); }
  else {
    if (state.settings.notifyGameExit) notify('Nexus Client', `Minecraft crashed (exit code ${code})`);
    if (crashReport) $('#gameLog').textContent = crashReport.text;
    modal('Minecraft crashed', `The game exited with code ${code}. The crash report is shown in the game log on Home.`, [{ label: 'Open logs', value: 'logs' }, { label: 'OK', primary: true }]).then((v) => { if (v === 'logs') api.invoke('app:openLogs'); });
  }
});

// ---------------- accounts + skins ----------------
renderers.accounts = async function renderAccounts() {
  renderIas().catch(() => {});
  $('#msLauncherBox').open = !!(state.settings && state.settings.msaClientId);
  state.accounts = await call('auth:list');
  const box = $('#accountList'); box.innerHTML = '';
  if (!state.accounts.accounts.length) box.append(el('div', { class: 'muted' }, 'No accounts yet.'));
  for (const a of state.accounts.accounts) {
    const sel = a.id === state.accounts.selected;
    const head = el('canvas', { width: 36, height: 36, class: 'head' });
    skinFor(a).then((src) => window.SkinView.head(head, src, a.name));
    const statusText = a.type === 'offline' ? 'Offline: singleplayer, LAN, offline-mode servers' : a.status === 'expired' ? 'Microsoft · sign-in expired' : 'Microsoft · signed in';
    box.append(el('div', { class: `item${sel ? ' selected' : ''}` }, head,
      el('div', { class: 'meta' }, el('b', {}, a.name), el('span', {}, statusText)),
      sel ? el('span', { class: 'tag active' }, 'ACTIVE') : el('button', { class: 'btn small', onclick: async () => { state.accounts = await call('auth:select', a.id); renderers.accounts(); renderDashChips(); } }, 'Use'),
      a.type === 'microsoft' ? el('button', { class: 'btn small', onclick: async () => { try { await api.invoke('auth:verify', a.id); toast(`${a.name} is signed in`); } catch (e) { showError(e); } renderers.accounts(); } }, 'Check') : null,
      el('button', { class: 'btn small danger', onclick: async () => { if ((await modal('Remove account', `Remove ${a.name} from this launcher?`, [{ label: 'Cancel', value: false }, { label: 'Remove', value: true, danger: true }]))) { state.accounts = await call('auth:remove', a.id); renderers.accounts(); renderDashChips(); } } }, 'Remove')));
  }
  renderDashChips();
  renderSkins();
};
async function renderIas() {
  await refreshInstances();
  fillInstanceSelect($('#iasInstance'), $('#playInstance').value);
  const id = $('#iasInstance').value; const note = $('#iasNote'); const btn = $('#iasInstall');
  if (!id) { note.textContent = 'Create an installation on the Versions page first.'; btn.disabled = true; return; }
  const st = await quiet('ias:status', id);
  if (!st) { note.textContent = ''; btn.disabled = false; return; }
  btn.disabled = !st.supported || !!st.installed;
  note.className = `small ${st.installed ? 'ok' : st.supported ? 'muted' : 'warn'}`;
  note.textContent = st.installed ? `Installed (${st.installed}). Open Accounts on the Nexus main menu in game to sign in.` : st.supported ? 'Not installed. It comes from Modrinth and is checked against the published SHA-512 before it is saved.' : 'In-Game Account Switcher needs a Fabric or Quilt installation.';
}
async function installIas(id) {
  const r = await api.invoke('ias:install', id);
  toast(r.installed ? `Installed ${r.file}${r.fabricApi ? ` and ${r.fabricApi}` : ''}` : r.message);
  return r;
}
$('#iasInstance').addEventListener('change', async () => { const st = await quiet('ias:status', $('#iasInstance').value); if (st) { $('#iasInstall').disabled = !st.supported || !!st.installed; } renderIas(); });
$('#iasInstall').addEventListener('click', async () => {
  const id = $('#iasInstance').value; if (!id) return;
  $('#iasInstall').disabled = true;
  try { await installIas(id); } catch (e) { showError(e); }
  renderIas();
});
$('#addOffline').addEventListener('click', async () => { await call('auth:offline', $('#offlineName').value.trim()); $('#offlineName').value = ''; renderers.accounts(); });
$('#msLogin').addEventListener('click', async () => {
  $('#msLogin').disabled = true; $('#msCancel').hidden = false;
  try { const a = await call('auth:microsoft'); toast(`Signed in as ${a.name}`); await quiet('skins:current', a.id); renderers.accounts(); }
  catch { /* shown */ } finally { $('#msLogin').disabled = false; $('#msCancel').hidden = true; $('#msCode').hidden = true; }
});
$('#msCancel').addEventListener('click', () => call('auth:cancel'));
api.on('auth:code', ({ code, url }) => {
  const box = $('#msCode'); box.hidden = false; box.innerHTML = '';
  box.append(el('div', {}, 'Go to ', el('b', { class: 'small' }, url), ' (opened in your browser) and enter:'), el('b', {}, code));
});

let previewSkin = null;
async function renderSkins() {
  const acc = selectedAccount();
  const isMs = acc && acc.type === 'microsoft';
  $('#skinReset').disabled = !isMs;
  $('#skinNote').textContent = isMs ? 'Skins are 64x64 PNG files. "Apply" uploads the skin to your Microsoft account through the official Minecraft API.' : 'Offline names have no Mojang profile, so skins can only be previewed here. Sign in with Microsoft to apply them.';
  let current = null;
  if (isMs) { const c = await quiet('skins:current', acc.id); current = c && c.data; }
  if (!previewSkin) drawPreview(current, 'Current skin');
  const lib = await call('skins:list');
  const box = $('#skinLib'); box.innerHTML = '';
  if (!lib.length) box.append(el('div', { class: 'muted small' }, 'Your skin library is empty. Add a skin PNG to get started.'));
  for (const s of lib) {
    const cv = el('canvas', { width: 64, height: 128 });
    window.SkinView.body(cv, s.data, { slim: s.variant === 'slim' });
    const name = el('input', { value: s.name, class: 'skin-name', onchange: (e) => call('skins:update', s.id, { name: e.target.value }) });
    const variant = el('select', { onchange: (e) => { call('skins:update', s.id, { variant: e.target.value }); s.variant = e.target.value; window.SkinView.body(cv, s.data, { slim: s.variant === 'slim' }); } },
      el('option', { value: 'classic' }, 'Classic arms'), el('option', { value: 'slim' }, 'Slim arms'));
    variant.value = s.variant;
    box.append(el('div', { class: 'skin-card' }, el('div', { class: 'skin-thumb', onclick: () => { previewSkin = s; drawPreview(s.data, s.name, s.variant === 'slim'); } }, cv), name, variant,
      el('div', { class: 'row gap' },
        el('button', { class: 'btn small primary', disabled: !isMs, onclick: async () => { await call('skins:apply', acc.id, s.id); toast(`Applied ${s.name}`); previewSkin = null; renderSkins(); renderDashChips(); } }, 'Apply'),
        el('button', { class: 'btn small danger', onclick: async () => { await call('skins:remove', s.id); renderSkins(); } }, 'Delete'))));
  }
}
function drawPreview(src, label, slim = false) {
  previewSkin = previewSkin || null;
  $('#skinPreviewLabel').textContent = label;
  window.SkinView.body($('#skinBig'), src, { slim, back: state.skinBack, name: (selectedAccount() || {}).name });
  $('#skinBig').dataset.src = src || ''; $('#skinBig').dataset.slim = slim ? '1' : '';
}
$('#skinFlip').addEventListener('click', () => { state.skinBack = !state.skinBack; const c = $('#skinBig'); window.SkinView.body(c, c.dataset.src || null, { slim: Boolean(c.dataset.slim), back: state.skinBack }); });
$('#skinAdd').addEventListener('click', async () => {
  const f = await call('dialog:file', 'png'); if (!f) return;
  const s = await call('skins:add', f, null, 'classic'); toast(`Added ${s.name}`); renderSkins();
});
$('#skinReset').addEventListener('click', async () => { const acc = selectedAccount(); if (!acc) return; await call('skins:reset', acc.id); toast('Skin reset to default'); previewSkin = null; renderSkins(); renderDashChips(); });

// ---------------- versions ----------------
async function loadManifest() {
  if (!state.manifest) {
    try { state.manifest = await api.invoke('versions:manifest'); }
    catch (e) { $('#versionNote').className = 'small warn'; $('#versionNote').textContent = `Could not load the Minecraft version list: ${parseErr(e).message}`; return; }
  }
  const sel = $('#newVersion'); const snaps = $('#showSnapshots').checked; const prev = sel.value;
  sel.innerHTML = '';
  for (const v of state.manifest.versions) if (v.type === 'release' || (snaps && v.type === 'snapshot')) sel.append(el('option', { value: v.id }, v.id + (v.id === state.manifest.latest.release ? '  (latest release)' : v.id === state.manifest.latest.snapshot ? '  (latest snapshot)' : '')));
  sel.value = prev || (state.manifest.versions.some((v) => v.id === '1.21.11') ? '1.21.11' : state.manifest.latest.release);
  updateLoaderVersions();
}
const SUPPORTED = () => (state.news && state.news.supported && state.news.supported.length ? state.news.supported : ['26.3', '26.2', '26.1.2', '26.1.1', '26.1', '1.21.11', '1.21.10', '1.21.9', '1.21.8', '1.21.7', '1.21.6', '1.21.5', '1.21.4', '1.21.1', '1.21', '1.20.6', '1.20.5', '1.20.4', '1.20.3', '1.20.1', '1.20']);
async function updateLoaderVersions() {
  const loader = $('#newLoader').value, game = $('#newVersion').value;
  const sel = $('#newLoaderVersion'); sel.innerHTML = ''; sel.append(el('option', { value: '' }, 'Latest stable'));
  const note = $('#versionNote');
  const ok = loader === 'fabric' && SUPPORTED().includes(game);
  note.className = `small ${ok ? 'ok' : 'warn'}`;
  note.textContent = ok ? 'Nexus Client supports this version.' : loader === 'fabric' ? `Warning: Nexus Client is built for ${SUPPORTED().join(', ')}. This installation will launch without it.` : loader === 'vanilla' ? 'Warning: vanilla launches without Nexus Client.' : 'Warning: Nexus Client needs Fabric; this loader launches without it.';
  if (loader === 'vanilla' || loader === 'quilt' || !game) return;
  try {
    const list = await api.invoke('versions:loaders', loader, game);
    if (!list.length) note.textContent = `${loader} has no builds for ${game}.`;
    list.forEach((l) => sel.append(el('option', { value: l.version }, l.version + (l.stable ? '' : ' (beta)'))));
  } catch (e) { note.textContent = parseErr(e).message; }
}
$('#showSnapshots').addEventListener('change', loadManifest);
$('#newVersion').addEventListener('change', updateLoaderVersions);
$('#newLoader').addEventListener('change', updateLoaderVersions);
$('#createInstance').addEventListener('click', async () => {
  const mcVersion = $('#newVersion').value; const loader = $('#newLoader').value;
  const name = $('#newName').value.trim() || `${loader === 'vanilla' ? 'Vanilla' : loader[0].toUpperCase() + loader.slice(1)} ${mcVersion}`;
  const inst = await call('instances:create', { name, mcVersion, loader, loaderVersion: $('#newLoaderVersion').value || null });
  toast(`Created ${inst.name}`); $('#newName').value = '';
  await refreshInstances(); renderers.versions();
});
function instanceItem(i) {
  const warn = i.loader === 'fabric' && !SUPPORTED().includes(i.mcVersion) ? el('span', { class: 'tag warn' }, 'No Nexus Client') : null;
  return el('div', { class: 'item' },
    el('div', { class: 'meta' }, el('b', {}, i.name), el('span', {}, `${i.mcVersion} • ${i.loader}${i.loaderVersion ? ' ' + i.loaderVersion : ''}${i.source ? ' • from ' + i.source.type : ''} • played ${ago(i.lastPlayed)}`)),
    warn, i.lastMode ? el('span', { class: `tag ${i.lastMode}` }, i.lastMode) : null,
    el('button', { class: 'btn small', onclick: async () => { await call('settings:mode', state.mode, { instance: i.id }); go('home'); } }, 'Select'),
    el('button', { class: 'btn small', onclick: () => call('instances:open', i.id) }, 'Folder'),
    el('button', { class: 'btn small danger', onclick: async () => { if (await modal('Delete installation', `Delete "${i.name}" and all its files, including worlds? This cannot be undone.`, [{ label: 'Cancel', value: false }, { label: 'Delete', value: true, danger: true }])) { await call('instances:delete', i.id); await refreshInstances(); renderers.versions(); } } }, 'Delete'));
}
let clientUpdateInfo = null;
async function renderClientVersions() {
  const mc = $('#clientMc').value; const box = $('#clientVersions'); box.innerHTML = '';
  if (!mc) return;
  const r = await call('client:versions', mc);
  if (!r.installed.length) box.append(el('div', { class: 'muted small' }, `No Nexus Client build for ${mc}.`));
  for (const v of r.installed.sort((a, b) => (a.version < b.version ? 1 : -1))) {
    const active = v.version === r.active;
    box.append(el('div', { class: `item${active ? ' selected' : ''}` }, el('div', { class: 'meta' }, el('b', {}, `Nexus Client ${v.version}`), el('span', {}, `${v.source === 'bundled' ? 'Bundled with the launcher' : 'Downloaded update'} · Minecraft ${v.mc}`)),
      active ? el('span', { class: 'tag active' }, 'ACTIVE') : el('button', { class: 'btn small', onclick: async () => { await call('client:activate', mc, v.version); toast(`Switched to ${v.version}`); renderClientVersions(); } }, 'Use this version')));
  }
}
$('#clientMc').addEventListener('change', () => { clientUpdateInfo = null; $('#clientUpdateBox').innerHTML = ''; renderClientVersions(); });
$('#clientCheck').addEventListener('click', async () => {
  const mc = $('#clientMc').value; const box = $('#clientUpdateBox'); box.innerHTML = '';
  const r = await call('client:check', mc);
  if (!r.available) { box.append(el('div', { class: 'muted small' }, r.reason || `Up to date (${r.current || 'none installed'})`)); return; }
  clientUpdateInfo = r;
  box.append(el('div', { class: 'update-card' }, el('b', {}, `Nexus Client ${r.latest} is available${r.current ? ` (you have ${r.current})` : ''}`), el('p', { class: 'small' }, r.notes || 'No release notes.'),
    el('button', { class: 'btn primary small', onclick: async () => { await call('client:install', clientUpdateInfo); toast(`Installed Nexus Client ${r.latest}`); $('#progressCard').hidden = true; box.innerHTML = ''; renderClientVersions(); } }, 'Download and install')));
});
$('#clientRollback').addEventListener('click', async () => { const r = await call('client:rollback', $('#clientMc').value); toast(`Rolled back to ${r.active}`); renderClientVersions(); });
async function renderBackups() {
  const id = $('#backupInstance').value; const box = $('#backupList'); box.innerHTML = '';
  if (!id) return;
  const list = await call('backups:list', id);
  if (!list.length) box.append(el('div', { class: 'muted small' }, 'No backups yet. Backups are also made automatically before every client update and restore.'));
  for (const b of list.slice(0, 15)) box.append(el('div', { class: 'item' }, el('div', { class: 'meta' }, el('b', {}, b.file), el('span', {}, fmtBytes(b.size))),
    el('button', { class: 'btn small', onclick: async () => { if (await modal('Restore backup', `Restore configs from ${b.file}? Your current configs are backed up first. Worlds are not touched.`, [{ label: 'Cancel', value: false }, { label: 'Restore', value: true, primary: true }])) { const r = await call('backups:restore', id, b.file); toast(`Restored ${r.restored} files`); renderBackups(); } } }, 'Restore')));
}
$('#backupInstance').addEventListener('change', renderBackups);
$('#backupNow').addEventListener('click', async () => { const id = $('#backupInstance').value; if (!id) return; const r = await call('backups:create', id); toast(`Backed up ${r.count} files`); renderBackups(); });
$('#backupOpen').addEventListener('click', () => call('backups:open'));
renderers.versions = async function renderVersions() {
  loadManifest().catch(() => {});
  await refreshInstances();
  const box = $('#instanceList'); box.innerHTML = '';
  if (!state.instances.length) box.append(el('div', { class: 'muted' }, 'No installations yet.'));
  state.instances.forEach((i) => box.append(instanceItem(i)));
  const mcs = [...new Set([...SUPPORTED(), ...state.instances.filter((i) => i.loader === 'fabric').map((i) => i.mcVersion)])];
  const cm = $('#clientMc'); const prev = cm.value; cm.innerHTML = ''; mcs.forEach((m) => cm.append(el('option', { value: m }, `Minecraft ${m}`))); if (prev && mcs.includes(prev)) cm.value = prev;
  renderClientVersions();
  fillInstanceSelect($('#backupInstance')); renderBackups();
};

// ---------------- modpacks ----------------
function packSummary(info, target) {
  target.innerHTML = '';
  target.append(el('div', { class: 'item' },
    info.icon ? el('img', { src: info.icon, width: 44, height: 44 }) : null,
    el('div', { class: 'meta' }, el('b', {}, `${info.name || 'Unknown pack'} ${info.version || ''}`), el('span', {}, `${info.format} • ${info.mcVersion ? `Minecraft ${info.mcVersion}` : 'Minecraft version not found'} • ${info.loader || 'loader not found'} • ${info.files ?? 0} files`), info.description ? el('span', {}, info.description) : null)));
  if (info.problems && info.problems.length) target.append(el('ul', { class: 'problems' }, info.problems.map((p) => el('li', {}, p))));
}
async function choosePack(file) {
  state.packFile = file;
  const info = await call('packs:inspect', file);
  packSummary(info, $('#packInfo'));
  $('#convertPack').disabled = info.format !== 'mrpack';
  if (['mrpack', 'nexuspack', 'dawnpack'].includes(info.format)) {
    if (info.needsVersion || info.needsLoader) $('#packInfo').append(await packVersionPicker(info));
    $('#packInfo').append(el('div', { class: 'row gap' }, el('input', { id: 'packName', placeholder: 'Instance name (optional)', value: info.name || '' }),
      el('button', { class: 'btn primary', onclick: () => installPack(file) }, 'Install')));
  }
}
/** Shown when the pack doesn't say which Minecraft version (or loader) it needs. */
async function packVersionPicker(info) {
  const box = el('div', { class: 'pack-pick' });
  box.append(el('p', { class: 'small warn' }, info.needsVersion
    ? `This pack doesn't say which Minecraft version it needs. Pick one below${info.suggestedVersion ? ` (its files point to ${info.suggestedVersion})` : ''}. If you pick the wrong version, the mods may not load.`
    : "This pack doesn't say which mod loader it needs. Pick one below."));
  const row = el('div', { class: 'row gap wrap' });
  if (info.needsVersion) {
    const sel = el('select', { id: 'packMc' });
    const snaps = el('input', { type: 'checkbox', id: 'packSnaps' });
    const fill = () => {
      const keep = sel.value; sel.innerHTML = '';
      const list = state.manifest ? state.manifest.versions.filter((v) => v.type === 'release' || (snaps.checked && v.type === 'snapshot')).map((v) => v.id) : [];
      const ids = list.length ? list : [...new Set([info.suggestedVersion, ...SUPPORTED()].filter(Boolean))];
      ids.forEach((id) => sel.append(el('option', { value: id }, id + (SUPPORTED().includes(id) ? '  (Nexus Client)' : ''))));
      sel.value = keep && ids.includes(keep) ? keep : (info.suggestedVersion && ids.includes(info.suggestedVersion) ? info.suggestedVersion : (ids.includes('1.21.11') ? '1.21.11' : ids[0]));
    };
    if (!state.manifest) { try { state.manifest = await api.invoke('versions:manifest'); } catch { /* offline: fall back to known versions */ } }
    fill(); snaps.addEventListener('change', fill);
    row.append(el('div', { class: 'field' }, el('label', {}, 'Minecraft version'), sel), el('label', { class: 'check' }, snaps, ' Show snapshots'));
  }
  if (info.needsLoader) {
    const ls = el('select', { id: 'packLoader' });
    [['fabric', 'Fabric'], ['quilt', 'Quilt'], ['neoforge', 'NeoForge'], ['vanilla', 'Vanilla']].forEach(([v, l]) => ls.append(el('option', { value: v }, l)));
    row.append(el('div', { class: 'field' }, el('label', {}, 'Mod loader'), ls));
  }
  box.append(row);
  return box;
}
async function installPack(file) {
  const name = $('#packName') ? $('#packName').value.trim() : '';
  const choice = {};
  if ($('#packMc')) { if (!$('#packMc').value) return modal('Pick a version', 'Choose the Minecraft version this pack is for.'); choice.mcVersion = $('#packMc').value; }
  if ($('#packLoader')) choice.loader = $('#packLoader').value;
  toast('Installing pack...');
  const r = await call('packs:install', file, name, choice);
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


renderers.modpacks = renderModpacks;

// ---------------- mods ----------------
renderers.mods = async function renderMods() { await refreshInstances(); fillInstanceSelect($('#modInstance'), (await quiet('settings:modeGet', state.mode) || {}).instance); renderInstalledMods(); };
async function renderFabricApi(id) {
  const row = $('#fabricApiRow'); row.innerHTML = '';
  const inst = state.instances.find((i) => i.id === id);
  if (!inst || inst.loader !== 'fabric') return;
  const fa = await quiet('mods:fabricApi', id);
  if (!fa) return;
  const outdated = fa.installed && fa.latest && fa.installed !== fa.latest;
  row.append(el('span', { class: 'small' }, `Fabric API: ${fa.installed || 'not installed (added automatically at launch)'}${fa.latest ? ` · latest ${fa.latest}` : ''}`),
    (!fa.installed || outdated) ? el('button', { class: 'btn small', onclick: async () => { const f = await call('mods:installFabricApi', id); toast(`Installed ${f}`); renderInstalledMods(); } }, fa.installed ? 'Update Fabric API' : 'Install now') : null);
}
async function renderInstalledMods() {
  const id = $('#modInstance').value; const box = $('#installedMods'); box.innerHTML = '';
  $('#modProblems').innerHTML = ''; $('#modUpdateList').innerHTML = '';
  if (!id) return;
  renderFabricApi(id);
  const r = await call('mods:list', id);
  const ps = $('#modProfileSel'); ps.innerHTML = ''; ps.append(el('option', { value: '' }, 'Mod profiles...')); r.profiles.forEach((p) => ps.append(el('option', { value: p }, p)));
  if (r.problems.length) $('#modProblems').append(el('div', { class: 'problems-box' }, el('b', {}, `${r.problems.length} compatibility problem(s)`), el('ul', {}, r.problems.map((p) => el('li', {}, `${p.mod}: ${p.detail}`)))));
  const q = $('#modFilter').value.trim().toLowerCase();
  const list = r.mods.filter((m) => !q || `${m.file} ${m.meta?.name || ''} ${m.meta?.description || ''}`.toLowerCase().includes(q));
  if (!r.mods.length) box.append(el('div', { class: 'muted' }, 'No mods installed. Nexus Client and Fabric API are added automatically at launch.'));
  for (const m of list) {
    const tg = (mode, on) => el('label', { class: `mode-toggle ${mode}${on ? ' on' : ''}` }, el('input', { type: 'checkbox', checked: on, onchange: async (e) => { await call('mods:setMode', id, mode, m.base, e.target.checked); renderInstalledMods(); } }), mode);
    const meta = m.meta;
    box.append(el('div', { class: 'item mod' },
      el('div', { class: 'meta' }, el('b', {}, meta ? `${meta.name} ${meta.version}` : m.base), el('span', {}, meta ? (meta.description || 'No description') : 'Not a Fabric mod (no fabric.mod.json)'),
        el('span', { class: 'small muted' }, `${m.base} · ${(m.size / 1024).toFixed(0)} KB${meta && meta.authors.length ? ` · by ${meta.authors.slice(0, 3).join(', ')}` : ''}`)),
      tg('NORMAL', m.normal), tg('NEXUS', m.nexus),
      el('button', { class: 'btn small danger', onclick: async () => { if (await modal('Remove mod', `Remove ${m.base}?`, [{ label: 'Cancel', value: false }, { label: 'Remove', value: true, danger: true }])) { await call('instances:removeMod', id, m.file); renderInstalledMods(); } } }, 'Remove')));
  }
}
$('#modInstance').addEventListener('change', renderInstalledMods);
$('#modFilter').addEventListener('input', renderInstalledMods);
$('#modImport').addEventListener('click', async () => {
  const id = $('#modInstance').value; if (!id) return;
  const f = await call('dialog:file', 'jar'); if (!f) return;
  const r = await call('mods:import', id, f); toast(`Imported ${r.meta.name}`); renderInstalledMods();
});
$('#modUpdates').addEventListener('click', async () => {
  const id = $('#modInstance').value; if (!id) return;
  const box = $('#modUpdateList'); box.innerHTML = ''; box.append(el('div', { class: 'muted small' }, 'Checking Modrinth...'));
  const ups = await call('mods:updates', id);
  box.innerHTML = '';
  if (!ups.length) { box.append(el('div', { class: 'muted small' }, 'All mods known to Modrinth are up to date.')); return; }
  box.append(el('b', {}, `${ups.length} update(s) available`));
  for (const u of ups) box.append(el('div', { class: 'item' }, el('div', { class: 'meta' }, el('b', {}, u.name), el('span', {}, `${u.current || '?'} → ${u.latest}`)),
    el('button', { class: 'btn small', onclick: async () => { const f = await call('mods:applyUpdate', id, u); toast(`Updated to ${f}`); renderInstalledMods(); } }, 'Update')));
});
$('#modProfileSave').addEventListener('click', async () => {
  const id = $('#modInstance').value; if (!id) return;
  const inp = el('input', { placeholder: 'Profile name', maxlength: 32 });
  const ok = await modal('Save mod profile', el('div', {}, el('p', {}, 'Saves which mods are enabled right now.'), inp), [{ label: 'Cancel', value: false }, { label: 'Save', value: true, primary: true }]);
  if (ok && inp.value.trim()) { await call('mods:saveProfile', id, inp.value.trim()); toast('Profile saved'); renderInstalledMods(); }
});
$('#modProfileApply').addEventListener('click', async () => { const id = $('#modInstance').value, p = $('#modProfileSel').value; if (!id || !p) return; const n = await call('mods:applyProfile', id, p); toast(`Applied ${p} (${n} changed)`); renderInstalledMods(); });
$('#modProfileDelete').addEventListener('click', async () => { const id = $('#modInstance').value, p = $('#modProfileSel').value; if (!id || !p) return; await call('mods:deleteProfile', id, p); renderInstalledMods(); });
function resultCard(hit, buttonLabel, onClick) {
  return el('div', { class: 'result' }, el('img', { src: hit.icon_url || '', alt: '' }),
    el('div', { class: 'meta' }, el('b', {}, hit.title), el('p', {}, hit.description), el('div', { class: 'row gap' },
      el('span', { class: 'tag' }, `${Intl.NumberFormat('en', { notation: 'compact' }).format(hit.downloads)} downloads`),
      el('button', { class: 'btn small', onclick: onClick }, buttonLabel))));
}
$('#modGo').addEventListener('click', async () => {
  const inst = state.instances.find((i) => i.id === $('#modInstance').value);
  const type = $('#modType').value;
  const r = await call('mods:search', $('#modSearch').value, inst && inst.mcVersion, inst && inst.loader, type);
  const box = $('#modResults'); box.innerHTML = '';
  if (!r.hits.length) box.append(el('div', { class: 'muted' }, 'No results for this version/loader.'));
  r.hits.forEach((h) => box.append(resultCard(h, 'Install', async () => {
    if (!inst) return toast('Pick an installation', true);
    const f = await call('mods:install', inst.id, h.slug); toast(`Installed ${f}`); renderInstalledMods();
  })));
});
$('#modSearch').addEventListener('keydown', (e) => e.key === 'Enter' && $('#modGo').click());
$('#verifyBtn').addEventListener('click', async () => {
  const id = $('#modInstance').value; if (!id) return;
  const r = await call('instances:verify', id);
  toast(r.checked ? (r.bad.length ? `${r.bad.length} of ${r.checked} pack files changed or missing: ${r.bad.slice(0, 3).join(', ')}` : `All ${r.checked} pack files verified`) : 'This installation has no pack files to verify');
});

// ---------------- launch options ----------------
let sysCache = null;
renderers.launch = async function renderLaunch() {
  const s = state.settings;
  const ms = await call('settings:modeGet', state.mode);
  sysCache = sysCache || await quiet('system:info');
  const maxSafe = sysCache ? sysCache.memory.maxSafeMb : 16384;
  $('#memModeLabel').textContent = state.mode;
  $('#lMax').max = maxSafe; $('#lMaxNum').max = maxSafe;
  $('#lMax').value = ms.memoryMb; $('#lMaxNum').value = ms.memoryMb; $('#lMin').value = s.minMemoryMb;
  $('#memInfo').textContent = sysCache ? `· ${fmtBytes(sysCache.memory.total)} installed, recommended ${fmtMb(sysCache.memory.recommendedMb)}, at most ${fmtMb(maxSafe)}` : '';
  $('#lJava').value = s.javaPath; $('#lJvm').value = ms.jvmArgs || '';
  $('#lW').value = s.width; $('#lH').value = s.height; $('#lFull').checked = s.fullscreen; $('#lGameArgs').value = s.gameArgs;
  $('#lBehavior').value = s.launchBehavior;
  const info = await quiet('app:info'); $('#lDir').value = info ? `${info.dataDir}\\instances` : '';
};
$('#lMax').addEventListener('input', (e) => ($('#lMaxNum').value = e.target.value));
$('#lMaxNum').addEventListener('input', (e) => ($('#lMax').value = e.target.value));
$('#lRecommend').addEventListener('click', () => { if (sysCache) { $('#lMax').value = $('#lMaxNum').value = sysCache.memory.recommendedMb; } });
$('#lJavaPick').addEventListener('click', async () => { const p = await call('dialog:javaPath'); if (p) $('#lJava').value = p; });
$('#lJavaTest').addEventListener('click', async () => {
  const p = $('#lJava').value.trim();
  if (!p) { $('#lJavaResult').textContent = 'Using the managed runtime: the launcher downloads the exact Java each Minecraft version needs (Java 21 for 1.21.x).'; return; }
  const r = await call('java:probe', p);
  $('#lJavaResult').className = `small ${r.major ? (r.major >= 21 ? 'ok' : 'warn') : 'warn'}`;
  $('#lJavaResult').textContent = r.major ? `Java ${r.major} detected${r.major < 21 ? ' — Minecraft 1.21 needs Java 21, the managed runtime will be used instead.' : '.'}` : 'That file is not a working Java executable.';
});
$('#lDirOpen').addEventListener('click', () => call('app:openDataDir'));
$('#lSave').addEventListener('click', async () => {
  const max = Number($('#lMaxNum').value);
  if (sysCache && max > sysCache.memory.maxSafeMb) return showError(new Error(`That is more memory than this PC can spare. Use at most ${sysCache.memory.maxSafeMb} MB.`));
  await call('settings:mode', state.mode, { memoryMb: max, jvmArgs: $('#lJvm').value.trim() });
  state.settings = await call('settings:set', { minMemoryMb: Number($('#lMin').value), javaPath: $('#lJava').value.trim(), width: Number($('#lW').value), height: Number($('#lH').value), fullscreen: $('#lFull').checked, gameArgs: $('#lGameArgs').value.trim(), launchBehavior: $('#lBehavior').value, closeOnLaunch: false });
  toast(`Launch options saved (${state.mode} mode memory and JVM arguments)`);
});

// ---------------- performance ----------------
async function refreshPerf() {
  const s = await quiet('system:info'); if (!s) return;
  sysCache = s;
  $('#pCpu').textContent = s.cpu.usage == null ? '...' : `${s.cpu.usage}%`; $('#pCpuModel').textContent = `${s.cpu.model} · ${s.cpu.cores} threads`;
  $('#pRam').textContent = fmtBytes(s.memory.total); $('#pRamFree').textContent = `${fmtBytes(s.memory.free)} available`;
  $('#pAlloc').textContent = fmtMb(s.memory.allocatedMb); $('#pAllocRec').textContent = `recommended ${fmtMb(s.memory.recommendedMb)}`;
  $('#pDisk').textContent = s.disk ? `${fmtBytes(s.disk.free)} free` : '-'; $('#pDiskTotal').textContent = s.disk ? `of ${fmtBytes(s.disk.total)}` : '';
  $('#pGpu').textContent = s.gpus.length ? s.gpus.join(', ') : 'Unknown';
  $('#pJava').textContent = s.javaVersion ? `Java ${s.javaVersion} (custom)` : 'Managed runtime (picked per version)';
  $('#pProc').textContent = s.running ? 'Running' : 'Not running';
  $('#pRecs').innerHTML = ''; s.recommendations.forEach((r) => $('#pRecs').append(el('li', {}, r)));
  if (s.cpu.usage != null) { state.cpuHist.push(s.cpu.usage); if (state.cpuHist.length > 60) state.cpuHist.shift(); }
  const c = $('#pGraph'), g = c.getContext('2d'); g.clearRect(0, 0, c.width, c.height);
  g.strokeStyle = getComputedStyle(document.body).getPropertyValue('--accent').trim() || '#2fbf71'; g.lineWidth = 2; g.beginPath();
  state.cpuHist.forEach((v, i) => { const x = (i / 59) * c.width, y = c.height - (v / 100) * (c.height - 4) - 2; i ? g.lineTo(x, y) : g.moveTo(x, y); });
  g.stroke();
}
renderers.performance = function renderPerf() { refreshPerf(); state.perfTimer = setInterval(refreshPerf, 2000); };

// ---------------- news ----------------
let newsFilter = 'all';
renderers.news = async function renderNews() {
  const n = await loadNews();
  $('#newsSource').textContent = n.source === 'online' ? 'Live news feed' : n.source === 'cached' ? 'Offline: showing the last downloaded news' : 'Built-in news (set a news feed in Settings for live updates)';
  const types = ['all', ...new Set(n.items.map((x) => x.type))];
  const f = $('#newsFilters'); f.innerHTML = '';
  types.forEach((ty) => f.append(el('button', { class: `chip-btn${ty === newsFilter ? ' on' : ''}`, onclick: () => { newsFilter = ty; renderers.news(); } }, ty)));
  const box = $('#newsList'); box.innerHTML = '';
  n.items.filter((x) => newsFilter === 'all' || x.type === newsFilter).forEach((x) => box.append(newsItem(x, true)));
  if (n.supported && n.supported.length) box.append(el('div', { class: 'small muted mt' }, `Supported Minecraft versions: ${n.supported.join(', ')}`));
};

// ---------------- settings ----------------
renderers.settings = async function renderSettings() {
  const s = state.settings;
  $('#sTheme').value = s.theme; $('#sXmas').checked = s.christmasEffects; $('#sSnow').value = s.snowIntensity; $('#sSnowLbl').textContent = s.snowIntensity;
  $('#sBg').value = s.background; $('#sAccentMode').checked = !s.accentColor; $('#sAccent').value = s.accentColor || '#2fbf71'; $('#sAnim').value = s.animations; $('#sLang').value = s.language;
  $('#sLogin').checked = s.openAtLogin; $('#sMin').checked = s.startMinimized; $('#sBehavior').value = s.launchBehavior; $('#sBaritone').value = s.baritonePrompt; $('#sIas').value = s.accountSwitcherPrompt;
  $('#sNotifyUpd').checked = s.notifyUpdates; $('#sNotifyExit').checked = s.notifyGameExit;
  $('#sAuto').checked = s.checkUpdatesOnStart; $('#sFeed').value = s.updateUrl; $('#sClientFeed').value = s.clientFeedUrl; $('#sNews').value = s.newsUrl; $('#sDl').value = s.downloadDir;
  $('#sDiscord').checked = s.discordRpc; $('#sDiscordId').value = s.discordClientId; $('#sClient').value = s.msaClientId; $('#sLog').value = s.logLevel;
  const info = await quiet('app:info'); $('#dataDir').textContent = info ? `Data: ${info.dataDir}` : '';
  const d = await quiet('discord:status'); $('#sDiscordStatus').textContent = d ? (d.active ? 'Connected to Discord' : d.reason || '') : '';
};
$('#sSnow').addEventListener('input', (e) => ($('#sSnowLbl').textContent = e.target.value));
$('#sDlPick').addEventListener('click', async () => { const p = await call('dialog:folder'); if (p) $('#sDl').value = p; });
$('#sDlReset').addEventListener('click', () => ($('#sDl').value = ''));
$('#saveSettings').addEventListener('click', async () => {
  state.settings = await call('settings:set', {
    theme: $('#sTheme').value, christmasEffects: $('#sXmas').checked, snowIntensity: Number($('#sSnow').value), background: $('#sBg').value,
    accentColor: $('#sAccentMode').checked ? '' : $('#sAccent').value, animations: $('#sAnim').value, language: $('#sLang').value,
    openAtLogin: $('#sLogin').checked, startMinimized: $('#sMin').checked, launchBehavior: $('#sBehavior').value, baritonePrompt: $('#sBaritone').value, accountSwitcherPrompt: $('#sIas').value,
    notifyUpdates: $('#sNotifyUpd').checked, notifyGameExit: $('#sNotifyExit').checked,
    checkUpdatesOnStart: $('#sAuto').checked, updateUrl: $('#sFeed').value.trim(), clientFeedUrl: $('#sClientFeed').value.trim(), newsUrl: $('#sNews').value.trim(), downloadDir: $('#sDl').value.trim(),
    discordRpc: $('#sDiscord').checked, discordClientId: $('#sDiscordId').value.trim(), msaClientId: $('#sClient').value.trim(), logLevel: $('#sLog').value,
  });
  applyAppearance(); state.news = null;
  toast('Settings saved'); renderers.settings();
});
$('#resetSettings').addEventListener('click', async () => {
  if (!(await modal('Reset settings', 'Reset every launcher setting to its default? Accounts, installations and skins are kept.', [{ label: 'Cancel', value: false }, { label: 'Reset', value: true, danger: true }]))) return;
  state.settings = await call('settings:reset'); applyAppearance(); renderers.settings(); toast('Settings reset');
});
$('#openData').addEventListener('click', () => call('app:openDataDir'));
$('#openLogs').addEventListener('click', () => call('app:openLogs'));
async function checkUpdates(show) {
  try {
    const r = await api.invoke('update:check');
    const text = r.available ? `Update ${r.latest} available` : r.reason || `Up to date (${r.current || ''})`;
    $('#homeUpdate').textContent = text; $('#updateResult').textContent = text;
    if (r.available && state.settings.notifyUpdates) notify('Nexus Client', `Launcher update ${r.latest} is available`);
    if (show) toast(text);
  } catch (e) { const f = parseErr(e); $('#homeUpdate').textContent = 'Update check failed'; if (show) showError(e); else console.warn(f.message); }
}
$('#checkUpdate').addEventListener('click', () => checkUpdates(true));

// ---------------- boot ----------------
(async function boot() {
  state.settings = await call('settings:get');
  state.accounts = await call('auth:list');
  await refreshInstances();
  fillInstanceSelect($('#playInstance'));
  await setMode(state.settings.lastMode || 'NORMAL', false);
  await renderers.home();
  if (state.settings.checkUpdatesOnStart) checkUpdates(false); else $('#homeUpdate').textContent = 'Automatic checks off';
})();
