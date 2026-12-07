package dev.nexus.client.modules.nexus;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;

public final class Spider extends Module {
    private final NumberSetting speed = add(new NumberSetting("Climb speed", "Upward speed against walls", 0.2, 0.05, 1.0, 0.05));

    public Spider() { super("Spider", "Climb walls", Category.MOVEMENT, true); }

    @Override public void onTick() {
        if (mc.player == null || !mc.player.horizontalCollision) return;
        var v = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(v.x, mc.player.isShiftKeyDown() ? 0 : speed.get(), v.z);
        mc.player.fallDistance = 0;
    }
}
