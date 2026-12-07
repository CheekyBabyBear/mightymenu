package dev.nexus.client.modules.nexus.movement;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;

/** Sprints in every direction, and keeps sprinting while hungry is not blocking it. */
public final class OmniSprint extends Module {
    public OmniSprint() { super("Omni Sprint", "Sprint in every direction", Category.MOVEMENT, true); }

    @Override public void onTick() {
        if (!inWorld()) return;
        var p = mc.player;
        var mv = p.input.getMoveVector();
        if ((mv.x != 0 || mv.y != 0) && !p.isShiftKeyDown() && p.getFoodData().getFoodLevel() > 6 && !p.horizontalCollision) p.setSprinting(true);
    }
}
