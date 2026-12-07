# Nexus Client: feature checklist

Legend: ✅ done and verified · 🟡 implemented, needs an in-world/manual pass · ⬜ not started · ⛔ blocked

Last updated: 2026-12-04 (stage 1: architecture + first working build)

## Verified end-to-end
- ✅ Launcher installs 1.21.11 + Fabric 0.20.1 + Java 21 + Fabric API + Nexus mod, then launches. The game log shows `Nexus Client starting in NEXUS edition`, 49 mods loaded, no mixin errors.
- ✅ Dev client (`gradlew runClient`) boots to the title screen with all 7 mixins applied.
- ✅ 14 launcher unit tests pass (zip-slip, hash checks, mrpack parse, NexusPack create/inspect/tamper, args, rules, merge, log parsing).
- ✅ A real-world `.mrpack` (Unstable Story Mode 1.5) parses with 0 problems.
- ✅ Every launcher page renders (screenshots taken with the capture harness, `NEXUS_CAPTURE_DIR`).

## 1. Minecraft support
- ✅ 1.21.11 client mod (Mojang mappings, Loom 1.19.7, Gradle 9.9.1)
- ✅ Launcher: any vanilla version from Mojang's manifest, snapshots optional
- ✅ Fabric / Quilt (meta APIs), 🟡 NeoForge (runs its official installer, not yet tested)
- ✅ Java per version (Mojang runtime → fallback Eclipse Temurin, SHA-256 verified)
- ⬜ Nexus mod build for 26.2 / 26.3 (Loom already caches 26.2; needs a second Gradle target and API fixes)
- ⬜ Forge (intentionally unsupported for now)

## 2. Editions
- ✅ Two launcher tiles (NORMAL / NEXUS), passed via `-Dnexus.mode` and a marker file
- ✅ Separate config trees, profile edition tagging, NEXUS-only categories hidden in NORMAL
- ✅ In-game edition switch (ClickGUI tiles + `/nexus edition`)
- ✅ Server-rule enforcement for restricted modules (`/nexus server allow|deny|status`)

### NORMAL modules (🟡 = compiled and loaded, in-world pass pending)
- 🟡 FPS · Ping · Coordinates (+nether coords) · Clock · CPS · Keystrokes · Armor HUD · Potion HUD · Waypoints HUD · Module List
- 🟡 Zoom (hold C, scroll to adjust, smooth/cinematic) · Fullbright (gamma / night vision) · Custom Crosshair · Toggle Sprint
- 🟡 Optimizer (unfocused FPS cap, minimal particles, entity shadows)
- ✅ Friends, Waypoints, Notifications, Profiles, keybinds
- ⬜ Freelook · Swing animations · Cosmetics/capes · Discord RPC · Sodium integration · entity/particle culling

### NEXUS modules
- 🟡 Combat: Triggerbot · Auto Clicker · Auto Totem
- 🟡 Movement: Fly (abilities/velocity) · Speed · Spider · Step
- 🟡 Render: ESP (glow outline, per-type colours, friend colour)
- 🟡 World: Storage Finder · Spawner Notifier · Activity Radar (+mini radar)
- 🟡 Misc: Panic
- ⬜ Aim Assist · Criticals · Target HUD · Hitbox display · No Slow · Jesus · Freecam
- ⬜ Storage/Block ESP boxes · Chams · Tracers · Nametags (need world-render hooks)
- ⬜ Base Hunter · Cave Finder · Light Finder · Chunk Inspector · Suspicious chunks · Media Finder
- ⬜ Auto Armor · Inventory manager · Fast Place · Fast Break · Custom commands/macros

## 3–4. GUI / HUD
- 🟡 ClickGUI: sidebar categories, search, favourites, expandable settings, sliders, modes, HSV+alpha colour picker, keybind editor, profiles page, theme page, animated toggles
- 🟡 HUD editor: drag, snap to edges/centre, scroll to resize, right-click toggle
- 🟡 Nexus title screen (animated layered aurora sky + edition badge)
- ⬜ Real blur / shader "liquid glass" (currently layered translucent panels)
- ⬜ Custom block outlines · companions · emotes · footprints · trails · pets

## 5. Modpacks
- ✅ MRPack: index parsing, loader detection, host allow-list, sha1/sha512 downloads, overrides + client-overrides, verification, rollback on failure
- ✅ NexusPack: spec (docs/NEXUSPACK.md), creator (Modrinth hash lookup → reference, else embed), importer, exporter, SHA-256 integrity, mrpack → nexuspack converter
- ⛔ DawnPack: no public spec exists. Content sniffing plus a provisional `dawnpack.json` importer are in place; **a sample file is needed**
- ⬜ CurseForge zip import (needs an API key)

## 6. Launcher
- ✅ Pages: Home, Play, Versions, Modpacks (import, plus per-pack "Export .nexuspack"), Mods (Modrinth search/install, enable/disable/remove), Settings, Account
- ✅ Offline accounts · 🟡 Microsoft device-code login (full chain implemented; needs a Mojang-approved Azure client ID to test)
- ✅ Launch progress, live game log, crash report capture, RAM slider, Java override, JVM args
- 🟡 Update checker (JSON feed with sha512); automatic install not wired to an actual release feed yet
- 🟡 Windows packaging (electron-builder NSIS + portable)

## 7. Configuration
- ✅ Profiles, module settings, HUD layout, keybinds, theme, per-server profile binding, import/export, separate per edition

## Known gaps / next stages
1. In-world test pass of every module and screen (needs a world; Fly/Speed/etc. tuning).
2. World-render hooks (boxes, tracers, chams, nametags) for 1.21.11's new render pipeline.
3. Remaining Koi/Meteor-inspired modules listed above.
4. 26.2 / 26.3 mod targets.
