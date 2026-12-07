# Nexus Client

A Minecraft client plus a Christmas-themed desktop launcher with **two modes**, picked in the launcher before you play:

* **NORMAL**: legit utilities: PvP HUD, keystrokes, CPS, armor/potion HUD, zoom, custom crosshair, fullbright, FPS optimizer, waypoints, profiles.
* **NEXUS**: everything in Normal plus gameplay-affecting modules (combat, movement, ESP, world finders). These only run in single-player or on servers you've marked as allowing them (`/nexus server allow`).

Feature ideas were taken from the module *concepts* of Meteor Client and Koi Client. No code or assets from either project are included.

## Build

Requirements: JDK 25+ to run the Gradle build (Loom 1.19.7 refuses older JVMs), Node 20+.

The client builds for two Minecraft versions from one source tree (see [docs/VERSIONS.md](docs/VERSIONS.md)):

| Target | Command | Output | Java |
|---|---|---|---|
| 1.21.11 (default) | `./gradlew build` | `nexus-client-<ver>+mc1.21.11.jar` | 21 |
| 26.2 | `./gradlew build -Pmc=26.2` | `nexus-client-<ver>+mc26.2.jar` | 25 |

```powershell
# 1. Client mod, both targets (one after the other; both jars land in build/libs)
cd client
./gradlew build
./gradlew build -Pmc=26.2

# 2. Bundle them into the launcher (it picks the jar whose name ends in +mc<version>.jar)
copy build\libs\nexus-client-*+mc1.21.11.jar ..\launcher\resources\mod\
copy build\libs\nexus-client-*+mc26.2.jar ..\launcher\resources\mod\

# 3. Launcher
cd ..\launcher
npm install
npm test                            # core unit tests
npm start                           # run the desktop app
npm run dist                        # Windows installer + portable exe in launcher/dist
```

Headless CLI (same core as the app): `node src/cli.js` lists the available commands.

## Use

1. **Accounts**: add an offline name in the launcher. For Microsoft (online-mode servers), let the launcher install **In-Game Account Switcher** and sign in from **Accounts** on the Nexus main menu. Signing in from the launcher itself also works if you have your own Mojang-approved Azure client ID (Settings). Switch, verify and remove accounts, and change your skin in the **Skin studio** (Microsoft accounts only).
2. **Versions**: create an instance (Fabric 1.21.11 or 26.2 bundles Nexus Client), manage Nexus Client versions (update, activate, roll back) and config backups. **Modpacks**: import a `.mrpack`, `.nexuspack` or DawnPack.
3. **Mods**: import, search Modrinth, enable per mode, check dependencies and conflicts, verified updates, mod profiles.
4. **Home**: pick **NORMAL** or **NEXUS** (remembered, each with its own instance, memory and mod list), then **LAUNCH**. The launcher installs Minecraft, the loader, the correct Java and Fabric API, verifying every file by hash. In NEXUS it can offer to install Baritone (verified GitHub release) when one exists for your version.
5. In game: **Right Shift** opens the ClickGUI (search, categories, favourites, settings, keybinds, colour picker, profiles, theme, HUD editor). **C** zooms. Mode and accounts are set in the launcher only.

Launcher pages: Home, Accounts, Versions, Mods, Modpacks, Launch options (RAM, Java, JVM/game args, resolution, game folder), Performance, News, Settings. Optional Discord Rich Presence needs your own Discord application ID in Settings.

Commands: `/nexus toggle|list|profile|server|panic`, `/friend add|remove|list`, `/waypoint add|remove|list`.

Docs: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) · [docs/NEXUSPACK.md](docs/NEXUSPACK.md) · [docs/DAWNPACK.md](docs/DAWNPACK.md) · [CHECKLIST.md](CHECKLIST.md)

## Status

See [docs/ROADMAP.md](docs/ROADMAP.md) and [docs/FEATURES.md](docs/FEATURES.md) for what works,
what still needs an in-game pass and what is planned.
