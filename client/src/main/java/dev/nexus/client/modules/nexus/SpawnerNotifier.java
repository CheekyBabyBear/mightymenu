package dev.nexus.client.modules.nexus;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.util.ChunkScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;

import java.util.HashSet;
import java.util.Set;

/** Notifies (toast + chat) when a mob or trial spawner loads in. */
public final class SpawnerNotifier extends Module {
    private final Set<BlockPos> known = new HashSet<>();
    private int timer;

    public SpawnerNotifier() { super("Spawner Notifier", "Alerts you to spawners in loaded chunks", Category.WORLD, true); }

    @Override protected void onEnable() { known.clear(); }

    @Override public void onTick() {
        if (!inWorld() || timer-- > 0) return;
        timer = 40;
        ChunkScanner.forEachBlockEntity(be -> {
            boolean trial = be instanceof TrialSpawnerBlockEntity;
            if (!(be instanceof SpawnerBlockEntity) && !trial) return;
            BlockPos pos = be.getBlockPos().immutable();
            if (!known.add(pos)) return;
            String what = trial ? "Trial spawner" : "Spawner";
            NexusClient.get().notifications().push(what + " found", ChunkScanner.fmt(pos), 0xFFB45CFF);
            mc.player.displayClientMessage(Component.literal("§d[Nexus] §f" + what + " at " + ChunkScanner.fmt(pos)), false);
        });
    }

    @Override public String info() { return String.valueOf(known.size()); }
}
