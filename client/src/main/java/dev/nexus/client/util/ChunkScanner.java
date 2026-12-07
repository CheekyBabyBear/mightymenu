package dev.nexus.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Iterates the client's loaded chunks around the player. */
public final class ChunkScanner {
    private ChunkScanner() {}

    public static List<LevelChunk> loadedChunks() {
        Minecraft mc = Minecraft.getInstance();
        List<LevelChunk> out = new ArrayList<>();
        if (mc.level == null || mc.player == null) return out;
        int r = mc.options.getEffectiveRenderDistance();
        ChunkPos c = mc.player.chunkPosition();
        for (int x = c.x - r; x <= c.x + r; x++) {
            for (int z = c.z - r; z <= c.z + r; z++) {
                LevelChunk ch = mc.level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                if (ch != null) out.add(ch);
            }
        }
        return out;
    }

    public static void forEachBlockEntity(Consumer<BlockEntity> fn) {
        for (LevelChunk ch : loadedChunks()) for (BlockEntity be : ch.getBlockEntities().values()) fn.accept(be);
    }

    public static String fmt(BlockPos p) { return p.getX() + " " + p.getY() + " " + p.getZ(); }
}
