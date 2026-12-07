package dev.nexus.client.util;

import dev.nexus.client.core.ServerPolicy;
import net.minecraft.client.Minecraft;

public final class Worlds {
    private Worlds() {}

    /** Stable key for the current world: server address, or singleplayer world folder. */
    public static String worldKey() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null) {
            return "sp:" + mc.getSingleplayerServer().getWorldData().getLevelName();
        }
        String k = ServerPolicy.currentServerKey();
        return k == null ? "none" : k;
    }

    public static String dimensionKey() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? "none" : mc.level.dimension().identifier().toString();
    }
}
