'use strict';
const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const crypto = require('crypto');

process.env.NEXUS_HOME = fs.mkdtempSync(path.join(os.tmpdir(), 'nexus-test-'));
const paths = require('../src/core/paths');
const archive = require('../src/core/archive');
const rules = require('../src/core/rules');
const launch = require('../src/core/launch');
const versions = require('../src/core/versions');
const mrpack = require('../src/core/packs/mrpack');
const nexuspack = require('../src/core/packs/nexuspack');
const detect = require('../src/core/packs/detect');
const config = require('../src/core/config');
const auth = require('../src/core/auth');
const java = require('../src/core/java');

const tmp = (n) => path.join(process.env.NEXUS_HOME, n);

test('safeJoin blocks traversal and absolute paths', () => {
  const base = tmp('base');
  assert.strictEqual(paths.safeJoin(base, 'mods/a.jar'), path.join(base, 'mods', 'a.jar'));
  for (const bad of ['../x', 'mods/../../x', '/etc/passwd', 'C:/Windows/x', 'a\\..\\..\\b', '', 'a\0b']) {
    assert.throws(() => paths.safeJoin(base, bad), /Unsafe|escapes/, bad);
  }
});

test('rules evaluate os and features', () => {
  const os = rules.osName();
  assert.strictEqual(rules.allowed(undefined), true);
  assert.strictEqual(rules.allowed([{ action: 'allow', os: { name: os } }]), true);
  assert.strictEqual(rules.allowed([{ action: 'allow' }, { action: 'disallow', os: { name: os } }]), false);
  assert.strictEqual(rules.allowed([{ action: 'allow', features: { is_demo_user: true } }], { is_demo_user: false }), false);
});

test('mavenPath builds library paths', () => {
  assert.strictEqual(versions.mavenPath('net.fabricmc:fabric-loader:0.20.1'), 'net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar');
  assert.strictEqual(versions.mavenPath('org.lwjgl:lwjgl:3.3.3:natives-windows'), 'org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-windows.jar');
});

test('merge lets child libraries win and concatenates arguments', () => {
  const parent = { id: 'p', mainClass: 'A', libraries: [{ name: 'org.ow2.asm:asm:9.0' }, { name: 'x:y:1' }], arguments: { game: ['--a'], jvm: ['-Da'] } };
  const child = { id: 'c', inheritsFrom: 'p', mainClass: 'B', libraries: [{ name: 'org.ow2.asm:asm:9.9' }], arguments: { game: ['--b'] } };
  const m = versions.merge(parent, child);
  assert.strictEqual(m.mainClass, 'B');
  assert.deepStrictEqual(m.libraries.map((l) => l.name), ['org.ow2.asm:asm:9.9', 'x:y:1']);
  assert.deepStrictEqual(m.arguments.game, ['--a', '--b']);
  assert.strictEqual(m.jar, 'p');
});

test('buildArgs substitutes variables and passes the edition', () => {
  const json = {
    id: 'fabric-x', mainClass: 'net.fabricmc.loader.impl.launch.knot.KnotClient', assetIndex: { id: '29' },
    arguments: { game: ['--username', '${auth_player_name}', '--uuid', '${auth_uuid}', { rules: [{ action: 'allow', features: { is_demo_user: true } }], value: '--demo' }],
      jvm: ['-Djava.library.path=${natives_directory}', '-cp', '${classpath}'] },
  };
  const a = launch.buildArgs({ json, classpath: ['a.jar'], clientJar: 'mc.jar', nativesDir: 'nat', gameDir: 'g', account: { name: 'Steve', id: 'abc', accessToken: '0', type: 'offline' }, memoryMb: 2048, mode: 'NEXUS' });
  assert.ok(a.jvm.includes('-Dnexus.mode=NEXUS'));
  assert.ok(a.jvm.includes('-Xmx2048m'));
  assert.ok(a.jvm.includes('-Djava.library.path=nat'));
  assert.ok(a.jvm.some((x) => x.includes('a.jar') && x.includes('mc.jar')));
  assert.deepStrictEqual(a.game, ['--username', 'Steve', '--uuid', 'abc']);
});

