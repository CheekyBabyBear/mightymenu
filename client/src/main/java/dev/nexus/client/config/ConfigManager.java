package dev.nexus.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nexus.client.NexusClient;
import dev.nexus.client.core.Edition;
import dev.nexus.client.core.Waypoints;
import dev.nexus.client.module.Module;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Layout on disk (inside the instance's game directory):
 * <pre>
 * nexus/shared.json                 friends, waypoints, server allow-list
 * nexus/normal/profiles/*.json      NORMAL edition profiles
 * nexus/nexus/profiles/*.json       NEXUS edition profiles
 * nexus/&lt;edition&gt;/state.json         active profile + per-server profile mapping
 * nexus/exports/                    exported profiles
 * </pre>
 * The two editions never read each other's profiles.
 */
public final class ConfigManager {
    public static final int FORMAT = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path root;
    private String activeProfile = "default";
    private final Map<String, String> serverProfiles = new HashMap<>();
    private final List<String> allowedServers = new ArrayList<>();

    public ConfigManager(Path gameDir) {
        this.root = gameDir.resolve("nexus");
    }

    private Path editionDir(Edition e) { return root.resolve(e.name().toLowerCase(Locale.ROOT)); }
    private Path profilesDir(Edition e) { return editionDir(e).resolve("profiles"); }
    public Path exportsDir() { return root.resolve("exports"); }

    public static boolean validName(String name) { return name != null && name.matches("[A-Za-z0-9_\\-]{1,32}"); }

    // ---------------- shared ----------------
    public void loadShared() {
        JsonObject o = read(root.resolve("shared.json"));
        NexusClient c = NexusClient.get();
        if (o == null) return;
        if (o.has("friends")) {
            List<String> f = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("friends")) f.add(e.getAsString());
            c.friends().setAll(f);
        }
        if (o.has("waypoints")) {
            List<Waypoints.Waypoint> w = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("waypoints")) {
                JsonObject j = e.getAsJsonObject();
                w.add(new Waypoints.Waypoint(j.get("name").getAsString(), j.get("world").getAsString(), j.get("dimension").getAsString(),
                        j.get("x").getAsInt(), j.get("y").getAsInt(), j.get("z").getAsInt(), j.get("color").getAsInt()));
            }
            c.waypoints().setAll(w);
        }
        allowedServers.clear();
        if (o.has("allowedServers")) for (JsonElement e : o.getAsJsonArray("allowedServers")) allowedServers.add(e.getAsString());
    }

    public void saveShared() {
        NexusClient c = NexusClient.get();
        JsonObject o = new JsonObject();
        o.addProperty("format", FORMAT);
        JsonArray f = new JsonArray();
        c.friends().all().forEach(f::add);
        o.add("friends", f);
        JsonArray w = new JsonArray();
        for (Waypoints.Waypoint wp : c.waypoints().all()) {
            JsonObject j = new JsonObject();
            j.addProperty("name", wp.name()); j.addProperty("world", wp.world()); j.addProperty("dimension", wp.dimension());
            j.addProperty("x", wp.x()); j.addProperty("y", wp.y()); j.addProperty("z", wp.z()); j.addProperty("color", wp.color());
            w.add(j);
        }
        o.add("waypoints", w);
        JsonArray a = new JsonArray();
        allowedServers.forEach(a::add);
        o.add("allowedServers", a);
        write(root.resolve("shared.json"), o);
    }

    public boolean isServerAllowed(String key) { return allowedServers.contains(key); }
    public void setServerAllowed(String key, boolean allowed) {
        allowedServers.remove(key);
        if (allowed) allowedServers.add(key);
        saveShared();
    }

    // ---------------- per edition ----------------
    public void loadEditionState(Edition e) {
        JsonObject o = read(editionDir(e).resolve("state.json"));
        serverProfiles.clear();
        activeProfile = "default";
        if (o == null) return;
        if (o.has("active") && validName(o.get("active").getAsString())) activeProfile = o.get("active").getAsString();
        if (o.has("servers")) for (var en : o.getAsJsonObject("servers").entrySet()) serverProfiles.put(en.getKey(), en.getValue().getAsString());
    }

    private void saveEditionState(Edition e) {
        JsonObject o = new JsonObject();
        o.addProperty("active", activeProfile);
        JsonObject s = new JsonObject();
        serverProfiles.forEach(s::addProperty);
        o.add("servers", s);
        write(editionDir(e).resolve("state.json"), o);
    }

    public String activeProfile() { return activeProfile; }

    public List<String> profiles(Edition e) {
        Path d = profilesDir(e);
        if (!Files.isDirectory(d)) return List.of();
        try (Stream<Path> s = Files.list(d)) {
            return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json")).map(n -> n.substring(0, n.length() - 5)).sorted().toList();
        } catch (IOException ex) {
            return List.of();
        }
    }

    public JsonObject snapshot(Edition e) {
        NexusClient c = NexusClient.get();
        JsonObject o = new JsonObject();
        o.addProperty("format", FORMAT);
        o.addProperty("edition", e.name());
        o.add("client", c.settings().save());
        JsonObject mods = new JsonObject();
        for (Module m : c.modules().registeredForAllEditions()) if (m.availableIn(e)) mods.add(m.name, m.save());
        o.add("modules", mods);
        return o;
    }

    public void apply(Edition e, JsonObject o) {
        NexusClient c = NexusClient.get();
        if (o == null) return;
        if (o.has("edition") && !e.name().equals(o.get("edition").getAsString())) {
            throw new IllegalArgumentException("This profile belongs to the " + o.get("edition").getAsString() + " edition");
        }
        c.settings().load(o.getAsJsonObject("client"));
        JsonObject mods = o.has("modules") ? o.getAsJsonObject("modules") : new JsonObject();
        for (Module m : c.modules().registeredForAllEditions()) {
            if (!m.availableIn(e)) continue;
            if (mods.has(m.name)) m.load(mods.getAsJsonObject(m.name));
            else { m.setEnabled(false, false); m.resetSettings(); }
        }
    }

    public void saveProfile(Edition e, String name) {
        if (!validName(name)) throw new IllegalArgumentException("Profile names: letters, digits, _ and -, up to 32 chars");
        write(profilesDir(e).resolve(name + ".json"), snapshot(e));
        activeProfile = name;
        saveEditionState(e);
    }

    public void saveActive(Edition e) { saveProfile(e, activeProfile); }

    public boolean loadProfile(Edition e, String name) {
        if (!validName(name)) return false;
        JsonObject o = read(profilesDir(e).resolve(name + ".json"));
        if (o == null && !"default".equals(name)) return false;
        apply(e, o == null ? new JsonObject() : o);
        activeProfile = name;
        saveEditionState(e);
        return true;
    }

    public boolean deleteProfile(Edition e, String name) {
        if (!validName(name)) return false;
        try { return Files.deleteIfExists(profilesDir(e).resolve(name + ".json")); } catch (IOException ex) { return false; }
    }

    public void bindServer(Edition e, String server, String profile) {
        if (profile == null) serverProfiles.remove(server); else serverProfiles.put(server, profile);
        saveEditionState(e);
    }

    public String profileForServer(String server) { return serverProfiles.get(server); }

    public Path exportProfile(Edition e, String name) throws IOException {
        if (!validName(name)) throw new IOException("Bad profile name");
        Path src = profilesDir(e).resolve(name + ".json");
        if (!Files.exists(src)) saveProfile(e, name);
        Path out = exportsDir().resolve(e.name().toLowerCase(Locale.ROOT) + "-" + name + ".nexusconfig.json");
        Files.createDirectories(out.getParent());
        Files.copy(src, out, StandardCopyOption.REPLACE_EXISTING);
        return out;
    }

    /** Compact share code for the active settings: "NEXUS1:" + base64(gzip(json)). Contains no account data. */
    public String shareCode(Edition e) throws IOException {
        byte[] json = snapshot(e).toString().getBytes(StandardCharsets.UTF_8);
        var bytes = new java.io.ByteArrayOutputStream();
        try (var gz = new java.util.zip.GZIPOutputStream(bytes)) { gz.write(json); }
        return "NEXUS1:" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
    }

    /** Applies a share code and saves it as a new profile. Returns the profile name. */
    public String importShareCode(Edition e, String code, String name) throws IOException {
        code = code.trim();
        if (!code.startsWith("NEXUS1:")) throw new IOException("Not a Nexus share code");
        if (code.length() > 400_000) throw new IOException("Share code too large");
        byte[] raw = java.util.Base64.getUrlDecoder().decode(code.substring(7));
        String json;
        try (var gz = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(raw))) {
            byte[] out = gz.readNBytes(2_000_001);
            if (out.length > 2_000_000) throw new IOException("Share code too large");
            json = new String(out, StandardCharsets.UTF_8);
        }
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        if (o.has("edition") && !e.name().equals(o.get("edition").getAsString())) throw new IOException("Code is for the " + o.get("edition").getAsString() + " edition");
        if (!validName(name)) name = "shared";
        apply(e, o);
        saveProfile(e, name);
        return name;
    }

    /** Imports a profile file from nexus/exports (or an absolute path). Only plain JSON data is read. */
    public String importProfile(Edition e, String file) throws IOException {
        Path p = Path.of(file);
        if (!p.isAbsolute()) p = exportsDir().resolve(file);
        if (Files.size(p) > 2_000_000) throw new IOException("File too large");
        JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
        if (o.has("edition") && !e.name().equals(o.get("edition").getAsString())) throw new IOException("Profile is for the " + o.get("edition").getAsString() + " edition");
        String base = p.getFileName().toString().replaceAll("\\.nexusconfig\\.json$|\\.json$", "").replaceAll("[^A-Za-z0-9_\\-]", "_");
        if (base.length() > 32) base = base.substring(0, 32);
        if (!validName(base)) base = "imported";
        write(profilesDir(e).resolve(base + ".json"), o);
        return base;
    }

    // ---------------- io ----------------
    private static JsonObject read(Path p) {
        try {
            if (!Files.isRegularFile(p)) return null;
            return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception ex) {
            NexusClient.LOG.error("Could not read {}", p, ex);
            return null;
        }
    }

    private static void write(Path p, JsonObject o) {
        try {
            Files.createDirectories(p.getParent());
            Path tmp = p.resolveSibling(p.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(o), StandardCharsets.UTF_8);
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            NexusClient.LOG.error("Could not write {}", p, ex);
        }
    }
}
