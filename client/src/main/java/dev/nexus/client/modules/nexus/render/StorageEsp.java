package dev.nexus.client.modules.nexus.render;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.ColorSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.render.WorldRender;
import dev.nexus.client.util.ChunkScanner;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

import java.util.ArrayList;
import java.util.List;

/** Outlines storage blocks through walls. Rescans loaded chunks once a second. */
public final class StorageEsp extends Module {
    private final NumberSetting range = add(new NumberSetting("Range", "Max distance in blocks", 96, 16, 256, 8));
    private final ColorSetting chest = add(new ColorSetting("Chest", "Chest and barrel colour", 0xFFFFB347));
    private final ColorSetting shulker = add(new ColorSetting("Shulker", "Shulker box colour", 0xFFE070FF));
    private final ColorSetting ender = add(new ColorSetting("Ender chest", "Ender chest colour", 0xFF6A5CFF));
    private record Mark(BlockPos pos, int color) {}
    private volatile List<Mark> marks = List.of();
    private int timer;

    public StorageEsp() {
        super("Storage ESP", "Outlines chests, barrels and shulkers through walls", Category.RENDER, true);
        visualAdvantage();
    }

    private int color(BlockEntity be) {
        if (be instanceof ShulkerBoxBlockEntity) return shulker.get();
        if (be instanceof EnderChestBlockEntity) return ender.get();
        if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) return chest.get();
        return 0;
    }

    @Override public void onTick() {
        if (!inWorld() || timer-- > 0) return;
        timer = 20;
        double r2 = range.get() * range.get();
        var me = mc.player.position();
        List<Mark> out = new ArrayList<>();
        ChunkScanner.forEachBlockEntity(be -> {
            int c = color(be);
            if (c != 0 && be.getBlockPos().distToCenterSqr(me) < r2) out.add(new Mark(be.getBlockPos(), c));
        });
        marks = out;
    }

    @Override public void onWorldRender(WorldRenderContext ctx) {
        if (marks.isEmpty()) return;
        var buf = WorldRender.lines(ctx);
        for (Mark m : marks) WorldRender.block(ctx, buf, m.pos, m.color, 2f);
    }

    @Override public String info() { return String.valueOf(marks.size()); }
}
