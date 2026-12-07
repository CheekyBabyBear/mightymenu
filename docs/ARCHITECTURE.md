# Architecture

```
NexusClient/
├─ client/                       Fabric mod (Java 21, official Mojang names)
│  └─ src/main/java/dev/nexus/client/
│     ├─ NexusClient.java        entrypoint: edition detection, events, keybinds
│     ├─ core/                   Edition, EditionDetector, ServerPolicy, Notifications, Friends, Waypoints, ClientSettings
│     ├─ module/                 Module, Category, ModuleManager, settings/, hud/HudModule
│     ├─ modules/normal/         NORMAL-edition modules (also available in NEXUS)
│     ├─ modules/nexus/          NEXUS-only modules (combat, movement, render, world, misc)
│     ├─ gui/                    ClickGuiScreen, HudEditorScreen, EditionScreen, TitleOverlay
│     ├─ config/                 ConfigManager (per-edition profiles, per-server binding, import/export)
│     ├─ command/                /nexus, /friend, /waypoint client commands
│     ├─ mixin/                  minimal mixins (FOV, glow, lightmap, mouse, FPS limiter, title screen)
│     └─ util/                   Render (glass UI primitives), ChunkScanner, ClickTracker, Keys, Worlds
└─ launcher/                     Electron desktop launcher (Node 24)
   └─ src/
      ├─ core/                   framework-free, unit-tested, also used by the CLI
      │  ├─ paths, logger, http (hash-verified downloads), archive (safe zip)
      │  ├─ versions (Mojang manifest, inheritsFrom merge, libraries, natives, assets)
      │  ├─ loaders (Fabric / Quilt meta, NeoForge installer)
      │  ├─ java (Mojang runtime manifest: right JDK per version)
      │  ├─ auth (MSA device code → XBL → XSTS → Minecraft; offline)
      │  ├─ launch (argument builder, edition flag, log + crash capture)
      │  ├─ config (settings, instances), modrinth, updater
      │  └─ packs/ (mrpack, nexuspack, dawnpack, detect)
      ├─ main/                   Electron main process, IPC (validated), preload (contextIsolation + sandbox)
      ├─ renderer/               UI (no framework, strict CSP)
      └─ cli.js                  headless front-end to the same core
```

## Editions

* The launcher's Play page has two tiles, **NORMAL** and **NEXUS**. The choice is passed to the
  game as `-Dnexus.mode=<EDITION>` and written to `<instance>/nexus/launch-mode.txt`.
* `Category` declares which editions can see it. NEXUS-only categories (Combat, Movement,
  Render, World, Player, Misc) are never listed, toggled, keybound or loaded in NORMAL.
* Config trees are separate: `nexus/normal/…` and `nexus/nexus/…`. A profile tagged with one
  edition is refused by the other.
* In-game edition switching (ClickGUI → Switch edition, or `/nexus edition`) saves the current
  edition's profile, disables modules the new edition can't see and loads the other tree.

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
