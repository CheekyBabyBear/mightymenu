# Architecture

```
NexusClient/
├─ client/                       Fabric mod (Java 21, official Mojang names)
│  └─ src/main/java/dev/nexus/client/
│     ├─ NexusClient.java        entrypoint: edition detection, events, keybinds
│     ├─ NexusPreLaunch.java     applies a queued config-backup restore before the game loads
│     ├─ core/                   Edition, EditionDetector, ServerPolicy, Notifications, Friends, Waypoints, ClientSettings
│     ├─ module/                 Module, Category, Compat, ModuleManager, ModuleProfiler, setting/, hud/HudModule
│     ├─ modules/normal/         NORMAL-edition modules (also available in NEXUS)
│     ├─ modules/nexus/          NEXUS-only modules: combat/, movement/, player/, render/, world/, misc/, automation/
│     ├─ gui/                    NexusMainMenu, ClickGuiScreen, NexusScreen base + Performance, ModManager,
│     │                          Baritone, Screenshot, Info, HudEditor screens; Theme, Snowfall
│     ├─ performance/            PerfMonitor (frame ring, lows, CPU/GPU/memory), InputActivity, PerformanceMods
│     ├─ modmanager/             ModManager (scan, checks, queue, import, profiles), ModUpdates (Modrinth, SHA-1)
│     ├─ baritone/               BaritoneBridge (reflection; Baritone is optional)
│     ├─ config/                 ConfigManager (profiles, server binding, export/import, share codes), Presets, BackupManager
│     ├─ render/                 WorldRender (lines/boxes in world space)
│     ├─ command/                /nexus, /friend, /waypoint client commands
│     ├─ mixin/                  small, targeted mixins (camera, input, culling, particles, tab list, menu backgrounds, buttons...)
│     └─ util/                   Render (glass UI primitives), Inventories, ChunkScanner, ClickTracker, Keys, Worlds
└─ launcher/                     Electron desktop launcher (Node 24)
   └─ src/
      ├─ core/                   framework-free, unit-tested, also used by the CLI
      │  ├─ paths, logger, http (hash-verified downloads), archive (safe zip)
      │  ├─ versions (Mojang manifest, inheritsFrom merge, libraries, natives, assets)
      │  ├─ loaders (Fabric / Quilt meta, NeoForge installer)
      │  ├─ java (Mojang runtime manifest: right JDK per version)
      │  ├─ auth (MSA device code → XBL → XSTS → Minecraft; offline)
      │  ├─ launch (argument builder, mode flag, per-mode mods, disk/conflict checks, log + crash capture)
      │  ├─ config (settings, per-mode settings, instances), modrinth, updater
      │  ├─ mods (metadata, deps/conflicts, per-mode enable, profiles, verified updates)
      │  ├─ clientUpdates (Nexus Client versions, rollback, config backups)
      │  ├─ skins, baritone, news, system, discord, errors
      │  └─ packs/ (mrpack, nexuspack, dawnpack, detect)
      ├─ main/                   Electron main process, IPC (validated), preload (contextIsolation + sandbox)
      ├─ renderer/               UI (no framework, strict CSP)
      └─ cli.js                  headless front-end to the same core
```

## Editions

* The launcher's home page has two mode cards, **NORMAL** and **NEXUS**; the last one is remembered. The choice is passed to the
  game as `-Dnexus.mode=<EDITION>` and written to `<instance>/nexus/launch-mode.txt`.
* `Category` declares which editions can see it. NEXUS-only categories (Combat, Movement,
  Render, World, Player, Misc) are never listed, toggled, keybound or loaded in NORMAL.
* Config trees are separate: `nexus/normal/…` and `nexus/nexus/…`. A profile tagged with one
  edition is refused by the other.
* The mode is chosen only in the launcher. Each mode also has its own launcher settings (instance,
  memory, JVM args) and its own enabled-mod list, applied by renaming jars right before launch, so
  switching never touches the other mode's files. Baritone starts disabled in NORMAL.

## Server rules

Modules constructed with `restricted = true` (gameplay-affecting) only run in single-player or
on servers the player marked with `/nexus server allow`. On any other server they are refused
and auto-disabled every tick (`ModuleManager.tick`). Render/info modules aren't restricted.

## Version support

`client/gradle.properties` pins one Minecraft target. Mojang names are used because 26.x is
unobfuscated and uses the same names, so porting a target means changing the properties
(`minecraft_version`, `fabric_api_version`) and fixing any API drift. The launcher picks the
jar whose name ends in `+mc<version>.jar` from `resources/mod/`, so several targets can ship side
by side. Instances on versions without a matching jar launch without Nexus Client.

## Mod jar changes

Classes can't be unloaded safely from a running JVM, so the mod manager never does. Enabling,
disabling, removing, importing or updating a jar writes `nexus/pending-mods.json`; the launcher
(`launcher/src/core/pending.js`) applies it before the next launch and the UI marks those rows
"restart required". Module toggles are live.

## Accounts

Accounts live only in the launcher. Microsoft sign-in uses the OAuth device-code flow, so the
launcher never sees a password; tokens are encrypted with Electron safeStorage (DPAPI on Windows)
and only sent to Microsoft/Mojang. Offline names have no Mojang session, so online-mode servers
reject them; Nexus does not try to change that. The game receives the session through the normal
launch arguments and stores nothing.

See also [ROADMAP.md](ROADMAP.md) and [FEATURES.md](FEATURES.md).
