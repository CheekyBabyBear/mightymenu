# Feature status

✅ verified in game · 🟡 compiled, in-game pass pending · 🗓 planned · ⛔ unsupported

Badges (shown in the Click GUI):
- **CLIENT**: cosmetic or information vanilla also exposes. Fine everywhere.
- **VISUAL**: shows hidden information (ESP, block search, freecam). Many servers forbid it.
- **MAY BREAK RULES**: changes gameplay. Blocked on multiplayer servers unless you run `/nexus server allow` there.

## NORMAL mode (also available in NEXUS with separate settings)
| Module | Status | Badge |
|---|---|---|
| FPS, Ping, Coordinates, Clock, CPS, Keystrokes, Armor HUD, Potion HUD, Waypoints, Module List, Custom Text (placeholders) | 🟡 | CLIENT |
| Zoom, Freelook (hold Left Alt), Fullbright, Custom Crosshair, Custom Scoreboard, Better Tab List (numeric ping) | 🟡 | CLIENT |
| Toggle Sprint, Toggle Sneak, Inventory Profiles (3 saved layouts) | 🟡 | CLIENT |
| Dynamic FPS, Entity Culling, Particle Limiter, Adaptive Quality | 🟡 | CLIENT |
| Screenshot Manager, HUD Editor, Performance dashboard, Mod Manager, Accounts | 🟡 | n/a |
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
| Mode switch without corrupting the other mode | 🟡 | Saves current tree, loads the other |
| Profiles: save/load/delete, per-server binding, export/import file, share codes, presets, autosave, daily backups | 🟡 | |
| Keybind profiles | 🗓 | Keybinds are stored inside profiles today |
| Per-version configs | 🗓 | One MC target so far |
| Mod manager live module swap | ✅ | Modules toggle instantly |
| Mod jar enable/disable/remove/import/update | 🟡 | Queued; launcher applies before the next start (classes are never unloaded at runtime) |
| Main menu: launch, version selector | ⛔ in game | The Nexus Launcher handles versions and launching; the in-game menu shows the running version |
| Cosmetics | 🗓 | Labelled planned on the main menu |
| Accounts: offline names | 🟡 | Singleplayer, LAN, offline-mode servers only |
| Accounts: Microsoft | ✅ launcher | Device-code sign-in, encrypted on disk, never sent anywhere but Microsoft/Mojang |
