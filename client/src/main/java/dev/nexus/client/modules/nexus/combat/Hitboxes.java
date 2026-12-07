package dev.nexus.client.modules.nexus.combat;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.ColorSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.render.WorldRender;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Draws entity hitboxes (like F3+B, but filtered and coloured). Visual only. */
public final class Hitboxes extends Module {
    private final BoolSetting playersOnly = add(new BoolSetting("Players only", "Only draw player hitboxes", true));
    private final NumberSetting range = add(new NumberSetting("Range", "Max distance", 24, 4, 64, 1));
    private final ColorSetting color = add(new ColorSetting("Color", "Box colour", 0xFFFFFFFF));

    public Hitboxes() { super("Hitboxes", "Draws hitboxes around nearby entities", Category.COMBAT, false); }

    @Override public void onWorldRender(WorldRenderContext ctx) {
        if (!inWorld()) return;
        var buf = WorldRender.lines(ctx);
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        for (var e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof LivingEntity) || (playersOnly.get() && !(e instanceof Player))) continue;
            if (e.distanceTo(mc.player) > range.get()) continue;
            var off = e.getPosition(pt).subtract(e.position());
            WorldRender.box(ctx, buf, e.getBoundingBox().move(off), color.get(), 1.5f);
        }
    }
}
