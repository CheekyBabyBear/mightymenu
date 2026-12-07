# Feature status

✅ verified in game · 🟡 compiled, in-game pass pending · 🗓 planned · ⛔ unsupported

Badges (shown in the Click GUI):
- **CLIENT**: cosmetic or information vanilla also exposes. Fine everywhere.
- **VISUAL**: shows hidden information (ESP, block search, freecam). Many servers forbid it.
- **MAY BREAK RULES**: changes gameplay. Blocked on multiplayer servers unless you run `/nexus server allow` there.

## Minecraft versions
| Version | Status | Notes |
|---|---|---|
| 1.21.11 (Fabric) | 🟡 | Default target. Jar contents unchanged by the 26.2 port |
| 26.2 (Fabric) | 🟡 | All modules and mixins ported; none are marked "Not available on 26.2". Checked in game (dev client): Nexus main menu, Click GUI in NEXUS mode, HUD, world rendering (Waypoint Beams), commands, Fullbright. The other modules compile and load but still need an in-game pass on 26.2 |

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
