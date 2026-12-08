package dev.nexus.client.modules.nexus;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;

/** 1.20.4 and older: step height is Entity#maxUpStep (the STEP_HEIGHT attribute arrived in 1.20.5). */
public final class Step extends Module {
    private final NumberSetting height = add(new NumberSetting("Height", "Step height in blocks", 1.0, 0.6, 3.0, 0.1));
    private Float saved;

    public Step() { super("Step", "Step up full blocks", Category.MOVEMENT, true); }

    @Override public void onTick() {
        if (mc.player == null) return;
        if (saved == null) saved = mc.player.maxUpStep();
        mc.player.setMaxUpStep(height.get().floatValue());
    }

    @Override protected void onDisable() {
        if (mc.player != null && saved != null) mc.player.setMaxUpStep(saved);
        saved = null;
    }
}
