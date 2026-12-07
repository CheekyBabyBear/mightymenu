package dev.nexus.client.core;

import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Gameplay-affecting (restricted) modules may only run in single-player or on servers the
 * user has explicitly marked as allowing them (/nexus server allow). Everywhere else they
 * are switched off automatically, so the NEXUS edition respects server rules by default.
 */
public final class ServerPolicy {
    private ServerPolicy() {}

    /** Key identifying the current world/server, or null when not in a world. */
    public static String currentServerKey() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        if (mc.hasSingleplayerServer()) return "singleplayer";
        ServerData data = mc.getCurrentServer();
        return data == null ? "unknown" : data.ip.toLowerCase(java.util.Locale.ROOT);
    }

    public static boolean restrictedAllowedHere() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return true; // menus: allow toggling, enforcement happens on join
        if (mc.hasSingleplayerServer()) return true;
        String key = currentServerKey();
        return key != null && NexusClient.get().config().isServerAllowed(key);
    }
}
