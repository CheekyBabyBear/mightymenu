# DawnPack support

There is no public specification for a format called "DawnPack". Rather than guess, the
importer **detects** the archive's actual contents:

| Archive contains | Handled as |
|---|---|
| `nexuspack.json` | NexusPack |
| `modrinth.index.json` | Modrinth pack (many "packs" are renamed `.mrpack` files) |
| `dawnpack.json` | Provisional DawnPack layout (below) |
| `manifest.json` | CurseForge pack: reported as unsupported (needs an API key) |

Provisional `dawnpack.json`:

```json
{
  "name": "Pack", "version": "1.0", "author": "", "description": "",
  "minecraft": "1.21.11",
  "loader": { "type": "fabric", "version": "0.20.1" },
  "mods": [{ "file": "x.jar", "url": "https://cdn.modrinth.com/...", "sha512": "...", "size": 1 }],
  "dependencies": [{ "id": "fabric-api" }]
}
```

with `overrides/` copied into the instance. **If you have a real DawnPack file, send a sample** and
`launcher/src/core/packs/dawnpack.js` will be adapted to its exact layout.
