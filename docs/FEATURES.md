# Feature status

✅ verified in game · 🟡 compiled, in-game pass pending · 🗓 planned · ⛔ unsupported

Badges (shown in the Click GUI):
- **CLIENT**: cosmetic or information vanilla also exposes. Fine everywhere.
- **VISUAL**: shows hidden information (ESP, block search, freecam). Many servers forbid it.
- **MAY BREAK RULES**: changes gameplay. Blocked on multiplayer servers unless you run `/nexus server allow` there.

## Minecraft versions
One shared core plus a small adapter per version (see VERSIONS.md). Every target builds; no module or
mixin is marked "Not available" on any version. Differences that remain are listed per version.

| Jar target | Runs on | Java | In-game check | Differences from 1.21.11 |
|---|---|---|---|---|
| 26.3 | 26.3 | 25 | 🟡 main menu loads (dev client) | Keys are SDL scancodes, so keybinds start fresh; Mod Manager's Import button says the file picker is unavailable (26.3 no longer ships TinyFD); arm swings from Auto Clicker/Triggerbot/Anti AFK are client-side like vanilla's |
| 26.2 | 26.2 | 25 | 🟡 main menu, Click GUI (NEXUS), HUD, Waypoint Beams, commands, Fullbright (dev client) | none |
| 26.1.2 | 26.1, 26.1.1, 26.1.2 | 25 | 🟡 builds | none |
| 1.21.11 | 1.21.11 | 21 | 🟡 | reference version |
| 1.21.10 | 1.21.9, 1.21.10 | 21 | 🟡 builds | World lines (ESP, tracers, waypoints...) use the default line width; the Width settings have no effect |
| 1.21.8 | 1.21.6 to 1.21.8 | 21 | 🟡 builds | as 1.21.10 |
| 1.21.5 | 1.21.5 | 21 | 🟡 builds | as 1.21.10 |
| 1.21.4 | 1.21.4 | 21 | 🟡 builds | as 1.21.10 |
| 1.21.1 | 1.21, 1.21.1 | 21 | 🟡 builds | as 1.21.10 |
| 1.20.6 | 1.20.5, 1.20.6 | 21 | 🟡 builds | as 1.21.10 |
| 1.20.4 | 1.20.3, 1.20.4 | 17 | 🟡 builds | as 1.21.10; winter background replaces the dirt menu background, scrolling lists keep the vanilla one |
| 1.20.1 | 1.20, 1.20.1 | 17 | 🟡 builds | as 1.20.4 |

Unsupported modules per version: none. The marker exists (versions/<mc>.support.json) for any future
module that cannot work on a version; the Click GUI then shows "Not available on <version>".

## NORMAL mode (also available in NEXUS with separate settings)
| Module | Status | Badge |
|---|---|---|
| FPS, Ping, Coordinates, Clock, CPS, Keystrokes, Armor HUD, Potion HUD, Waypoints, Module List, Custom Text (placeholders) | 🟡 | CLIENT |
| Zoom, Freelook (hold Left Alt), Fullbright, Custom Crosshair, Custom Scoreboard, Better Tab List (numeric ping) | 🟡 | CLIENT |
| Toggle Sprint, Toggle Sneak, Inventory Profiles (3 saved layouts) | 🟡 | CLIENT |
| Dynamic FPS, Entity Culling, Particle Limiter, Adaptive Quality | 🟡 | CLIENT |
| Screenshot Manager, HUD Editor, Performance dashboard, Mod Manager | 🟡 | n/a |
| Winter menu backgrounds, Nexus button style | 🟡 | CLIENT |
| Item Physics, Motion Blur | 🗓 | |

