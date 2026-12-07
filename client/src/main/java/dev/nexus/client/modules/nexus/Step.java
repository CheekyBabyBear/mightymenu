package dev.nexus.client.modules.nexus;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class Step extends Module {
    private final NumberSetting height = add(new NumberSetting("Height", "Step height in blocks", 1.0, 0.6, 3.0, 0.1));
    private Double saved;

    public Step() { super("Step", "Step up full blocks", Category.MOVEMENT, true); }

    @Override public void onTick() {
        if (mc.player == null) return;
        var attr = mc.player.getAttribute(Attributes.STEP_HEIGHT);
        if (attr == null) return;
        if (saved == null) saved = attr.getBaseValue();
        attr.setBaseValue(height.get());
    }

    @Override protected void onDisable() {
        if (mc.player != null && saved != null) {
            var attr = mc.player.getAttribute(Attributes.STEP_HEIGHT);
            if (attr != null) attr.setBaseValue(saved);
        }
        saved = null;
    }
}
