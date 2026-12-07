# Minecraft versions

The client mod builds for several Minecraft versions from one source tree. Pick the target with
`-Pmc=<version>`; without it Gradle builds the default in `client/gradle.properties` (1.21.11).

| Target | Fabric Loader | Fabric API | Loom plugin | Mappings | Java |
|---|---|---|---|---|---|
| 1.21.11 | 0.20.1 | 0.141.7+1.21.11 | `fabric-loom` 1.19.7 (remapping) | official Mojang | 21 |
| 26.2 | 0.20.1 | 0.161.1+26.2 | `net.fabricmc.fabric-loom` 1.19.7 (no remapping: 26.x is unobfuscated) | none | 25 |

Both targets need JDK 25+ to run Gradle.

## How a target is put together

- `client/versions/<mc>.properties`: versions, Java level and whether Loom remaps.
- `client/src/main/java`: the common code. It is written against 1.21.11.
- `client/versions/<mc>.renames` (optional): pure API renames, one `regex => replacement` per line,
  applied to the common code for that target only (for 26.2: `GuiGraphics` → `GuiGraphicsExtractor`,
  `render` → `extractRenderState`, `mc.setScreen` → `mc.gui.setScreen`, `ClickType` → `ContainerInput`, ...).
  The result is generated into `client/build/generated/nexus/<overlay>/java`.
- `client/src/<overlay>/java` (`mc1_21_11`, `mc26_2`): per-version files. A file here with the same path
  as a common file replaces it for that target. 26.2 replaces `render/WorldRender.java` (world lines go
  through the submit collector), and the mixins `CameraMixin`, `GameRendererMixin` (FOV now lives in
  `Camera#calculateFov`), `LightTextureMixin` (gamma is read in `LightmapRenderStateExtractor`) and
  `BlockEntityRenderDispatcherMixin` (new parameter).
- `client/src/<overlay>/resources`: per-version resources (the access widener header differs).
- `fabric.mod.json` and `nexus.mixins.json` get the Minecraft range, Java version and loader minimum
  from the target's properties.

Edit only `src/main/java` and the overlay folders; the generated folder is overwritten on every build.
Dev runs: `./gradlew runClient` uses `client/run/`, `./gradlew runClient -Pmc=26.2` uses `client/run-26.2/`.

## Unsupported modules

A module or mixin that cannot be ported to a target must not be faked: it should be kept from loading
or toggling on that target and shown as "Not available on <version>" in the Click GUI. On 26.2 every
module and mixin was ported, so nothing is unsupported and no such marker exists in the code yet.

## Adding a target

1. Look up the versions at https://fabricmc.net/develop/ and add `client/versions/<mc>.properties`.
2. `./gradlew build -Pmc=<mc>`, then fix API drift with renames (pure renames) or overlay files (anything else).
3. Check every mixin target against the new sources (`./gradlew genSources -Pmc=<mc>`): mixin targets
   are strings, so a renamed method only fails when the game starts.
4. Add the version to `supported` in `launcher/resources/news.json` and bundle the jar in
   `launcher/resources/mod`.
