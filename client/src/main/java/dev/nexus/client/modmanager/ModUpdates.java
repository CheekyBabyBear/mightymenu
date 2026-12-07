package dev.nexus.client.modmanager;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Update notifications through Modrinth's public API. Only the SHA-1 hashes of your mod jars,
 * your Minecraft version and "fabric" are sent (no account or personal data). Runs off-thread
 * and only when you press "Check for updates".
 */
public final class ModUpdates {
    private static final String API = "https://api.modrinth.com/v2/version_files/update";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();

    public record Update(String file, String currentVersion, String newVersion, String newFileName, String url, String sha1) {}

    private ModUpdates() {}

    public static String sha1(Path p) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        try (InputStream in = Files.newInputStream(p)) {
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) > 0) md.update(buf, 0, r);
        }
        return HexFormat.of().formatHex(md.digest());
    }

    /** Checks every enabled jar; resolves to the list of available updates. */
    public static CompletableFuture<List<Update>> check(List<ModEntry> mods, String mcVersion) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Map<String, ModEntry> byHash = new LinkedHashMap<>();
                for (ModEntry e : mods) {
                    if (e.file() == null || !e.enabled() || "nexus".equals(e.id())) continue;
                    byHash.put(sha1(e.file()), e);
                }
                if (byHash.isEmpty()) return List.of();
                JsonObject body = new JsonObject();
                JsonArray hashes = new JsonArray();
                byHash.keySet().forEach(hashes::add);
                body.add("hashes", hashes);
                body.addProperty("algorithm", "sha1");
                JsonArray loaders = new JsonArray(); loaders.add("fabric"); body.add("loaders", loaders);
                JsonArray games = new JsonArray(); games.add(mcVersion); body.add("game_versions", games);
                HttpRequest req = HttpRequest.newBuilder(URI.create(API)).timeout(Duration.ofSeconds(20))
                        .header("User-Agent", "NexusClient/0.2 (mod update check)")
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
                HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() != 200) throw new IllegalStateException("Modrinth answered " + res.statusCode());
                JsonObject map = JsonParser.parseString(res.body()).getAsJsonObject();
                java.util.ArrayList<Update> out = new java.util.ArrayList<>();
                for (var en : map.entrySet()) {
                    ModEntry cur = byHash.get(en.getKey());
                    if (cur == null) continue;
                    JsonObject v = en.getValue().getAsJsonObject();
                    JsonObject primary = null;
                    for (var f : v.getAsJsonArray("files")) { JsonObject fo = f.getAsJsonObject(); if (primary == null || (fo.has("primary") && fo.get("primary").getAsBoolean())) primary = fo; }
                    if (primary == null) continue;
                    String newSha1 = primary.getAsJsonObject("hashes").get("sha1").getAsString();
                    if (newSha1.equalsIgnoreCase(en.getKey())) continue; // already latest
                    out.add(new Update(cur.fileName(), cur.version(), v.get("version_number").getAsString(), primary.get("filename").getAsString(),
                            primary.get("url").getAsString(), newSha1));
                }
                return out;
            } catch (Exception e) {
                throw new RuntimeException(e.getMessage(), e);
            }
        });
    }

    /**
     * Downloads an update next to the old jar (verifying host and SHA-1). The old jar is queued for
     * removal; both changes take effect on restart.
     */
    public static CompletableFuture<String> install(ModManager mm, ModEntry old, Update u) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                URI uri = URI.create(u.url());
                if (!"https".equals(uri.getScheme()) || !"cdn.modrinth.com".equals(uri.getHost())) throw new IllegalStateException("Unexpected download host " + uri.getHost());
                if (!u.newFileName().matches("[^/\\\\]+\\.jar")) throw new IllegalStateException("Bad file name");
                Path dest = mm.modsDir().resolve(u.newFileName());
                if (Files.exists(dest)) throw new IllegalStateException(u.newFileName() + " already exists");
                Path tmp = mm.modsDir().resolve(u.newFileName() + ".download");
                HttpResponse<Path> res = HTTP.send(HttpRequest.newBuilder(uri).header("User-Agent", "NexusClient/0.2").build(), HttpResponse.BodyHandlers.ofFile(tmp));
                if (res.statusCode() != 200) { Files.deleteIfExists(tmp); throw new IllegalStateException("Download failed: " + res.statusCode()); }
                if (!sha1(tmp).equalsIgnoreCase(u.sha1())) { Files.deleteIfExists(tmp); throw new IllegalStateException("Checksum mismatch, download discarded"); }
                // the new jar must not be loaded alongside the old one: keep it disabled until the old one is removed
                Files.move(tmp, mm.modsDir().resolve(u.newFileName() + ".disabled"));
                return u.newFileName();
            } catch (Exception e) {
                throw new RuntimeException(e.getMessage(), e);
            }
        });
    }
}
