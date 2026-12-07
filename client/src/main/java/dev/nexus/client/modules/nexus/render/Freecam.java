package dev.nexus.client.modules.nexus.render;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.world.phys.Vec3;

/**
 * Detaches the camera and lets you fly it around while your player stays put. Movement keys and
 * the mouse drive the camera (FreecamInputMixin, EntityTurnMixin, CameraMixin). Server-side your
 * player does not move.
 */
public final class Freecam extends Module {
    private final NumberSetting speed = add(new NumberSetting("Speed", "Blocks per tick", 0.8, 0.1, 5, 0.1));
    private Vec3 pos = Vec3.ZERO, prevPos = Vec3.ZERO;
    private float yaw, pitch;

    public Freecam() {
        super("Freecam", "Fly the camera away from your body", Category.RENDER, true);
        visualAdvantage();
        note("Can see through walls if you fly into them.");
    }

    @Override protected void onEnable() {
        if (!inWorld()) { setEnabled(false, false); return; }
        pos = prevPos = mc.player.getEyePosition();
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();
    }

    public boolean active() { return isEnabled() && mc.player != null; }

    public void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = Math.max(-90, Math.min(90, pitch + (float) dy * 0.15f));
    }

    @Override public void onTick() {
        if (!active()) return;
        prevPos = pos;
        var o = mc.options;
        double f = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
        double s = (o.keyLeft.isDown() ? 1 : 0) - (o.keyRight.isDown() ? 1 : 0);
        double u = (o.keyJump.isDown() ? 1 : 0) - (o.keyShift.isDown() ? 1 : 0);
        double rad = Math.toRadians(yaw);
        double sp = speed.get() * (o.keySprint.isDown() ? 2 : 1);
        double dx = (-Math.sin(rad) * f + Math.cos(rad) * s) * sp, dz = (Math.cos(rad) * f + Math.sin(rad) * s) * sp;
        pos = pos.add(dx, u * sp, dz);
    }

    public Vec3 position(float partial) { return prevPos.lerp(pos, partial); }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
}
