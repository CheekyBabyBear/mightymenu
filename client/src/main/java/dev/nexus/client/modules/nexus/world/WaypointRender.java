package dev.nexus.client.modules.nexus.world;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.render.WorldRender;
import dev.nexus.client.util.Worlds;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.world.phys.AABB;

/** Draws your saved waypoints in the world as tall beacons with a box at the spot. */
public final class WaypointRender extends Module {
    private final NumberSetting range = add(new NumberSetting("Range", "Max distance", 512, 32, 4096, 32));

    public WaypointRender() { super("Waypoint Beams", "Shows saved waypoints in the world", Category.WORLD, false); }

    @Override public void onWorldRender(WorldRenderContext ctx) {
        if (!inWorld()) return;
        var list = NexusClient.get().waypoints().forWorld(Worlds.worldKey(), Worlds.dimensionKey());
        if (list.isEmpty()) return;
        var buf = WorldRender.lines(ctx);
        var me = mc.player.position();
        for (var w : list) {
            double dx = w.x() + 0.5 - me.x, dz = w.z() + 0.5 - me.z;
            if (dx * dx + dz * dz > range.get() * range.get()) continue;
            int c = 0xFF000000 | w.color();
            WorldRender.box(ctx, buf, new AABB(w.x(), w.y(), w.z(), w.x() + 1, w.y() + 1, w.z() + 1), c, 2f);
            WorldRender.line(ctx, buf, w.x() + 0.5, w.y() + 1, w.z() + 0.5, w.x() + 0.5, mc.level.getMaxY(), w.z() + 0.5, c, 2f);
        }
    }
}
