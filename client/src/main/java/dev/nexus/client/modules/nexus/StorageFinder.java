package dev.nexus.client.modules.nexus;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.util.ChunkScanner;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Counts storage blocks in loaded chunks and shows the nearest ones (Storage Finder / base hunting aid). */
public final class StorageFinder extends Module {
    private final BoolSetting chests = add(new BoolSetting("Chests", "Include chests and trapped chests", true));
    private final BoolSetting shulkers = add(new BoolSetting("Shulkers", "Include shulker boxes", true));
    private final BoolSetting barrels = add(new BoolSetting("Barrels", "Include barrels", true));
    private final BoolSetting ender = add(new BoolSetting("Ender chests", "Include ender chests", false));
    private final BoolSetting other = add(new BoolSetting("Hoppers/furnaces", "Include hoppers and furnaces", false));
    private final Map<String, Integer> counts = new LinkedHashMap<>();
    private final List<BlockPos> nearest = new ArrayList<>();
    private int timer;

    public StorageFinder() { super("Storage Finder", "Finds storage blocks in loaded chunks", Category.WORLD, true); }

    private String kind(BlockEntity be) {
        if (be instanceof ShulkerBoxBlockEntity) return shulkers.get() ? "Shulker" : null;
        if (be instanceof ChestBlockEntity) return chests.get() ? "Chest" : null;
        if (be instanceof BarrelBlockEntity) return barrels.get() ? "Barrel" : null;
        if (be instanceof EnderChestBlockEntity) return ender.get() ? "Ender" : null;
        if (be instanceof HopperBlockEntity || be instanceof AbstractFurnaceBlockEntity) return other.get() ? "Other" : null;
        return null;
    }

    @Override public void onTick() {
        if (!inWorld() || timer-- > 0) return;
        timer = 20;
        counts.clear();
        List<BlockPos> found = new ArrayList<>();
        ChunkScanner.forEachBlockEntity(be -> {
            String k = kind(be);
            if (k == null) return;
            counts.merge(k, 1, Integer::sum);
            found.add(be.getBlockPos());
        });
        var p = mc.player.blockPosition();
        found.sort(Comparator.comparingDouble(b -> b.distSqr(p)));
        nearest.clear();
        nearest.addAll(found.subList(0, Math.min(5, found.size())));
    }

    @Override public void onHud(GuiGraphics g, float d) {
        int x = 4, y = g.guiHeight() / 2 - 20;
        Render.text(g, "Storage: " + (counts.isEmpty() ? "none" : counts.toString().replaceAll("[{}]", "")), x, y, 0xFFFFD166);
        for (BlockPos b : nearest) { y += 10; Render.text(g, ChunkScanner.fmt(b), x + 6, y, 0xFFE0E0F0); }
    }

    @Override public String info() { return String.valueOf(counts.values().stream().mapToInt(Integer::intValue).sum()); }
}
