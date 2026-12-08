# Minecraft versions

The client mod builds for every Minecraft line from 1.20 to 26.3 from one source tree: a shared core
written against 1.21.11, plus a thin adapter per version. Pick a target with `-Pmc=<target>`; without
it Gradle builds 1.21.11. `gradlew buildAll` builds every target listed in `client/versions/targets.txt`
(or `-Ptargets=26.2,1.20.1` for a subset); each jar lands in `client/build/libs` as
`nexus-client-<ver>+mc<target>.jar`. Gradle itself needs JDK 25+.

| Target | Also runs on | Fabric Loader | Fabric API | Loom plugin | Java |
|---|---|---|---|---|---|
| 26.3 | | 0.20.1 | 0.169.0+26.3 | `net.fabricmc.fabric-loom` 1.19.7 (no remapping) | 25 |
| 26.2 | | 0.20.1 | 0.161.1+26.2 | `net.fabricmc.fabric-loom` 1.19.7 | 25 |
| 26.1.2 | 26.1, 26.1.1 | 0.20.1 | 0.155.4+26.1.2 | `net.fabricmc.fabric-loom` 1.19.7 | 25 |
| 1.21.11 | | 0.20.1 | 0.141.7+1.21.11 | `fabric-loom` 1.19.7, official Mojang mappings | 21 |
| 1.21.10 | 1.21.9 | 0.20.1 | 0.138.4+1.21.10 | `fabric-loom` 1.19.7 | 21 |
| 1.21.8 | 1.21.6, 1.21.7 | 0.20.1 | 0.136.1+1.21.8 | `fabric-loom` 1.19.7 | 21 |
| 1.21.5 | | 0.20.1 | 0.128.2+1.21.5 | `fabric-loom` 1.19.7 | 21 |
| 1.21.4 | | 0.20.1 | 0.119.4+1.21.4 | `fabric-loom` 1.19.7 | 21 |
| 1.21.1 | 1.21 | 0.20.1 | 0.116.19+1.21.1 | `fabric-loom` 1.19.7 | 21 |
| 1.20.6 | 1.20.5 | 0.20.1 | 0.100.8+1.20.6 | `fabric-loom` 1.19.7 | 21 |
| 1.20.4 | 1.20.3 | 0.20.1 | 0.97.3+1.20.4 | `fabric-loom` 1.19.7 | 17 |
| 1.20.1 | 1.20 | 0.20.1 | 0.92.13+1.20.1 | `fabric-loom` 1.19.7 | 17 |

1.21.2 and 1.21.3 (short-lived releases) and 1.20.2 have no target and are not in the launcher's
supported list; adding them follows "Adding a version" below.
The launcher maps the "also runs on" versions to their target jar (`modTargetFor` in
`launcher/src/core/launch.js`); each jar's `fabric.mod.json` declares the same range.

## How a target is put together

`client/versions/<target>.properties`:

| Key | Meaning |
|---|---|
| `minecraft_version`, `loader_version`, `fabric_api_version` | what to build against |
| `remap` | `true` for obfuscated releases (1.21.11 and older), `false` for 26.x |
| `java_version`, `loader_min`, `minecraft_range` | written into `fabric.mod.json` / `nexus.mixins.json` |
| `aw_namespace` | access widener header (`named` or `official`) |
| `overlays` | overlay folders, first listed wins |
| `renames` | rename lists applied to the common code, in order |
| `extra_mixins` | mixins that exist only in this target's overlays |

Sources for a target are assembled into `client/build/.../generated/nexus/java`:

1. **Overlays** `client/src/<overlay>/java`: a file there replaces the common file with the same path.
   Overlays are per version range and stack, newest change last. For example 1.20.1 uses
   `mc1_20_1, mc1_20_4, mc1_20_6, mc1_21_1, mc1_21_4, mc1_21_5, mc1_21_8, mc1_21_10`, so it gets the
   1.20.1 button mixin but shares the 1.21.5-and-older HUD adapter.
