'use strict';
const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const http = require('http');
const crypto = require('crypto');

process.env.NEXUS_HOME = fs.mkdtempSync(path.join(os.tmpdir(), 'nexus-l-'));
const paths = require('../src/core/paths');
const config = require('../src/core/config');
const errors = require('../src/core/errors');
const system = require('../src/core/system');
const news = require('../src/core/news');
const discord = require('../src/core/discord');
const baritone = require('../src/core/baritone');
const skins = require('../src/core/skins');
const mods = require('../src/core/mods');
const clientUpdates = require('../src/core/clientUpdates');
const archive = require('../src/core/archive');
const net = require('../src/core/http');

test('friendly errors explain common failures', () => {
  assert.strictEqual(errors.friendly(new Error('getaddrinfo ENOTFOUND api.modrinth.com')).title, 'No connection');
  assert.strictEqual(errors.friendly(new Error('Integrity check failed for x')).title, 'Corrupted download');
  assert.strictEqual(errors.friendly(new Error('ENOSPC: no space left')).title, 'Not enough disk space');
  assert.strictEqual(errors.friendly(new Error('Your Microsoft session expired. Please sign in again.')).title, 'Session expired');
  const other = errors.friendly(new Error('weird'));
  assert.strictEqual(other.message, 'weird');
});

test('memory recommendation never exceeds what the PC can spare', () => {
  const GB = 1024 ** 3;
  assert.strictEqual(system.recommendMemoryMb(4 * GB), 2048);
  assert.strictEqual(system.recommendMemoryMb(16 * GB), 8192);
  assert.strictEqual(system.recommendMemoryMb(64 * GB), 8192);
  assert.strictEqual(system.recommendMemoryMb(3 * GB), 1024);
  assert.strictEqual(system.maxSafeMemoryMb(16 * GB), 14336);
});

test('news manifest is validated, typed and sorted', () => {
  const m = news.validate({ items: [{ title: 'old', date: '2026-01-01', type: 'fix' }, { title: 'new', date: '2026-12-01', type: 'bogus' }, { nope: 1 }], supported: ['1.21.11'] });
  assert.deepStrictEqual(m.items.map((i) => i.title), ['new', 'old']);
  assert.strictEqual(m.items[0].type, 'announcement');
  assert.throws(() => news.validate({}));
  const bundled = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'resources', 'news.json'), 'utf8'));
  assert.ok(news.validate(bundled).items.length > 0);
});

test('discord frames and activity text', () => {
  const f = discord.encode(1, { a: 1 });
  assert.strictEqual(f.readInt32LE(0), 1);
  assert.strictEqual(f.readInt32LE(4), Buffer.byteLength('{"a":1}'));
  const a = discord.activityFor({ version: '1.21.11', mode: 'NEXUS', inGame: true, start: 1000 });
  assert.match(a.details, /Playing NEXUS CLIENT/);
  assert.strictEqual(a.state, 'Nexus mode');
  assert.strictEqual(a.timestamps.start, 1);
});

test('baritone picker only accepts releases that name the version', () => {
  const rel = (name, assets, extra = {}) => ({ name, tag_name: name, body: '', assets, ...extra });
  const asset = (n, digest) => ({ name: n, browser_download_url: `https://github.com/cabaletta/baritone/releases/download/x/${n}`, digest, size: 10 });
  const list = [
    rel('v1.15.0 for 1.21.4', [asset('baritone-standalone-fabric-1.15.0.jar', 'sha256:aa')]),
    rel('v1.16.0 for 1.21.11', [asset('baritone-api-forge-1.16.0.jar'), asset('baritone-standalone-fabric-1.16.0.jar', 'sha256:bb')]),
    rel('v1.17 for 1.21.11', [asset('baritone-standalone-fabric-1.17.jar')], { prerelease: true }),
  ];
  const hit = baritone.pick(list, '1.21.11');
  assert.strictEqual(hit.name, 'baritone-standalone-fabric-1.16.0.jar');
  assert.strictEqual(hit.sha256, 'bb');
  assert.strictEqual(baritone.pick(list, '1.21.1'), null); // 1.21.11 must not match 1.21.1
  assert.strictEqual(baritone.pick(list, '1.20.4'), null);
});

function png(w, h) {
  const b = Buffer.alloc(33);
  Buffer.from('89504e470d0a1a0a', 'hex').copy(b, 0);
  b.writeUInt32BE(13, 8); b.write('IHDR', 12); b.writeUInt32BE(w, 16); b.writeUInt32BE(h, 20);
  return b;
}

