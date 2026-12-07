package dev.nexus.client.modules.nexus.render;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.ColorSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.render.WorldRender;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Lines from your crosshair to players and (optionally) hostile mobs. */
public final class Tracers extends Module {
    private final BoolSetting players = add(new BoolSetting("Players", "Trace players", true));
    private final BoolSetting hostiles = add(new BoolSetting("Hostiles", "Trace hostile mobs", false));
    private final NumberSetting range = add(new NumberSetting("Range", "Max distance", 128, 16, 512, 16));
    private final ColorSetting playerColor = add(new ColorSetting("Player color", "Line colour for players", 0xFFE63946));
    private final ColorSetting friendColor = add(new ColorSetting("Friend color", "Line colour for friends", 0xFF2FBF71));
    private final ColorSetting mobColor = add(new ColorSetting("Mob color", "Line colour for mobs", 0xFFFFD166));

    public Tracers() {
        super("Tracers", "Draws lines to players and mobs", Category.RENDER, true);
        visualAdvantage();
    }

    @Override public void onWorldRender(WorldRenderContext ctx) {
        if (!inWorld()) return;
        var buf = WorldRender.lines(ctx);
        var o = WorldRender.tracerOrigin();
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        for (var e : mc.level.entitiesForRendering()) {
            if (e == mc.player || e.distanceTo(mc.player) > range.get()) continue;
            int c;
            if (e instanceof Player p) {
                if (!players.get()) continue;
                c = NexusClient.get().friends().isFriend(p.getGameProfile().name()) ? friendColor.get() : playerColor.get();
            } else if (e instanceof Enemy && hostiles.get()) c = mobColor.get();
            else continue;
            var pos = e.getPosition(pt);
            WorldRender.line(ctx, buf, o.x, o.y, o.z, pos.x, pos.y + e.getBbHeight() / 2, pos.z, c, 1.5f);
        }
    }
}
