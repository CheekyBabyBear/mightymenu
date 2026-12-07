package dev.nexus.client.modules.nexus;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;

public final class Speed extends Module {
    private final NumberSetting multiplier = add(new NumberSetting("Multiplier", "Ground speed multiplier", 1.3, 1.0, 3.0, 0.05));
    private final BoolSetting autoJump = add(new BoolSetting("Bunny hop", "Jump automatically while moving", false));

    public Speed() { super("Speed", "Move faster on the ground", Category.MOVEMENT, true); }

    @Override public void onTick() {
        if (mc.player == null) return;
        var p = mc.player;
        boolean moving = p.input.hasForwardImpulse() || mc.options.keyLeft.isDown() || mc.options.keyRight.isDown() || mc.options.keyDown.isDown();
        if (!moving || !p.onGround() || p.isInWater()) return;
        if (autoJump.get()) p.jumpFromGround();
        var v = p.getDeltaMovement();
        double m = multiplier.get();
        double h = Math.sqrt(v.x * v.x + v.z * v.z);
        if (h > 0.6) return; // don't compound
        p.setDeltaMovement(v.x * m, v.y, v.z * m);
    }

    @Override public String info() { return String.format(java.util.Locale.ROOT, "%.1fx", multiplier.get()); }
}
