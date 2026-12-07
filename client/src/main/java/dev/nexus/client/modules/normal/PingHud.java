package dev.nexus.client.modules.normal;

import net.minecraft.client.multiplayer.PlayerInfo;

public final class PingHud extends TextHud {
    public PingHud() { super("Ping", "Shows your latency to the server", 0.005, 0.045); }

    @Override protected String text(boolean editor) {
        if (mc.player == null || mc.getConnection() == null) return "-- ms";
        PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return (info == null ? 0 : info.getLatency()) + " ms";
    }
}