test('skin library validates PNG size and stores skins', () => {
  assert.throws(() => skins.checkSkin(Buffer.from('nope')), /PNG/);
  assert.throws(() => skins.checkSkin(png(128, 128)), /64x64/);
  assert.deepStrictEqual(skins.checkSkin(png(64, 32)), { width: 64, height: 32 });
  const f = path.join(process.env.NEXUS_HOME, 'steve.png');
  fs.writeFileSync(f, png(64, 64));
  const s = skins.add(f, 'Steve', 'slim');
  assert.strictEqual(skins.list().length, 1);
  assert.strictEqual(skins.list()[0].variant, 'slim');
  skins.update(s.id, { name: 'Alex', variant: 'classic' });
  assert.strictEqual(skins.list()[0].name, 'Alex');
  assert.rejects(() => skins.apply({ type: 'offline' }, s.id), /Microsoft/);
  skins.remove(s.id);
  assert.strictEqual(skins.list().length, 0);
});

async function makeJar(file, fmj) {
  await archive.createZip(file, [{ name: 'fabric.mod.json', data: JSON.stringify(fmj) }, { name: 'a/B.class', data: 'x' }]);
}

test('mod analysis finds missing deps, conflicts and version mismatches; modes switch jars', async () => {
  const inst = config.createInstance({ name: 'Mods test', mcVersion: '1.21.11', loader: 'fabric' });
  const dir = path.join(config.instanceDir(inst.id), 'mods');
  await makeJar(path.join(dir, 'a.jar'), { id: 'a', name: 'A', version: '1', depends: { minecraft: '~1.21.11', b: '*', 'fabric-api-base': '*' } });
  await makeJar(path.join(dir, 'c.jar'), { id: 'c', name: 'C', version: '1', depends: { minecraft: '1.20.1' }, breaks: { a: '*' } });
  await makeJar(path.join(dir, 'baritone-standalone-fabric-1.0.jar'), { id: 'baritone', name: 'Baritone', version: '1' });
  const list = await mods.list(inst.id);
  assert.strictEqual(list.length, 3);
  const problems = mods.analyze(list, '1.21.11');
  const kinds = problems.map((p) => p.type).sort();
  assert.deepStrictEqual(kinds, ['conflict', 'missing', 'missing', 'version']);
  // Baritone is off in NORMAL by default and on in NEXUS
  assert.strictEqual(mods.applyMode(inst.id, 'NORMAL'), 1);
  assert.ok(fs.existsSync(path.join(dir, 'baritone-standalone-fabric-1.0.jar.disabled')));
  mods.setModeEnabled(inst.id, 'NEXUS', 'c.jar', false);
  mods.applyMode(inst.id, 'NEXUS');
  assert.ok(fs.existsSync(path.join(dir, 'baritone-standalone-fabric-1.0.jar')));
  assert.ok(fs.existsSync(path.join(dir, 'c.jar.disabled')));
  // switching back to NORMAL does not lose NEXUS's choice
  mods.applyMode(inst.id, 'NORMAL');
  assert.ok(fs.existsSync(path.join(dir, 'c.jar')));
  assert.ok(mods.isOnInMode(config.getInstance(inst.id), 'NEXUS', 'c.jar') === false);
  await mods.saveProfile(inst.id, 'pvp');
  assert.deepStrictEqual(Object.keys(mods.profiles(inst.id)), ['pvp']);
  await assert.rejects(() => mods.importJar(inst.id, path.join(process.env.NEXUS_HOME, 'steve.png')), /jar/);
});

test('client versions: activate, rollback and config backup/restore', async () => {
  const mc = '1.21.11';
  const bundledDir = fs.mkdtempSync(path.join(os.tmpdir(), 'nx-b-'));
  const bundled = path.join(bundledDir, `nexus-client-0.1.0+mc${mc}.jar`);
  fs.writeFileSync(bundled, 'old');
  assert.strictEqual(clientUpdates.jarFor(mc, bundled).version, '0.1.0');
  const v2dir = path.join(paths.root(), 'client', '0.2.0');
  fs.mkdirSync(v2dir, { recursive: true });
  fs.writeFileSync(path.join(v2dir, `nexus-client-0.2.0+mc${mc}.jar`), 'new');
  assert.strictEqual(clientUpdates.jarFor(mc, bundled).version, '0.2.0'); // newest wins without a choice
  clientUpdates.activate(mc, '0.1.0', bundled);
  assert.strictEqual(clientUpdates.jarFor(mc, bundled).version, '0.1.0');
  clientUpdates.activate(mc, '0.2.0', bundled);
  assert.strictEqual(clientUpdates.rollback(mc, bundled).active, '0.1.0');
  assert.throws(() => clientUpdates.activate(mc, '9.9.9', bundled), /not installed/);
  await assert.rejects(() => clientUpdates.install({ url: 'https://x/y.jar', version: '1', mc }), /checksum/);

  const inst = config.createInstance({ name: 'Backup test', mcVersion: mc, loader: 'fabric' });
  const base = config.instanceDir(inst.id);
  fs.mkdirSync(path.join(base, 'nexus'), { recursive: true });
  fs.mkdirSync(path.join(base, 'saves', 'World'), { recursive: true });
  fs.writeFileSync(path.join(base, 'nexus', 'a.json'), '1');
  fs.writeFileSync(path.join(base, 'saves', 'World', 'level.dat'), 'world');
  const b = await clientUpdates.backupInstance(inst.id);
  assert.strictEqual(b.count, 1); // saves are never part of config backups
  fs.writeFileSync(path.join(base, 'nexus', 'a.json'), '2');
  await clientUpdates.restoreBackup(inst.id, path.basename(b.file));
  assert.strictEqual(fs.readFileSync(path.join(base, 'nexus', 'a.json'), 'utf8'), '1');
  assert.ok(clientUpdates.listBackups(inst.id).length >= 2); // includes the safety backup
  await assert.rejects(() => clientUpdates.restoreBackup(inst.id, '../x.zip'), /Unsafe|escapes/);
});

