package dev.nexus.client.modules.nexus.combat;


import dev.nexus.client.compat.Client;
import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Gently pulls your aim toward the nearest target inside a cone while you hold attack. */
public final class AimAssist extends Module {
    private final NumberSetting range = add(new NumberSetting("Range", "Max target distance", 4.5, 2, 8, 0.1));
    private final NumberSetting fov = add(new NumberSetting("FOV", "Cone around your crosshair (degrees)", 45, 5, 180, 1));
    private final NumberSetting strength = add(new NumberSetting("Strength", "How fast aim moves per tick (degrees)", 3, 0.5, 15, 0.5));
    private final BoolSetting onlyAttacking = add(new BoolSetting("Only while attacking", "Only assist while the attack key is held", true));
    private final BoolSetting players = add(new BoolSetting("Players", "Target players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", "Target hostile mobs", false));
    private final BoolSetting vertical = add(new BoolSetting("Vertical", "Also adjust pitch", false));

    public AimAssist() { super("Aim Assist", "Smoothly helps your aim toward nearby targets", Category.COMBAT, true); }

    @Override public void onTick() {
        if (!inWorld() || Client.screen() != null) return;
        if (onlyAttacking.get() && !mc.options.keyAttack.isDown()) return;
        var p = mc.player;
        LivingEntity best = null;
        double bestAngle = fov.get() / 2;
        for (var e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity le) || e == p || !le.isAlive() || le.isInvisible()) continue;
            if (e instanceof Player pl) { if (!players.get() || NexusClient.get().friends().isFriend(pl.getGameProfile().name())) continue; }
            else if (!(e instanceof Mob m && m instanceof net.minecraft.world.entity.monster.Enemy) || !mobs.get()) continue;
            if (p.distanceTo(e) > range.get()) continue;
            float[] rot = rotationTo(le.getBoundingBox().getCenter());
            double diff = Math.abs(Mth.wrapDegrees(rot[0] - p.getYRot()));
            if (diff < bestAngle) { bestAngle = diff; best = le; }
        }
        if (best == null) return;
        float[] rot = rotationTo(best.getBoundingBox().getCenter());
        float step = strength.getFloat();
        p.setYRot(p.getYRot() + Mth.clamp(Mth.wrapDegrees(rot[0] - p.getYRot()), -step, step));
        if (vertical.get()) p.setXRot(Mth.clamp(p.getXRot() + Mth.clamp(rot[1] - p.getXRot(), -step, step), -90, 90));
    }

    private float[] rotationTo(Vec3 target) {
        Vec3 eye = mc.player.getEyePosition();
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        return new float[]{(float) (Math.toDegrees(Math.atan2(dz, dx)) - 90), (float) -Math.toDegrees(Math.atan2(dy, h))};
    }
}