## NEXUS mode
| Category | Module | Status | Badge |
|---|---|---|---|
| Combat | Triggerbot, Auto Clicker, Auto Totem, Aim Assist | 🟡 | MAY BREAK RULES |
| Combat | Target HUD | 🟡 | VISUAL |
| Combat | Combat HUD (reach, crit, cooldown, totems, armor), Hitboxes | 🟡 | CLIENT |
| Movement | Fly, Speed, Spider, Step, Long Jump, No Slow, Water Walk, Safe Walk, Omni Sprint | 🟡 | MAY BREAK RULES |
| Player | Auto Eat, Auto Tool, Chest Stealer, Inventory Cleaner, Fast Place, Fast Break, Anti AFK | 🟡 | MAY BREAK RULES |
| Player | Auto Reconnect | 🟡 | CLIENT |
| Render | ESP, Storage ESP, Tracers, Block Search, Freecam | 🟡 | MAY BREAK RULES (visual) |
| Render | Nametags | 🗓 | |
| World | Storage Finder, Spawner Notifier, Activity Radar | 🟡 | MAY BREAK RULES |
| World | World Info, Light Overlay, Waypoint Beams | 🟡 | CLIENT |
| World | Structure finder, Schematic viewer, World map | 🗓 | |
| Automation | Auto Mine, Auto Farm, Auto Explore, Auto Build, Path Display (need Baritone installed) | 🟡 | MAY BREAK RULES |
| Misc | Network Info (packets/s, est. TPS), Entity Info, Module Debugger | 🟡 | CLIENT |
| Misc | Panic (turns everything off) | 🟡 | CLIENT |
| Misc | Custom commands | ✅ `/nexus`, `/friend`, `/waypoint` | |

## Systems
| System | Status | Notes |
|---|---|---|
| Mode choice | 🟡 launcher | Picked on the launcher home page; each mode keeps its own configs, instance, memory and mod list |
| Profiles: save/load/delete, per-server binding, export/import file, share codes, presets, autosave, daily backups | 🟡 | |
| Keybind profiles | 🗓 | Keybinds are stored inside profiles today |
| Per-version configs | 🗓 | One MC target so far |
| Mod manager live module swap | ✅ | Modules toggle instantly |
| Mod jar enable/disable/remove/import/update | 🟡 | Queued; launcher applies before the next start (classes are never unloaded at runtime) |
| Main menu: launch, version selector | ⛔ in game | The Nexus Launcher handles versions and launching; the in-game menu shows the running version |
| Cosmetics | 🗓 | Labelled planned on the main menu |
| Accounts: offline names | 🟡 launcher | Singleplayer, LAN, offline-mode servers only |
| Accounts: Microsoft (in game) | 🟡 | Through In-Game Account Switcher, which the launcher offers to install from Modrinth (SHA-512 verified) for Fabric/Quilt; Accounts entry on the Nexus main menu when it's present |
| Accounts: Microsoft (launcher) | 🟡 launcher | Optional; needs your own Mojang-approved Azure client ID. OAuth device code (no passwords), tokens encrypted with the OS key store |
| Skin studio | 🟡 launcher | Upload/reset through the official Minecraft Services API; Microsoft accounts only |
| Baritone install | 🟡 launcher | Offered on NEXUS launch; verified GitHub release only, honest error if none exists for the version |
| Discord Rich Presence | 🗓 launcher | Built; needs your own Discord application ID in Settings |

## Launcher (v0.2)
| Feature | Status | Notes |
|---|---|---|
| Home dashboard (account, versions, changelog, news, update status, Launch, mode selector) | 🟡 | |
| Version manager, Fabric loader/API, compatibility warnings | 🟡 | |
| Mod manager: import, remove, per-mode enable, search, deps, conflicts, verified updates, profiles | 🟡 | Modrinth downloads must match the published SHA-512 |
| Nexus Client updates, history, rollback; config backups (never saves) | 🟡 | Update feed URL in Settings |
| Launch options: RAM (capped to what the PC can spare), Java, JVM/game args, resolution, fullscreen, game folder | 🟡 | |
| Performance dashboard: CPU, GPU, RAM, disk, Java, process, recommendations | 🟡 | |
| News/changelog from a JSON manifest (online, cached, bundled) | 🟡 | |
| Downloads: progress, cancel, resume, hash verification | 🟡 | |
| Readable errors with Open logs | 🟡 | |
| Modpack import: pick the Minecraft version (and loader) yourself when the pack doesn't declare it | 🟡 | Suggests a version from the pack's file names; a declared version always wins |
| Windows installer (NSIS) and portable exe | 🟡 | `npm run dist` |