test('per-mode launcher settings stay separate', () => {
  config.setModeSettings('NORMAL', { memoryMb: 3072, jvmArgs: '-Da' });
  config.setModeSettings('NEXUS', { memoryMb: 6144 });
  assert.strictEqual(config.modeSettings('NORMAL').memoryMb, 3072);
  assert.strictEqual(config.modeSettings('NEXUS').memoryMb, 6144);
  assert.strictEqual(config.modeSettings('NORMAL').jvmArgs, '-Da');
  config.setSettings({ lastMode: 'NEXUS' });
  assert.strictEqual(config.modeSettings('NORMAL').memoryMb, 3072);
  const r = config.resetSettings();
  assert.strictEqual(r.lastMode, 'NORMAL');
});

test('downloads resume from a partial file and verify the hash', async () => {
  const body = crypto.randomBytes(200000);
  const sha256 = crypto.createHash('sha256').update(body).digest('hex');
  let ranged = false;
  const srv = http.createServer((req, res) => {
    const m = /bytes=(\d+)-/.exec(req.headers.range || '');
    if (m) { ranged = true; const start = Number(m[1]); res.writeHead(206, { 'Content-Length': body.length - start }); res.end(body.subarray(start)); }
    else { res.writeHead(200, { 'Content-Length': body.length }); res.end(body); }
  });
  await new Promise((r) => srv.listen(0, '127.0.0.1', r));
  const url = `http://127.0.0.1:${srv.address().port}/f.bin`;
  const dest = path.join(process.env.NEXUS_HOME, 'dl', 'f.bin');
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  fs.writeFileSync(`${dest}.part`, body.subarray(0, 50000));
  const saved = { ...process.env };
  delete process.env.HTTP_PROXY; delete process.env.HTTPS_PROXY; delete process.env.http_proxy; delete process.env.https_proxy;
  try {
    await net.download(url, dest, { sha256, size: body.length });
    assert.ok(ranged);
    assert.ok(fs.readFileSync(dest).equals(body));
    await assert.rejects(() => net.download(url, `${dest}2`, { sha256: '00'.repeat(32) }), /Integrity/);
    assert.ok(!fs.existsSync(`${dest}2.part`));
  } finally { Object.assign(process.env, saved); srv.close(); }
});

test('packs without a Minecraft version can be installed with a picked version', async () => {
  const detect = require('../src/core/packs/detect');
  const choice = require('../src/core/packs/choice');
  const f = path.join(process.env.NEXUS_HOME, 'noversion.mrpack');
  await archive.createZip(f, [
    { name: 'modrinth.index.json', data: JSON.stringify({ formatVersion: 1, game: 'minecraft', name: 'No Version', versionId: '1', files: [], dependencies: { 'fabric-loader': '0.17.0' } }) },
    { name: 'overrides/mods/sodium-fabric-0.6.0+mc1.21.4.jar', data: 'x' },
    { name: 'overrides/config/a.txt', data: 'cfg' },
  ]);
  const info = await detect.inspect(f);
  assert.strictEqual(info.needsVersion, true);
  await assert.rejects(() => detect.install(f, {}), /No Minecraft version/);
  assert.strictEqual(config.listInstances().filter((i) => i.name === 'No Version').length, 0);
  await assert.rejects(() => detect.install(f, { choice: { mcVersion: '1.21; rm -rf' } }), /Invalid Minecraft version/);
  const r = await detect.install(f, { choice: { mcVersion: '1.21.11' } });
  assert.strictEqual(r.instance.mcVersion, '1.21.11');
  assert.strictEqual(r.instance.loader, 'fabric');
  assert.ok(fs.existsSync(path.join(config.instanceDir(r.instance.id), 'config', 'a.txt')));
  // a version the pack declares always wins over a manual choice
  assert.deepStrictEqual(choice.withoutAnswered(['minecraft version missing', 'other'], { mcVersion: '1.21.11' }), ['other']);
  assert.strictEqual(detect.guessVersion(['mods/sodium-fabric-0.6.0+mc1.21.4.jar', 'mods/fabric-api-0.110.0+1.21.4.jar', 'mods/foo-1.2.3.jar']), '1.21.4');
  assert.strictEqual(detect.guessVersion(['mods/foo.jar']), null);
});

