package dev.nexus.client.modules.nexus.movement;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;

/** Floats you up to the surface of water and lava and keeps you there (sneak to dive). */
public final class Jesus extends Module {
    public Jesus() { super("Water Walk", "Walk on the surface of water and lava", Category.MOVEMENT, true); }

    @Override public void onTick() {
        if (!inWorld() || mc.options.keyShift.isDown()) return;
        var p = mc.player;
        BlockPos feet = BlockPos.containing(p.getX(), p.getY() + 0.1, p.getZ());
        var fluid = mc.level.getFluidState(feet);
        if (fluid.isEmpty()) return;
        boolean surface = mc.level.getFluidState(feet.above()).isEmpty();
        var v = p.getDeltaMovement();
        if (surface) {
            double top = feet.getY() + fluid.getHeight(mc.level, feet);
            if (p.getY() < top) p.setDeltaMovement(v.x, Math.min(0.12, top - p.getY() + 0.02), v.z);
            else p.setDeltaMovement(v.x, Math.max(0, v.y), v.z);
            p.setOnGround(true);
            p.fallDistance = 0;
        } else if (fluid.is(FluidTags.WATER) || fluid.is(FluidTags.LAVA)) {
            p.setDeltaMovement(v.x, 0.11, v.z);
        }
    }
}
