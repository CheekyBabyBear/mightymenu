package dev.nexus.client.modules.nexus.movement;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;

/** Boosts horizontal speed on the tick you jump. */
public final class LongJump extends Module {
    private final NumberSetting boost = add(new NumberSetting("Boost", "Horizontal multiplier on jump", 1.8, 1.1, 4, 0.1));
    private final BoolSetting autoDisable = add(new BoolSetting("Disable on land", "Turn off after one jump", false));
    private boolean wasGround = true, jumped;

    public LongJump() { super("Long Jump", "Jump further", Category.MOVEMENT, true); }

    @Override public void onTick() {
        if (!inWorld()) return;
        var p = mc.player;
        if (wasGround && !p.onGround() && p.getDeltaMovement().y > 0.3 && mc.options.keyJump.isDown()) {
            var v = p.getDeltaMovement();
            p.setDeltaMovement(v.x * boost.get(), v.y, v.z * boost.get());
            jumped = true;
        }
        if (jumped && p.onGround() && !wasGround) { jumped = false; if (autoDisable.get()) setEnabled(false); }
        wasGround = p.onGround();
    }
}