test('nexuspack without version and loader takes both from the picker', async () => {
  const detect = require('../src/core/packs/detect');
  const f = path.join(process.env.NEXUS_HOME, 'bare.nexuspack');
  await archive.createZip(f, [{ name: 'nexuspack.json', data: JSON.stringify({ format: 'nexuspack', formatVersion: 1, id: 'bare', name: 'Bare', version: '1', files: [] }) }]);
  const info = await detect.inspect(f);
  assert.ok(info.needsVersion && info.needsLoader);
  await assert.rejects(() => detect.install(f, { choice: { mcVersion: '1.21.11' } }), /loader/);
  const r = await detect.install(f, { choice: { mcVersion: '1.21.11', loader: 'fabric' } });
  assert.strictEqual(r.instance.mcVersion, '1.21.11');
  assert.strictEqual(r.instance.loader, 'fabric');
});

test('account switcher picker only accepts verified IAS files from Modrinth', () => {
  const ias = require('../src/core/accountSwitcher');
  const file = (o = {}) => ({ primary: true, filename: 'IAS-9.0.8+1.21.11-fabric.jar', url: 'https://cdn.modrinth.com/data/cudtvDnd/versions/MwO8YI2m/IAS-9.0.8%2B1.21.11-fabric.jar', hashes: { sha512: 'ab' }, size: 10, ...o });
  const ver = (o = {}) => ({ project_id: 'cudtvDnd', loaders: ['fabric', 'quilt'], version_type: 'release', version_number: '9.0.8', files: [file()], dependencies: [{ project_id: 'P7dR8mSH', dependency_type: 'required' }], ...o });
  const hit = ias.pick([ver({ version_type: 'beta', version_number: '9.1b' }), ver()], 'fabric');
  assert.strictEqual(hit.version, '9.0.8');
  assert.strictEqual(hit.needsFabricApi, true);
  assert.strictEqual(ias.pick([ver()], 'neoforge'), null);
  assert.strictEqual(ias.pick([ver({ files: [file({ hashes: { sha1: 'x' } })] })], 'fabric'), null);
  assert.strictEqual(ias.pick([ver({ files: [file({ url: 'https://evil.example/IAS.jar' })] })], 'fabric'), null);
  assert.strictEqual(ias.pick([ver({ project_id: 'other' })], 'fabric'), null);
  const dir = path.join(process.env.NEXUS_HOME, 'iasmods');
  fs.mkdirSync(dir, { recursive: true });
  assert.strictEqual(ias.installedIn(dir), null);
  fs.writeFileSync(path.join(dir, 'IAS-9.0.8+1.21.11-fabric.jar.disabled'), 'x');
  assert.ok(ias.installedIn(dir));
  return assert.rejects(() => ias.install(path.join(dir, 'x'), '1.21.11', 'neoforge'), /Fabric and Quilt/);
});

test('every supported Minecraft version has a bundled client jar target', () => {
  const launch = require('../src/core/launch');
  assert.strictEqual(launch.modTargetFor('1.21.9'), '1.21.10');
  assert.strictEqual(launch.modTargetFor('1.20'), '1.20.1');
  assert.strictEqual(launch.modTargetFor('26.2'), '26.2');
  const dir = path.join(process.env.NEXUS_HOME, 'modjars');
  fs.mkdirSync(dir, { recursive: true });
  const targets = ['26.3', '26.2', '26.1.2', '1.21.11', '1.21.10', '1.21.8', '1.21.5', '1.21.4', '1.21.1', '1.20.6', '1.20.4', '1.20.1'];
  for (const t of targets) fs.writeFileSync(path.join(dir, `nexus-client-0.1.0+mc${t}.jar`), 'x');
  fs.writeFileSync(path.join(dir, 'nexus-client-0.1.0+mc1.21.11-sources.jar'), 'x');
  const old = process.env.NEXUS_MOD_DIR;
  process.env.NEXUS_MOD_DIR = dir;
  try {
    const news = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'resources', 'news.json'), 'utf8'));
    for (const v of news.supported) {
      const jar = launch.bundledModFor(v);
      assert.ok(jar, `no jar for ${v}`);
      assert.ok(jar.endsWith(`+mc${launch.modTargetFor(v)}.jar`), `${v} -> ${jar}`);
    }
  } finally {
    if (old === undefined) delete process.env.NEXUS_MOD_DIR; else process.env.NEXUS_MOD_DIR = old;
  }
});
