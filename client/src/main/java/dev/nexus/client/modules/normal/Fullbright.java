package dev.nexus.client.modules.normal;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.ModeSetting;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Fullbright. "Gamma" boosts the lightmap through LightTextureMixin; "Night Vision"
 * applies a client-side night vision effect.
 */
public final class Fullbright extends Module {
    public final ModeSetting mode = add(new ModeSetting("Mode", "How brightness is raised", "Gamma", "Gamma", "Night Vision"));

    public Fullbright() { super("Fullbright", "See in the dark", Category.VISUAL); }

    public boolean gammaActive() { return isEnabled() && mode.is("Gamma"); }

    @Override public void onTick() {
        if (mc.player == null || !mode.is("Night Vision")) return;
        var cur = mc.player.getEffect(MobEffects.NIGHT_VISION);
        if (cur == null || cur.getDuration() < 220) {
            mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 420, 0, false, false, false));
        }
    }

    @Override protected void onDisable() {
        if (mc.player != null && mode.is("Night Vision")) mc.player.removeEffect(MobEffects.NIGHT_VISION);
    }

    @Override public String info() { return mode.get(); }
}
