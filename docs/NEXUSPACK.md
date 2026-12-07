# NexusPack format (`.nexuspack`), version 1

A NexusPack is a ZIP archive:

| Entry | Required | Purpose |
|---|---|---|
| `nexuspack.json` | yes | Manifest (below) |
| `checksums.json` | yes | `{ "<entry name>": "<sha256 hex>" }` for every other entry, plus `nexuspack.json` |
| `icon.png` | no | Pack icon |
| `screenshots/*.png` | no | Screenshots listed in `manifest.screenshots` |
| `overrides/**` | no | Files copied into the instance as-is (configs, Nexus profiles, embedded jars) |

## Manifest

```json
{
  "format": "nexuspack",
  "formatVersion": 1,
  "id": "my-pack",                       // [a-z0-9][a-z0-9._-]{0,63}
  "name": "My Pack",
  "version": "1.0.0",
  "author": "you",
  "description": "What it is",
  "minecraft": "1.21.11",
  "loader": { "type": "fabric", "version": "0.20.1" },   // vanilla | fabric | quilt | neoforge
  "nexus": { "defaultMode": "NORMAL", "bundleClient": true },  // defaultMode: NORMAL | NEXUS | null
  "files": [
    {
      "path": "mods/sodium.jar",
      "kind": "mod",                     // mod | resourcepack | shaderpack | config | other
      "sha512": "...", "sha1": "...", "size": 123456,
      "downloads": ["https://cdn.modrinth.com/..."],
      "env": { "client": "required" }   // optional; "unsupported" files are skipped
    }
  ],
  "dependencies": [{ "id": "fabric-api", "version": "*" }],
  "icon": "icon.png",
  "screenshots": ["screenshots/1.png"],
  "created": "2026-12-04T00:00:00Z",
  "generator": "nexus-launcher/0.1.0"
}
```

## Rules enforced by the importer

* Every path goes through `safeJoin`: no absolute paths, drive letters, `..` segments or NUL bytes.
* Downloads must be `https` and come from an allow-listed host (Modrinth CDN, GitHub, GitLab, CurseForge CDN, Fabric maven).
* Each downloaded file is verified against `sha512` (or `sha1`), and a mismatch aborts the install.
* Each embedded entry must match its `checksums.json` SHA-256. Unlisted or mismatched entries make the pack invalid.
* ZIP limits: 100k entries, 2 GiB per entry, 8 GiB total, and no symlinks.
* Nothing in a pack is ever executed.

## Creating packs

Selecting a modpack on the launcher's Modpacks page and pressing Export (or `node src/cli.js export <instance> <out>`) walks the chosen
folders of an instance, asks Modrinth (`POST /v2/version_files`, sha512) which files it can
reference by URL, and embeds the rest under `overrides/`. The bundled `nexus-client-*.jar` is
skipped because the launcher installs it itself.

`.mrpack` files convert losslessly: index files become `files[]` and `overrides/` plus
`client-overrides/` become `overrides/`.
