package dev.nexus.client.modules.nexus.misc;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Server address, brand, ping, players online and packets per second. */
public final class NetworkInfoHud extends HudModule {
    private long lastWorldTime = -1, lastWallTime;
    private double tps = 20;

    public NetworkInfoHud() { super("Network Info", "Server, ping, players, packets/s and estimated TPS", Category.MISC, false, 0.75, 0.02); }

    @Override public void onTick() {
        if (mc.level == null) { lastWorldTime = -1; return; }
        long wt = mc.level.getGameTime(), now = System.nanoTime();
        if (lastWorldTime >= 0 && now - lastWallTime > 1_000_000_000L) {
            double secs = (now - lastWallTime) / 1e9;
            double measured = Math.min(20, (wt - lastWorldTime) / secs);
            tps = tps * 0.7 + measured * 0.3;
            lastWorldTime = wt; lastWallTime = now;
        } else if (lastWorldTime < 0) { lastWorldTime = wt; lastWallTime = now; }
    }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        List<String> lines = new ArrayList<>();
        var conn = mc.getConnection();
        if (conn == null) {
            lines.add("Server: example.net"); lines.add("Ping: 42 ms"); lines.add("Packets: 30 in / 20 out");
        } else {
            var sd = mc.getCurrentServer();
            lines.add("Server: " + (sd != null ? sd.ip : mc.isLocalServer() ? "Singleplayer" : "?"));
            if (conn.serverBrand() != null) lines.add("Brand: " + conn.serverBrand());
            var info = conn.getPlayerInfo(mc.player.getUUID());
            if (info != null) lines.add("Ping: " + info.getLatency() + " ms");
            lines.add("Players: " + conn.getOnlinePlayers().size());
            lines.add(String.format(Locale.ROOT, "Packets: %.0f in / %.0f out", conn.getConnection().getAverageReceivedPackets(), conn.getConnection().getAverageSentPackets()));
            lines.add(String.format(Locale.ROOT, "TPS (est.): %.1f", tps));
        }
        int w = 0, y = 0;
        for (String l : lines) { Render.text(g, l, 0, y, 0xFFE8ECF4); w = Math.max(w, Render.width(l)); y += 10; }
        width = Math.max(40, w); height = Math.max(10, y - 1);
    }
}