test('offline uuid is stable and v3', () => {
  const u = auth.offlineUuid('Steve');
  assert.strictEqual(u, auth.offlineUuid('Steve'));
  assert.strictEqual(u[12], '3');
});

test('java version parsing', () => {
  assert.strictEqual(java.parseMajor('java version "1.8.0_402"'), 8);
  assert.strictEqual(java.parseMajor('openjdk version "21.0.5" 2024-10-15'), 21);
  assert.strictEqual(java.parseMajor('java version "26.0.1" 2026-04-21'), 26);
});

test('archive extraction rejects zip-slip entries', async () => {
  const z = tmp('evil.zip');
  // yazl refuses to write such names, so write a same-length safe name and patch the bytes.
  await archive.createZip(z, [{ name: 'ok.txt', data: 'fine' }, { name: 'XX/XX/escape.txt', data: 'bad' }]);
  const buf = fs.readFileSync(z);
  fs.writeFileSync(z, Buffer.from(buf.toString('latin1').split('XX/XX/escape.txt').join('../../escape.txt'), 'latin1'));
  await assert.rejects(archive.extract(z, tmp('evil-out')), /Unsafe|escapes|invalid relative path/);
  assert.ok(!fs.existsSync(path.join(process.env.NEXUS_HOME, 'escape.txt')));
});

async function makeMrpack(file, extra = {}) {
  const index = {
    formatVersion: 1, game: 'minecraft', versionId: '1.0', name: 'Test Pack', summary: 'tests',
    files: [
      { path: 'mods/a.jar', hashes: { sha1: 'a'.repeat(40), sha512: 'b'.repeat(128) }, downloads: ['https://cdn.modrinth.com/data/x/a.jar'], fileSize: 10 },
      { path: 'mods/evil.jar', hashes: { sha1: 'c'.repeat(40) }, downloads: ['https://evil.example.com/e.jar'], fileSize: 1 },
      { path: '../escape.jar', hashes: { sha1: 'd'.repeat(40) }, downloads: ['https://cdn.modrinth.com/e.jar'] },
      { path: 'mods/server-only.jar', env: { client: 'unsupported', server: 'required' }, hashes: { sha1: 'e'.repeat(40) }, downloads: ['https://cdn.modrinth.com/s.jar'] },
    ],
    dependencies: { minecraft: '1.21.11', 'fabric-loader': '0.20.1' },
    ...extra,
  };
  await archive.createZip(file, [
    { name: 'modrinth.index.json', data: JSON.stringify(index) },
    { name: 'overrides/config/test.json', data: '{"a":1}' },
    { name: 'client-overrides/options.txt', data: 'fov:90' },
  ]);
}

test('mrpack parse: loader detection, host allow-list, path safety, env filtering', async () => {
  const f = tmp('test.mrpack');
  await makeMrpack(f);
  const m = await mrpack.parse(f);
  assert.strictEqual(m.mcVersion, '1.21.11');
  assert.strictEqual(m.loader, 'fabric');
  assert.strictEqual(m.loaderVersion, '0.20.1');
  assert.deepStrictEqual(m.files.map((x) => x.path), ['mods/a.jar']);
  assert.ok(m.problems.some((p) => p.includes('evil.jar')));
  assert.ok(m.problems.some((p) => p.includes('escape')));
  assert.strictEqual(await detect.detect(f), 'mrpack');
});

test('mrpack -> nexuspack conversion keeps files and overrides with checksums', async () => {
  const f = tmp('conv.mrpack');
  await makeMrpack(f);
  const out = tmp('conv.nexuspack');
  const r = await nexuspack.fromMrpack(f, out);
  assert.strictEqual(r.manifest.loader.type, 'fabric');
  const info = await nexuspack.inspect(out);
  assert.deepStrictEqual(info.problems, []);
  assert.ok(info.integrity.ok.includes('overrides/config/test.json'));
  assert.ok(info.integrity.ok.includes('overrides/options.txt'));
  assert.strictEqual(await detect.detect(out), 'nexuspack');
});

