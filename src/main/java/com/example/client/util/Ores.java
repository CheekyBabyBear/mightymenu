package com.example.client.util;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;

/**
 * The single answer to "is this an ore?" for Xray. Xray should render a block only when
 * {@link #isOre} is true, so stone, dirt, water, lava and everything else become invisible.
 *
 * Uses the vanilla ore tags so deepslate variants and any modded ores that join the tags are
 * covered too.
 */
public final class Ores {
    private Ores() { }

    public static boolean isOre(BlockState state) {
        if (state == null || state.isAir()) return false;
        return state.isIn(BlockTags.COAL_ORES)
                || state.isIn(BlockTags.IRON_ORES)
                || state.isIn(BlockTags.COPPER_ORES)
                || state.isIn(BlockTags.GOLD_ORES)
                || state.isIn(BlockTags.REDSTONE_ORES)
                || state.isIn(BlockTags.LAPIS_ORES)
                || state.isIn(BlockTags.DIAMOND_ORES)
                || state.isIn(BlockTags.EMERALD_ORES)
                || isNetherOre(state.getBlock());
    }

    public static boolean isOre(Block block) {
        return block != null && isOre(block.getDefaultState());
    }

    private static boolean isNetherOre(Block b) {
        return b == Blocks.NETHER_QUARTZ_ORE || b == Blocks.NETHER_GOLD_ORE || b == Blocks.ANCIENT_DEBRIS;
    }
}
