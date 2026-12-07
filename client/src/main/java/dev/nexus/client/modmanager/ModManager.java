package dev.nexus.client.modmanager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nexus.client.NexusClient;
import dev.nexus.client.performance.PerformanceMods;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.fabricmc.loader.api.metadata.Person;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Mod Manager backend.
 *
 * <p><b>What is live and what is not.</b> Nexus <em>modules</em> toggle instantly. Third-party
 * mod jars cannot be safely unloaded from a running JVM (and Windows locks open jars), so every
 * jar change (disable, enable, remove, update, profile switch) is queued in
 * {@code nexus/pending-mods.json} and applied by the Nexus Launcher before the next start. Imports
 * copy a new jar into the mods folder and simply take effect on restart. The UI always says
 * "restart required" for these.</p>
 */
public final class ModManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Set<String> CORE = Set.of("minecraft", "java", "fabricloader", "mixinextras");

    public enum Op { DISABLE, ENABLE, REMOVE }

    private final Path gameDir, modsDir, pendingFile, profilesDir;
    private final Map<String, Op> pending = new LinkedHashMap<>();
    private final List<String> imported = new ArrayList<>();
    private List<ModEntry> cache;

    public ModManager(Path gameDir) {
        this.gameDir = gameDir;
        this.modsDir = gameDir.resolve("mods");
        this.pendingFile = gameDir.resolve("nexus").resolve("pending-mods.json");
        this.profilesDir = gameDir.resolve("nexus").resolve("mod-profiles");
        loadPending();
    }

    public Path modsDir() { return modsDir; }

    // ------------------------------------------------------------------ scanning
    public List<ModEntry> mods() {
        if (cache == null) cache = scan();
        return cache;
    }

    public void refresh() { cache = null; }

    private List<ModEntry> scan() {
        List<ModEntry> out = new ArrayList<>();
        Map<Path, Boolean> seenFiles = new HashMap<>();
        FabricLoader fl = FabricLoader.getInstance();
        String mc = minecraftVersion();
        for (ModContainer c : fl.getAllMods()) {
            ModMetadata m = c.getMetadata();
            Path file = null;
            boolean nested = false;
            try {
                ModOrigin o = c.getOrigin();
                if (o.getKind() == ModOrigin.Kind.NESTED) nested = true;
                else if (o.getKind() == ModOrigin.Kind.PATH) {
                    for (Path p : o.getPaths()) if (p.toString().endsWith(".jar") && p.toAbsolutePath().startsWith(modsDir.toAbsolutePath())) file = p;
                }
            } catch (Throwable ignored) {}
            if (file != null) seenFiles.put(file.toAbsolutePath().normalize(), true);
            List<String> deps = new ArrayList<>(), problems = new ArrayList<>();
            for (ModDependency d : m.getDependencies()) {
                if (CORE.contains(d.getModId()) && d.getKind() == ModDependency.Kind.DEPENDS) continue;
                switch (d.getKind()) {
                    case DEPENDS -> deps.add(d.getModId());
                    case BREAKS, CONFLICTS -> fl.getModContainer(d.getModId()).ifPresent(other -> {
                        if (d.matches(other.getMetadata().getVersion())) problems.add((d.getKind() == ModDependency.Kind.BREAKS ? "Breaks with " : "Conflicts with ") + other.getMetadata().getName());
                    });
                    default -> {}
                }
            }
            List<String> authors = new ArrayList<>();
            for (Person p : m.getAuthors()) authors.add(p.getName());
            out.add(new ModEntry(m.getId(), m.getName(), m.getVersion().getFriendlyString(), m.getDescription(), authors, file, true, true,
                    nested, categorize(m.getId(), nested), deps, problems, m.getEnvironment().name().toLowerCase(Locale.ROOT)));
        }
        // jars on disk that are not loaded: disabled, or failed (wrong version, missing deps)
        if (Files.isDirectory(modsDir)) {
            try (Stream<Path> s = Files.list(modsDir)) {
                for (Path p : s.toList()) {
                    String n = p.getFileName().toString();
                    if (!(n.endsWith(".jar") || n.endsWith(".jar.disabled"))) continue;
                    if (seenFiles.containsKey(p.toAbsolutePath().normalize())) continue;
                    out.add(readJar(p, mc, fl));
                }
            } catch (IOException e) {
                NexusClient.LOG.warn("Could not list mods folder", e);
            }
        }
        out.sort(Comparator.comparing((ModEntry e) -> e.builtin() || e.nested()).thenComparing(e -> e.name().toLowerCase(Locale.ROOT)));
        return out;
    }

    /** Reads fabric.mod.json from a jar that Fabric did not load. Only plain JSON is parsed; no code is loaded. */
    private ModEntry readJar(Path p, String mc, FabricLoader fl) {
        boolean enabled = !p.getFileName().toString().endsWith(".disabled");
        List<String> problems = new ArrayList<>(), deps = new ArrayList<>(), authors = new ArrayList<>();
        String id = p.getFileName().toString(), name = id, version = "?", desc = "", env = "*";
        try (ZipFile zip = new ZipFile(p.toFile())) {
            ZipEntry e = zip.getEntry("fabric.mod.json");
            if (e == null) {
                problems.add(zip.getEntry("META-INF/mods.toml") != null || zip.getEntry("META-INF/neoforge.mods.toml") != null
                        ? "Forge/NeoForge mod: not supported by Fabric" : "Not a Fabric mod (no fabric.mod.json)");
            } else {
                JsonObject j;
                try (InputStream in = zip.getInputStream(e)) { j = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject(); }
                id = str(j, "id", id); name = str(j, "name", id); version = str(j, "version", "?"); desc = str(j, "description", "");
                env = str(j, "environment", "*");
                if (j.has("authors")) for (JsonElement a : j.getAsJsonArray("authors")) authors.add(a.isJsonObject() ? str(a.getAsJsonObject(), "name", "?") : a.getAsString());
                if (j.has("depends") && j.get("depends").isJsonObject()) {
                    for (var d : j.getAsJsonObject("depends").entrySet()) {
                        String dep = d.getKey();
                        List<String> preds = new ArrayList<>();
                        if (d.getValue().isJsonArray()) d.getValue().getAsJsonArray().forEach(x -> preds.add(x.getAsString())); else preds.add(d.getValue().getAsString());
                        if ("minecraft".equals(dep)) {
                            if (!matchesAny(preds, mc)) problems.add("Needs Minecraft " + String.join(" or ", preds) + " (you have " + mc + ")");
                        } else if (!CORE.contains(dep)) {
                            deps.add(dep);
                            var other = fl.getModContainer(dep);
                            if (other.isEmpty()) problems.add("Missing dependency: " + dep);
                            else if (!matchesAny(preds, other.get().getMetadata().getVersion().getFriendlyString())) problems.add("Needs " + dep + " " + String.join(" or ", preds));
                        }
                    }
                }
                if (enabled && problems.isEmpty() && !imported.contains(p.getFileName().toString())) problems.add("Present but not loaded (restart, or check the log)");
            }
        } catch (Exception ex) {
            problems.add("Unreadable jar: " + ex.getMessage());
        }
        return new ModEntry(id, name, version, desc, authors, p, false, enabled, false, categorize(id, false), deps, problems, env);
    }

    private static boolean matchesAny(List<String> preds, String version) {
        try {
            Version v = Version.parse(version);
            for (String s : preds) if (VersionPredicate.parse(s).test(v)) return true;
            return false;
        } catch (Throwable t) {
            return true; // unparseable: don't claim a problem we cannot prove
        }
    }

    private static String str(JsonObject o, String k, String def) { return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : def; }

    public static String minecraftVersion() {
        return FabricLoader.getInstance().getModContainer("minecraft").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    public static String categorize(String id, boolean nested) {
        if (CORE.contains(id)) return "Core";
        if ("nexus".equals(id)) return "Nexus";
        for (PerformanceMods.Entry e : PerformanceMods.ENTRIES) if (e.modId().equals(id)) return "Performance";
        if (nested || id.startsWith("fabric-") || id.endsWith("-api") || id.endsWith("lib") || id.contains("library") || id.equals("fabric-api")) return "Library";
        if (id.contains("baritone")) return "Automation";
        if (id.contains("shader") || id.contains("iris") || id.contains("sodium") || id.contains("texture") || id.contains("cape")) return "Visual";
        return "Gameplay";
    }

    // ------------------------------------------------------------------ pending changes
    public Op pendingFor(ModEntry e) { return e.fileName() == null ? null : pending.get(e.fileName()); }
    public int pendingCount() { return pending.size() + imported.size(); }
    public boolean restartRequired() { return pendingCount() > 0; }

    public void queue(ModEntry e, Op op) {
        if (e.fileName() == null) throw new IllegalArgumentException("Built-in or bundled mods can't be changed");
        if ("nexus".equals(e.id()) && op != Op.ENABLE) throw new IllegalArgumentException("Nexus Client can't disable itself here");
        Op cur = pending.get(e.fileName());
        // queuing the opposite of the current state cancels it
        if (cur != null && (cur == op || (cur == Op.DISABLE && op == Op.ENABLE) || (cur == Op.ENABLE && op == Op.DISABLE))) pending.remove(e.fileName());
        else pending.put(e.fileName(), op);
        savePending();
    }

    /** Queues an operation for a jar by file name (used after downloading an update). */
    public void queueFile(String file, Op op) {
        if (!file.matches("[^/\\\\]+\\.jar(\\.disabled)?")) throw new IllegalArgumentException("Bad file name");
        pending.put(file, op);
        savePending();
        refresh();
    }

    public void clearPending() { pending.clear(); savePending(); }

    private void loadPending() {
        try {
            if (!Files.isRegularFile(pendingFile)) return;
            JsonObject o = JsonParser.parseString(Files.readString(pendingFile)).getAsJsonObject();
            for (JsonElement el : o.getAsJsonArray("ops")) {
                JsonObject op = el.getAsJsonObject();
                pending.put(op.get("file").getAsString(), Op.valueOf(op.get("op").getAsString().toUpperCase(Locale.ROOT)));
            }
        } catch (Exception e) {
            NexusClient.LOG.warn("Ignoring unreadable pending-mods.json", e);
        }
    }

    private void savePending() {
        try {
            Files.createDirectories(pendingFile.getParent());
            if (pending.isEmpty()) { Files.deleteIfExists(pendingFile); return; }
            JsonObject o = new JsonObject();
            o.addProperty("format", 1);
            JsonArray ops = new JsonArray();
            pending.forEach((f, op) -> { JsonObject j = new JsonObject(); j.addProperty("op", op.name().toLowerCase(Locale.ROOT)); j.addProperty("file", f); ops.add(j); });
            o.add("ops", ops);
            Files.writeString(pendingFile, GSON.toJson(o));
        } catch (IOException e) {
            NexusClient.LOG.error("Could not save pending mod changes", e);
        }
    }

    // ------------------------------------------------------------------ import
    /** Copies a local jar into the mods folder after checking it is a Fabric mod. Takes effect on restart. */
    public String importJar(Path src) throws IOException {
        String n = src.getFileName().toString();
        if (!n.toLowerCase(Locale.ROOT).endsWith(".jar")) throw new IOException("Not a .jar file");
        try (ZipFile zip = new ZipFile(src.toFile())) {
            if (zip.getEntry("fabric.mod.json") == null) throw new IOException("Not a Fabric mod (no fabric.mod.json)");
        }
        Files.createDirectories(modsDir);
        Path dest = modsDir.resolve(n);
        if (Files.exists(dest) || Files.exists(modsDir.resolve(n + ".disabled"))) throw new IOException(n + " is already in your mods folder");
        Files.copy(src, dest);
        imported.add(n);
        refresh();
        return n;
    }

    // ------------------------------------------------------------------ mod profiles
    public List<String> profiles() {
        if (!Files.isDirectory(profilesDir)) return List.of();
        try (Stream<Path> s = Files.list(profilesDir)) {
            return s.map(p -> p.getFileName().toString()).filter(f -> f.endsWith(".json")).map(f -> f.substring(0, f.length() - 5)).sorted().toList();
        } catch (IOException e) { return List.of(); }
    }

    /** Saves which jars are enabled (taking pending changes into account). */
    public void saveProfile(String name) throws IOException {
        if (!name.matches("[A-Za-z0-9_\\-]{1,32}")) throw new IOException("Profile names: letters, digits, _ and -");
        JsonArray enabled = new JsonArray();
        for (ModEntry e : mods()) {
            if (e.fileName() == null) continue;
            Op op = pendingFor(e);
            boolean on = op == null ? e.enabled() : op == Op.ENABLE;
            if (on && op != Op.REMOVE) enabled.add(baseName(e.fileName()));
        }
        JsonObject o = new JsonObject();
        o.add("enabled", enabled);
        Files.createDirectories(profilesDir);
        Files.writeString(profilesDir.resolve(name + ".json"), GSON.toJson(o));
    }

    /** Queues enable/disable operations so the mods folder matches the profile on next launch. */
    public int applyProfile(String name) throws IOException {
        JsonObject o = JsonParser.parseString(Files.readString(profilesDir.resolve(name + ".json"))).getAsJsonObject();
        List<String> want = new ArrayList<>();
        o.getAsJsonArray("enabled").forEach(x -> want.add(x.getAsString()));
        int changes = 0;
        for (ModEntry e : mods()) {
            if (e.fileName() == null || "nexus".equals(e.id())) continue;
            boolean shouldBeOn = want.contains(baseName(e.fileName()));
            pending.remove(e.fileName());
            if (shouldBeOn && !e.enabled()) { pending.put(e.fileName(), Op.ENABLE); changes++; }
            else if (!shouldBeOn && e.enabled()) { pending.put(e.fileName(), Op.DISABLE); changes++; }
        }
        savePending();
        return changes;
    }

    private static String baseName(String file) { return file.endsWith(".disabled") ? file.substring(0, file.length() - 9) : file; }

    // ------------------------------------------------------------------ helpers
    public Path gameDir() { return gameDir; }

    public static void copyReplace(Path a, Path b) throws IOException { Files.copy(a, b, StandardCopyOption.REPLACE_EXISTING); }
}
