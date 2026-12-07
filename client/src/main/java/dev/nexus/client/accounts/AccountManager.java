package dev.nexus.client.accounts;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * In-game account switcher.
 *
 * <ul>
 *   <li><b>Microsoft accounts</b> are signed in and stored (encrypted) by the Nexus Launcher; the game
 *   only ever receives the token of the account you launched with. Switch Microsoft accounts in
 *   the launcher's Account page.</li>
 *   <li><b>Offline ("cracked") names</b> can be added and switched here without restarting. They
 *   have no Mojang session, so they only work in singleplayer, on LAN and on servers running in
 *   offline mode (online-mode servers reject them; Nexus does not try to get around that).</li>
 * </ul>
 * Only names are saved (nexus/accounts.json). No passwords or tokens are stored by the game.
 */
public final class AccountManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;
    private final List<String> offline = new ArrayList<>();
    private User override;
    private GameProfile overrideProfile;

    public AccountManager(Path gameDir) {
        this.file = gameDir.resolve("nexus").resolve("accounts.json");
        load();
    }

    public static boolean validName(String n) { return n != null && n.matches("[A-Za-z0-9_]{3,16}"); }

    public static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    public List<String> offlineNames() { return List.copyOf(offline); }

    public void add(String name) {
        if (!validName(name)) throw new IllegalArgumentException("Names are 3-16 letters, digits or _");
        if (offline.stream().noneMatch(n -> n.equalsIgnoreCase(name))) offline.add(name);
        save();
    }

    public void remove(String name) {
        offline.removeIf(n -> n.equalsIgnoreCase(name));
        if (override != null && override.getName().equalsIgnoreCase(name)) useLauncherAccount();
        save();
    }

    /** Switch to an offline name. Only allowed outside a world. */
    public void switchToOffline(String name) {
        if (Minecraft.getInstance().level != null) throw new IllegalStateException("Leave the world before switching accounts");
        if (!validName(name)) throw new IllegalArgumentException("Invalid name");
        UUID id = offlineUuid(name);
        override = new User(name, id, "0", Optional.empty(), Optional.empty());
        overrideProfile = new GameProfile(id, name);
        NexusClient.LOG.info("Switched to offline account {}", name);
    }

    public void useLauncherAccount() {
        if (Minecraft.getInstance().level != null) throw new IllegalStateException("Leave the world before switching accounts");
        override = null;
        overrideProfile = null;
    }

    /** Used by MinecraftAccountMixin. */
    public User overrideUser() { return override; }
    public GameProfile overrideProfile() { return overrideProfile; }

    public boolean usingOffline() { return override != null; }

    /** Name of the account the launcher started the game with (before any override). */
    public String launcherName(User original) { return original.getName(); }

    /** Heuristic: offline launches get the dummy token "0" from launchers. */
    public static boolean isMicrosoft(User u) { return u.getAccessToken() != null && u.getAccessToken().length() > 20; }

    private void load() {
        try {
            if (!Files.isRegularFile(file)) return;
            JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (var e : o.getAsJsonArray("offline")) if (validName(e.getAsString())) offline.add(e.getAsString());
        } catch (Exception e) {
            NexusClient.LOG.warn("Could not read accounts.json", e);
        }
    }

    private void save() {
        try {
            JsonObject o = new JsonObject();
            JsonArray a = new JsonArray();
            offline.forEach(a::add);
            o.add("offline", a);
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(o));
        } catch (Exception e) {
            NexusClient.LOG.error("Could not save accounts.json", e);
        }
    }
}
