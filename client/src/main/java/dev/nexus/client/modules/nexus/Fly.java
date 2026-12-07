package dev.nexus.client.modules.nexus;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.ModeSetting;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.world.phys.Vec3;

public final class Fly extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Flight method", "Abilities", "Abilities", "Velocity"));
    private final NumberSetting speed = add(new NumberSetting("Speed", "Flight speed", 1.0, 0.1, 5.0, 0.1));
    private boolean savedMayfly, savedFlying;
    private float savedSpeed;

    public Fly() { super("Fly", "Lets you fly", Category.MOVEMENT, true); }

    @Override protected void onEnable() {
        if (mc.player == null) return;
        var a = mc.player.getAbilities();
        savedMayfly = a.mayfly; savedFlying = a.flying; savedSpeed = a.getFlyingSpeed();
    }

    @Override public void onTick() {
        if (mc.player == null) return;
        var a = mc.player.getAbilities();
        if (mode.is("Abilities")) {
            a.mayfly = true;
            a.flying = true;
            a.setFlyingSpeed(0.05f * speed.getFloat());
        } else {
            double s = speed.get();
            Vec3 look = Vec3.ZERO;
            var o = mc.options;
            float yaw = (float) Math.toRadians(mc.player.getYRot());
            double fwd = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
            double str = (o.keyLeft.isDown() ? 1 : 0) - (o.keyRight.isDown() ? 1 : 0);
            double vy = (o.keyJump.isDown() ? 1 : 0) - (o.keyShift.isDown() ? 1 : 0);
            double x = (-Math.sin(yaw) * fwd + Math.cos(yaw) * str) * s;
            double z = (Math.cos(yaw) * fwd + Math.sin(yaw) * str) * s;
            mc.player.setDeltaMovement(x, vy * s * 0.6, z);
            mc.player.fallDistance = 0;
        }
    }

    @Override protected void onDisable() {
        if (mc.player == null) return;
        var a = mc.player.getAbilities();
        boolean creative = mc.player.isCreative() || mc.player.isSpectator();
        a.mayfly = creative || savedMayfly;
        a.flying = creative && savedFlying;
        a.setFlyingSpeed(savedSpeed == 0 ? 0.05f : savedSpeed);
    }

    @Override public String info() { return mode.get(); }
}
