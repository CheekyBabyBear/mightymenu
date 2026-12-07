package dev.nexus.client.modules.normal;

import dev.nexus.client.module.setting.TextSetting;
import dev.nexus.client.performance.PerfMonitor;
import dev.nexus.client.core.ServerPolicy;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Custom HUD text with placeholders: {fps} {avgfps} {low1} {ping} {x} {y} {z} {dir} {biome}
 * {time} {server} {mode} {mem}.
 */
public final class CustomTextHud extends TextHud {
    private final TextSetting format = add(new TextSetting("Text", "Placeholders: {fps} {ping} {x} {y} {z} {dir} {biome} {time} {server} {mode} {mem}", "❄ {fps} FPS | {ping} ms", 120));
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    public CustomTextHud() { super("Custom Text", "Your own HUD text with live placeholders", 0.005, 0.20); }

    @Override protected String text(boolean editor) {
        String s = format.get();
        if (s.contains("{fps}")) s = s.replace("{fps}", String.valueOf(mc.getFps()));
        if (s.contains("{avgfps}")) s = s.replace("{avgfps}", String.valueOf(Math.round(PerfMonitor.avgFps())));
        if (s.contains("{low1}")) s = s.replace("{low1}", String.valueOf(Math.round(PerfMonitor.low1Fps())));
        if (s.contains("{ping}")) {
            int ping = 0;
            if (mc.player != null && mc.getConnection() != null) {
                var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                if (info != null) ping = info.getLatency();
            }
            s = s.replace("{ping}", String.valueOf(ping));
        }
        if (mc.player != null) {
            s = s.replace("{x}", String.valueOf(mc.player.getBlockX())).replace("{y}", String.valueOf(mc.player.getBlockY())).replace("{z}", String.valueOf(mc.player.getBlockZ()));
            s = s.replace("{dir}", mc.player.getDirection().getName());
            if (s.contains("{biome}") && mc.level != null) {
                s = s.replace("{biome}", mc.level.getBiome(mc.player.blockPosition()).unwrapKey().map(k -> k.identifier().getPath()).orElse("?"));
            }
        } else {
            s = s.replace("{x}", "0").replace("{y}", "64").replace("{z}", "0").replace("{dir}", "north").replace("{biome}", "plains");
        }
        if (s.contains("{time}")) s = s.replace("{time}", LocalTime.now().format(TIME));
        if (s.contains("{server}")) { String k = ServerPolicy.currentServerKey(); s = s.replace("{server}", k == null ? "menu" : k); }
        if (s.contains("{mode}")) s = s.replace("{mode}", dev.nexus.client.NexusClient.get().edition().display);
        if (s.contains("{mem}")) s = s.replace("{mem}", (PerfMonitor.usedMemory() >> 20) + "MB");
        return s;
    }
}
