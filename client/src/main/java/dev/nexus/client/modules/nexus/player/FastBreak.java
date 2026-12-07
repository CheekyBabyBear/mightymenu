package dev.nexus.client.modules.nexus.player;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;

/** Removes the 5-tick pause between breaking one block and starting the next (MultiPlayerGameModeAccessor). */
public final class FastBreak extends Module {
    public FastBreak() { super("Fast Break", "No delay between mining blocks", Category.PLAYER, true); }

    @Override public void onTick() {
        if (mc.gameMode == null) return;
        var acc = (dev.nexus.client.mixin.MultiPlayerGameModeAccessor) mc.gameMode;
        if (acc.nexus$getDestroyDelay() > 0) acc.nexus$setDestroyDelay(0);
    }
}
