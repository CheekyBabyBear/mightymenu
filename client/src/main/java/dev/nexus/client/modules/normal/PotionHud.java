package dev.nexus.client.modules.normal;

import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

public final class PotionHud extends HudModule {
    public PotionHud() { super("Potion HUD", "Lists active effects with time left", 0.005, 0.3); }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        int y = 0, w = 60;
        if (mc.player != null) {
            for (MobEffectInstance e : mc.player.getActiveEffects()) {
                String name = e.getEffect().value().getDisplayName().getString();
                if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
                String time = MobEffectUtil.formatDuration(e, 1.0f, mc.level == null ? 20f : mc.level.tickRateManager().tickrate()).getString();
                int color = 0xFF000000 | e.getEffect().value().getColor();
                Render.text(g, name, 0, y, color);
                Render.text(g, time, Render.width(name) + 4, y, 0xFFB8B8C8);
                w = Math.max(w, Render.width(name) + 4 + Render.width(time));
                y += 10;
            }
        }
        if (y == 0) { Render.text(g, editor ? "Speed II 1:30" : "", 0, 0, 0xFF7CAFC2); y = 9; }
        width = w;
        height = y;
    }

    @Override public void onHud(GuiGraphics g, float d) {
        if (mc.player != null && !mc.player.getActiveEffects().isEmpty()) super.onHud(g, d);
    }
}
