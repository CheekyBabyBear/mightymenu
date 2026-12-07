package dev.nexus.client.modules.nexus.world;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.render.WorldRender;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LightLayer;

import java.util.ArrayList;
import java.util.List;

/** Marks blocks where hostile mobs can spawn (block light 0, solid top, room above). */
public final class LightOverlay extends Module {
    private final NumberSetting radius = add(new NumberSetting("Radius", "Blocks around you", 16, 4, 32, 1));
    private volatile List<BlockPos> spots = List.of();
    private int timer;

    public LightOverlay() { super("Light Overlay", "Shows where mobs can spawn", Category.WORLD, false); }

    @Override public void onTick() {
        if (!inWorld() || timer-- > 0) return;
        timer = 10;
        var level = mc.level;
        BlockPos c = mc.player.blockPosition();
        int r = radius.getInt();
        List<BlockPos> out = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) for (int y = -8; y <= 4; y++) {
            m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
            BlockPos below = m.below();
            var ground = level.getBlockState(below);
            if (!ground.isFaceSturdy(level, below, Direction.UP)) continue;
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty() || !level.getFluidState(m).isEmpty()) continue;
            if (!level.getBlockState(m.above()).getCollisionShape(level, m.above()).isEmpty()) continue;
            if (level.getBrightness(LightLayer.BLOCK, m) > 0) continue;
            out.add(m.immutable());
        }
        spots = out;
    }

    @Override public void onWorldRender(WorldRenderContext ctx) {
        var list = spots;
        if (list.isEmpty()) return;
        var buf = WorldRender.lines(ctx);
        for (BlockPos p : list) {
            boolean dark = mc.level.getBrightness(LightLayer.SKY, p) == 0;
            WorldRender.cross(ctx, buf, p.getX() + 0.5, p.getY() + 0.02, p.getZ() + 0.5, 0.4, dark ? 0xFFE63946 : 0xFFFFD166, 1.5f);
        }
    }
}