test('nexuspack create from instance, then inspect and detect tampering', async () => {
  const inst = config.createInstance({ name: 'Pack Source', mcVersion: '1.21.11', loader: 'fabric', loaderVersion: '0.20.1' });
  const dir = config.instanceDir(inst.id);
  fs.mkdirSync(path.join(dir, 'config'), { recursive: true });
  fs.writeFileSync(path.join(dir, 'config', 'x.json'), '{"hello":true}');
  fs.mkdirSync(path.join(dir, 'mods'), { recursive: true });
  fs.writeFileSync(path.join(dir, 'mods', 'custom-local.jar'), crypto.randomBytes(64));
  const out = tmp('made.nexuspack');
  const r = await nexuspack.create(inst.id, { id: 'made-pack', name: 'Made', version: '2.0.0', author: 'tester', out, defaultMode: 'NORMAL' });
  assert.strictEqual(r.manifest.minecraft, '1.21.11');
  const info = await nexuspack.inspect(out);
  assert.deepStrictEqual(info.problems, []);
  assert.ok(info.integrity.ok.includes('overrides/config/x.json'));

  // Tamper: rebuild the zip with a modified override but the old checksums.
  const entries = [];
  await archive.forEachEntry(out, async (e, read) => { if (!e.fileName.endsWith('/')) entries.push({ name: e.fileName, data: await read() }); });
  const tampered = entries.map((e) => (e.name === 'overrides/config/x.json' ? { name: e.name, data: '{"hello":false}' } : e));
  const bad = tmp('tampered.nexuspack');
  await archive.createZip(bad, tampered);
  const info2 = await nexuspack.inspect(bad);
  assert.ok(info2.problems.some((p) => p.includes('Integrity')));
  await assert.rejects(nexuspack.install(bad), /Invalid NexusPack/);
});

test('nexuspack manifest validation', () => {
  const p = nexuspack.validateManifest({ format: 'nexuspack', formatVersion: 1, id: 'Bad Id', name: 'x', version: '1', minecraft: '1.21.11', loader: { type: 'forge' }, files: [{ path: '../x', kind: 'mod' }] });
  assert.ok(p.some((x) => x.includes('id')));
  assert.ok(p.some((x) => x.includes('loader')));
  assert.ok(p.some((x) => x.includes('Unsafe')));
});

test('settings clamp memory and mode', () => {
  const s = config.setSettings({ memoryMb: 10, lastMode: 'HACKER' });
  assert.strictEqual(s.memoryMb, 1024);
  assert.strictEqual(s.lastMode, 'NORMAL');
});

test('log4j XML events become plain lines, split across chunks', () => {
  const x = new launch.Log4jXml();
  const ev = '<log4j:Event logger="a" timestamp="1700000000000" level="INFO" thread="Render thread">\n<log4j:Message><![CDATA[Nexus Client starting]]></log4j:Message>\n</log4j:Event>\n';
  const a = x.push('plain line\n' + ev.slice(0, 50));
  const b = x.push(ev.slice(50));
  assert.ok(a.startsWith('plain line'));
  assert.match(b, /\[Render thread\/INFO\] Nexus Client starting/);
});

test('pending mod changes from the in-game manager are applied safely', () => {
  const pending = require('../src/core/pending');
  const game = tmp('pending-game');
  const mods = path.join(game, 'mods');
  fs.mkdirSync(path.join(game, 'nexus'), { recursive: true });
  fs.mkdirSync(mods, { recursive: true });
  for (const f of ['a.jar', 'b.jar.disabled', 'c.jar']) fs.writeFileSync(path.join(mods, f), 'x');
  fs.writeFileSync(path.join(game, 'nexus', 'pending-mods.json'), JSON.stringify({ format: 1, ops: [
    { op: 'disable', file: 'a.jar' }, { op: 'enable', file: 'b.jar.disabled' }, { op: 'remove', file: 'c.jar' },
    { op: 'remove', file: '../evil.jar' }, { op: 'disable', file: 'missing.jar' },
  ] }));
  const r = pending.apply(game);
  assert.strictEqual(r.applied, 3);
  assert.strictEqual(r.errors.length, 2);
  assert.ok(fs.existsSync(path.join(mods, 'a.jar.disabled')));
  assert.ok(fs.existsSync(path.join(mods, 'b.jar')));
  assert.ok(fs.existsSync(path.join(mods, '.nexus-removed', 'c.jar')));
  assert.ok(!fs.existsSync(path.join(game, 'nexus', 'pending-mods.json')));
});
