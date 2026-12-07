package dev.nexus.client.modules.nexus;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Notifies when players enter or leave render distance and draws a mini radar. */
public final class ActivityRadar extends Module {
    private final BoolSetting radar = add(new BoolSetting("Radar", "Draw a mini radar", true));
    private final BoolSetting notify = add(new BoolSetting("Notify", "Toast when players enter/leave", true));
    private final Map<UUID, String> present = new HashMap<>();

    public ActivityRadar() { super("Activity Radar", "Tracks nearby players", Category.WORLD, true); }

    @Override protected void onEnable() { present.clear(); }

    @Override public void onTick() {
        if (!inWorld()) return;
        Set<UUID> now = new HashSet<>();
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p == mc.player) continue;
            now.add(p.getUUID());
            if (!present.containsKey(p.getUUID())) {
                present.put(p.getUUID(), p.getGameProfile().name());
                if (notify.get()) NexusClient.get().notifications().push("Player nearby", p.getGameProfile().name() + " (" + (int) p.distanceTo(mc.player) + "m)", 0xFFFFD166);
            }
        }
        present.entrySet().removeIf(e -> {
            if (now.contains(e.getKey())) return false;
            if (notify.get()) NexusClient.get().notifications().push("Player left", e.getValue(), 0xFF8888A0);
            return true;
        });
    }

    @Override public void onHud(GuiGraphics g, float d) {
        if (!radar.get() || !inWorld()) return;
        int size = 70, x = g.guiWidth() - size - 6, y = g.guiHeight() - size - 40, cx = x + size / 2, cy = y + size / 2;
        Render.glass(g, x, y, x + size, y + size, 6);
        g.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFFFFFF);
        double yaw = Math.toRadians(mc.player.getYRot());
        double range = 64;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p == mc.player) continue;
            double dx = p.getX() - mc.player.getX(), dz = p.getZ() - mc.player.getZ();
            double rx = dx * Math.cos(yaw) + dz * Math.sin(yaw);
            double rz = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
            int px = cx - (int) (rx / range * size / 2), py = cy - (int) (rz / range * size / 2);
            px = Math.max(x + 2, Math.min(x + size - 3, px)); py = Math.max(y + 2, Math.min(y + size - 3, py));
            int c = NexusClient.get().friends().isFriend(p.getGameProfile().name()) ? 0xFF4CFFB0 : 0xFFFF5470;
            g.fill(px - 1, py - 1, px + 2, py + 2, c);
        }
    }

    @Override public String info() { return String.valueOf(present.size()); }
}
