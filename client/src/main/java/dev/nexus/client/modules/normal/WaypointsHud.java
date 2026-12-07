package dev.nexus.client.modules.normal;

import dev.nexus.client.NexusClient;
import dev.nexus.client.core.Waypoints;
import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.util.Render;
import dev.nexus.client.util.Worlds;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Comparator;
import java.util.List;

/** Lists waypoints for this world/dimension with distance and a direction arrow. */
public final class WaypointsHud extends HudModule {
    private final NumberSetting max = add(new NumberSetting("Max shown", "How many waypoints to list", 5, 1, 15, 1));

    public WaypointsHud() { super("Waypoints", "Shows saved waypoints (/waypoint add <name>)", 0.005, 0.4); }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        int y = 0, w = 70;
        if (mc.player != null) {
            List<Waypoints.Waypoint> list = NexusClient.get().waypoints().forWorld(Worlds.worldKey(), Worlds.dimensionKey());
            var p = mc.player;
            List<Waypoints.Waypoint> sorted = list.stream().sorted(Comparator.comparingDouble(wp -> p.distanceToSqr(wp.x() + .5, wp.y(), wp.z() + .5))).limit(max.getInt()).toList();
            for (Waypoints.Waypoint wp : sorted) {
                double dx = wp.x() + .5 - p.getX(), dz = wp.z() + .5 - p.getZ();
                int dist = (int) Math.sqrt(dx * dx + dz * dz + Math.pow(wp.y() - p.getY(), 2));
                double angle = Math.toDegrees(Math.atan2(dz, dx)) - 90 - p.getYRot();
                angle = ((angle % 360) + 540) % 360 - 180;
                String arrow = arrowFor(angle);
                String line = arrow + " " + wp.name() + " §7" + dist + "m";
                Render.text(g, line, 0, y, 0xFF000000 | wp.color());
                w = Math.max(w, Render.width(line));
                y += 10;
            }
        }
        if (y == 0) { Render.text(g, editor ? "↑ Home 120m" : "No waypoints", 0, 0, 0xFF8888A0); y = 9; }
        width = w;
        height = y;
    }

    private static String arrowFor(double a) {
        String[] arrows = {"↓", "↙", "←", "↖", "↑", "↗", "→", "↘"};
        int idx = (int) Math.round((a + 180) / 45.0) % 8;
        return arrows[idx];
    }
}
