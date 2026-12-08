# Nexus Client roadmap

Targets: Fabric, Minecraft 1.20 to 26.3 (see VERSIONS.md). Status legend: ✅ done · 🟡 built and compiled, needs an in-game pass · 🗓 planned · ⛔ not supported.

## Milestone 1: Winter Update (this branch)
- ✅ Dual-mode core: NORMAL and NEXUS keep separate modules, configs, keybinds, HUD layouts, GUI window position and profiles (`nexus/normal/…`, `nexus/nexus/…`).
- ✅ Module framework: bool, number, mode (dropdown), multi-select, text, colour (HSV + alpha) and key settings; dependencies; favourites; recents; compatibility badges and notes; per-module cost profiler.
- ✅ Christmas interface: winter backdrop, aurora, snowfall, frosted glass, red/emerald/gold palette, three animation levels, themes (Christmas, Frost, Candy Cane, Classic, Custom).
- 🟡 Nexus main menu (replaces the title screen, can be turned off) showing the mode chosen in the launcher; winter backgrounds on every menu screen and rounded Nexus-style buttons (both toggleable in settings).
- 🟡 Click GUI (Right Shift): search, categories, recents, favourites, tools page, profiles with presets and share codes, draggable and resizable window.
- 🟡 Performance engine: Dynamic FPS, Entity Culling, Particle Limiter, Adaptive Quality. Dashboard with avg/1%/0.1% lows, frame-time graph, memory, allocation rate, CPU, GPU name, entities, chunks, render distance.
- 🟡 Mod manager: list, search, categories, details, dependency/incompatibility checks, import jar, enable/disable/remove (applied by the launcher on next start), Modrinth update check and verified install, mod profiles, config backups (daily automatic) and restore.
- 🟡 Baritone integration (optional, not bundled): control panel and Auto Mine/Farm/Explore/Build, Path Display.
- 🟡 Accounts (launcher only): Microsoft OAuth, multiple accounts, switching, status/verify, removal, tokens encrypted with the OS key store (DPAPI on Windows); offline names for singleplayer and offline-mode servers. Skin studio with local skin library.
- 🟡 Nexus Launcher v0.2: Christmas dashboard, mode selector with per-mode instance/memory/JVM args/mod lists, version manager, Nexus Client updates with history and rollback, config backup/restore, mod manager (Modrinth search, verified updates, dependency/conflict checks, profiles), launch options, performance dashboard, news manifest, settings (en/es/de), readable errors with Open logs, cancel/resume downloads, Windows installer.
- 🟡 Baritone install from the launcher: only from official cabaletta/baritone GitHub releases that name your Minecraft version, verified by the SHA-256 GitHub publishes. If no build exists for 1.21.11 the launcher says so instead of guessing.
- 🗓 Discord Rich Presence works once you add a Discord application ID in Settings (none ships with the launcher).
- 🟡 ~30 NEXUS modules across Combat, Movement, Player, Render, World, Automation and Misc (see FEATURES.md).
- ⬜ First full Gradle build and in-game test pass on a real PC (needs the Remote Control run).

## Milestone 2: polish
- 🗓 Nametags (health/distance) with a proper world-space text renderer.
- 🗓 Schematic preview, structure finder (seed-free heuristics only), world map.
- 🗓 Keybind profiles separate from module profiles.
- 🗓 Per-version config folders once a second Minecraft target exists.
- 🗓 Item Physics and Motion Blur (need custom item renderer / post shader; not faked).
- 🗓 Cosmetics (needs a server; nothing is sent anywhere today).

## Milestone 3: versions
- 🟡 Version adapter: one jar per version line from 1.20.1 to 26.3, all building with `gradlew buildAll`; no module unsupported anywhere. 26.2 checked in game (menu, Click GUI, HUD, world rendering), 26.3 reaches the main menu; the rest need an in-game pass.
- 🗓 Later 26.x releases: add `client/versions/<mc>.properties` (+ `.renames` and overlay files for API drift).
- ⛔ Forge: not planned. NeoForge launching is supported by the launcher, the mod is Fabric only.

## Rules the project follows
- No button does nothing; anything not built is labelled *planned* in the UI and here.
- Gameplay-changing modules are `MAY BREAK RULES` and only run in singleplayer or on servers you allowed with `/nexus server allow`.
- No account theft, token export, credential extraction, payloads or anti-cheat/auth bypasses. Offline names do not work on online-mode servers, by design.
- Performance claims are measured on the dashboard, never invented.
