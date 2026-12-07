package dev.nexus.client.modules.nexus.render;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.ColorSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.module.setting.TextSetting;
import dev.nexus.client.render.WorldRender;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Highlights chosen blocks (by id) around you. The scan runs off the render thread in slices
 * and caps how many boxes it keeps so it cannot stall the game.
 */
public final class BlockSearch extends Module {
    private final TextSetting blocks = add(new TextSetting("Blocks", "Space separated block ids", "spawner ancient_debris diamond_ore deepslate_diamond_ore", 512));
    private final NumberSetting radius = add(new NumberSetting("Radius", "Horizontal search radius", 48, 8, 128, 8));
    private final NumberSetting limit = add(new NumberSetting("Max results", "Boxes kept", 400, 50, 2000, 50));
    private final ColorSetting color = add(new ColorSetting("Color", "Box colour", 0xFF5EE6FF));
    private volatile List<BlockPos> found = List.of();
    private CompletableFuture<Void> job;
    private int timer;

    public BlockSearch() {
        super("Block Search", "Highlights specific blocks around you", Category.RENDER, true);
        visualAdvantage();
        note("Shows blocks you cannot see. Treat it like X-ray when reading server rules.");
    }

    private Set<Block> targets() {
        Set<Block> s = new HashSet<>();
        for (String id : blocks.get().split("\\s+")) {
            if (id.isBlank()) continue;
            var key = net.minecraft.resources.Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
            if (key != null) BuiltInRegistries.BLOCK.getOptional(key).ifPresent(s::add);
        }
        return s;
    }

    @Override public void onTick() {
        if (!inWorld() || timer-- > 0 || (job != null && !job.isDone())) return;
        timer = 40;
        Set<Block> t = targets();
        if (t.isEmpty()) { found = List.of(); return; }
        var level = mc.level;
        BlockPos c = mc.player.blockPosition();
        int r = radius.getInt(), max = limit.getInt(), minY = level.getMinY(), maxY = level.getMaxY();
        job = CompletableFuture.runAsync(() -> {
            List<BlockPos> out = new ArrayList<>();
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            outer:
            for (int x = c.getX() - r; x <= c.getX() + r; x++)
                for (int z = c.getZ() - r; z <= c.getZ() + r; z++) {
                    if (!level.hasChunk(x >> 4, z >> 4)) continue;
                    for (int y = minY; y < maxY; y++) {
                        m.set(x, y, z);
                        if (t.contains(level.getBlockState(m).getBlock())) {
                            out.add(m.immutable());
                            if (out.size() >= max) break outer;
                        }
                    }
                }
            found = out;
        });
    }

    @Override protected void onDisable() { found = List.of(); }

    @Override public void onWorldRender(WorldRenderContext ctx) {
        var list = found;
        if (list.isEmpty()) return;
        var buf = WorldRender.lines(ctx);
        for (BlockPos p : list) WorldRender.block(ctx, buf, p, color.get(), 1.5f);
    }

    @Override public String info() { return String.valueOf(found.size()); }
}
