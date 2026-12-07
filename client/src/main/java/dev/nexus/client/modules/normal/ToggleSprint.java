package dev.nexus.client.modules.normal;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;

/** Keeps you sprinting while moving forward (same as holding the sprint key). */
public final class ToggleSprint extends Module {
    public ToggleSprint() { super("Toggle Sprint", "Sprint without holding the key", Category.UTILITY); }

    @Override public void onTick() {
        if (mc.player == null) return;
        if (mc.options.keyUp.isDown() && !mc.player.isShiftKeyDown() && !mc.player.horizontalCollision && mc.player.getFoodData().getFoodLevel() > 6) {
            mc.player.setSprinting(true);
        }
    }
}
