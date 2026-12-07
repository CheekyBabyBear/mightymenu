#!/usr/bin/env node
'use strict';
/**
 * Headless launcher CLI (same core as the desktop app). Useful for testing and scripting.
 *   node src/cli.js versions
 *   node src/cli.js create <name> <mcVersion> [loader]
 *   node src/cli.js instances
 *   node src/cli.js offline <username>
 *   node src/cli.js launch <instanceId> <NORMAL|NEXUS>
 *   node src/cli.js inspect <pack>        (.mrpack / .nexuspack / DawnPack)
 *   node src/cli.js import <pack> [name]
 *   node src/cli.js convert <pack.mrpack> <out.nexuspack>
 *   node src/cli.js export <instanceId> <out.nexuspack> [id] [version]
 */
const config = require('./core/config');
const versions = require('./core/versions');
const auth = require('./core/auth');
const launcher = require('./core/launch');
const packs = require('./core/packs/detect');
const nexuspack = require('./core/packs/nexuspack');

const progress = (() => { let last = ''; return (p) => { const s = `${p.stage} ${p.total > 1 ? `${p.done}/${p.total}` : ''}`; if (s !== last && (p.done === p.total || p.done % 200 === 0)) { console.log(s); last = s; } }; })();

async function main() {
  const [cmd, ...a] = process.argv.slice(2);
  auth.load();
  switch (cmd) {
    case 'versions': { const m = await versions.getManifest(); console.log('latest', m.latest); console.log(m.versions.filter((v) => v.type === 'release').slice(0, 15).map((v) => v.id).join(' ')); break; }
    case 'create': console.log(config.createInstance({ name: a[0], mcVersion: a[1], loader: a[2] || 'fabric' })); break;
    case 'instances': for (const i of config.listInstances()) console.log(`${i.id}\t${i.mcVersion}\t${i.loader}\t${i.name}`); break;
    case 'offline': console.log(auth.addOffline(a[0])); break;
    case 'launch': {
      const account = auth.selectedFull();
      const child = await launcher.launch({ instanceId: a[0], mode: (a[1] || 'NORMAL').toUpperCase(), account, hooks: { progress, line: (t) => process.stdout.write(t), exit: ({ code }) => { console.log(`\n[cli] game exited ${code}`); process.exit(code || 0); } } });
      console.log(`[cli] started pid ${child.pid}`);
      break;
    }
    case 'inspect': console.log(JSON.stringify(await packs.inspect(a[0]), (k, v) => (k === 'icon' && v ? '<png>' : v), 2)); break;
    case 'import': { const r = await packs.install(a[0], { name: a[1], progress }); console.log('installed', r.instance.id, r.report || ''); break; }
    case 'convert': console.log((await nexuspack.fromMrpack(a[0], a[1])).file); break;
    case 'export': console.log(await nexuspack.create(a[0], { out: a[1], id: a[2], version: a[3] })); break;
    default: console.log(require('fs').readFileSync(__filename, 'utf8').split('\n').slice(2, 15).join('\n'));
  }
}
main().catch((e) => { console.error(`Error: ${e.message}`); process.exit(1); });
