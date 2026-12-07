package dev.nexus.client.modules.nexus.automation;

import dev.nexus.client.baritone.BaritoneBridge;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.ColorSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.render.WorldRender;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;

import java.util.List;

/** Draws Baritone's current path in the Nexus colours (Baritone's own renderer can stay off). */
public final class PathDisplay extends Module {
    private final ColorSetting color = add(new ColorSetting("Color", "Path colour", 0xFF2FBF71));
    private final NumberSetting width = add(new NumberSetting("Width", "Line width", 2.5, 1, 6, 0.5));
    private List<int[]> path = List.of();
    private int refresh;

    public PathDisplay() {
        super("Path Display", "Show Baritone's planned path", Category.AUTOMATION);
        note("Requires Baritone.");
    }

    @Override public void onTick() {
        if (--refresh <= 0) { refresh = 10; path = BaritoneBridge.path(); }
    }

    @Override public void onWorldRender(WorldRenderContext ctx) {
        if (path.size() < 2) return;
        var buf = WorldRender.lines(ctx);
        for (int i = 1; i < path.size(); i++) {
            int[] a = path.get(i - 1), b = path.get(i);
            WorldRender.line(ctx, buf, a[0] + 0.5, a[1] + 0.1, a[2] + 0.5, b[0] + 0.5, b[1] + 0.1, b[2] + 0.5, color.get(), width.getFloat());
        }
        int[] end = path.get(path.size() - 1);
        WorldRender.block(ctx, buf, new net.minecraft.core.BlockPos(end[0], end[1], end[2]), 0xFFF2C14E, width.getFloat());
    }
}