2. **Common code** `client/src/main/java`, with **rename lists** `client/versions/<name>.renames`
   applied in order. These are pure API renames, one `regex => replacement` per line (`""` deletes the
   line). Going back from 1.21.11 the lists chain: `1.21.10` (Identifier -> ResourceLocation), `1.21.8`
   (input events), `1.21.5` (3D PoseStack in GUI code), `1.21.4`, `1.21.1`, `1.20.6`, `1.20.4`, `1.20.1`.
   Going forward: `26.1` (GuiGraphics -> GuiGraphicsExtractor, render -> extractRenderState, ...),
   `26.2`, `26.3`.
3. Anything in `exclude` in `client/versions/<target>.support.json` is left out.

Edit only `src/main/java`, the overlay folders and `versions/`; the generated folder is rewritten on every build.

## Adapter API (`dev.nexus.client.compat`)

Common code calls these instead of version-specific game code where versions differ in behaviour or
structure (not just names). The default implementation is in `src/main/java`; overlays replace it.

| Class | What it covers | Replaced in |
|---|---|---|
| `Client` | open screen, `setScreen`, HUD hidden (F1), main camera | `mc26_2` (Minecraft.gui) |
| `Input` | key constants, key held, key names, the Nexus key mappings | `mc1_21_8` (raw window, string category), `mc26_3` (SDL scancodes) |
| `Hud` | Nexus HUD layer, crosshair and scoreboard replacements | `mc1_21_5` (HudRenderCallback + `GuiHudMixin`), `mc1_20_6` (float tick) |
| `Desktop` | open folder/link, native file picker | `mc26_3` (no TinyFD) |
| `Gameplay` | main-hand swing | `mc26_3` |
| `Gpu` | GPU name, vendor, API | `mc1_21_4` (GlUtil) |
| `VersionSupport` | Minecraft version of the jar, unsupported modules | never: data comes from `support.json` |
| `KeyEvent`, `MouseButtonEvent` | small records standing in for the 1.21.9+ input events | `mc1_21_8` only |

`render/WorldRender` (world-space lines) is replaced per range too: `mc26` (submit collector),
`mc1_21_10` (no per-vertex line width), `mc1_21_8` (Fabric's older context), `mc1_20_6`
(builder-style vertices) and `mc1_20_4` (matrix-based vertices).

Mixins whose target's parameter list changes between versions take only what they need with
MixinExtras `@Local(argsOnly = true)` (camera, block-entity and entity culling) or no parameters at all
(key/mouse activity, blur), so one mixin serves every version. Where the target method itself changed,
the overlay has its own mixin with the same class name.

## Unsupported modules and mixins

Never fake a feature. If a module cannot work on a version, list it in
`client/versions/<target>.support.json`:

```json
{
  "unsupportedModules": { "Module Name": "why it cannot work here" },
  "disabledMixins": { "SomeMixin": "why" },
  "exclude": ["dev/nexus/client/some/File.java"]
}
```

The module then does not toggle (it reports "Not available on <version>"), and the Click GUI shows
"Not available on <version>" with the reason on hover. Disabled mixins are left out of the mixin config.
Today no module or mixin is unsupported on any target. Known differences are listed in FEATURES.md.

## Adding a version

1. Look up the versions at https://fabricmc.net/develop/ and https://meta.fabricmc.net, then add
   `client/versions/<target>.properties` (copy the nearest neighbour) and an empty `<target>.renames`.
2. `./gradlew build -Pmc=<target>` and fix the drift: renames for pure renames, an adapter method or an
   overlay file for anything else. `./gradlew genSources -Pmc=<target>` gives the game sources to look
   things up in.
3. Check every mixin target against those sources. Mixin targets are strings, so a renamed method or a
   changed parameter list only fails when the game starts.
4. Add the target to `versions/targets.txt`, the version(s) to `supported` in
   `launcher/resources/news.json` and the fallback list in `launcher/src/renderer/app.js`, and any
   shared patch versions to `SHARED_TARGETS` in `launcher/src/core/launch.js`.
5. `./gradlew buildAll`, copy the jars into `launcher/resources/mod`, run `npm test`.
