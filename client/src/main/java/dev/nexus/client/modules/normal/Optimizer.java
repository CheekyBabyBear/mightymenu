package dev.nexus.client.modules.normal;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.performance.InputActivity;
import net.minecraft.server.level.ParticleStatus;

/**
 * Dynamic FPS (inspired by the Dynamic FPS mod): lowers the frame cap while the window is in
 * the background, minimised, or you have been idle for a while, which saves CPU/GPU power and
 * heat without touching gameplay. Can also force minimal particles and turn off entity shadows.
 * Original option values are restored on disable.
 */
public final class Optimizer extends Module {
    private final BoolSetting unfocusedCap = add(new BoolSetting("Limit unfocused FPS", "Cap FPS when the game is in the background", true));
    private final NumberSetting unfocusedFps = add(new NumberSetting("Unfocused FPS", "FPS cap in the background", 15, 1, 60, 1));
    private final BoolSetting idleCap = add(new BoolSetting("Limit when idle", "Cap FPS after no mouse/keyboard input for a while", true));
    private final NumberSetting idleSeconds = add(new NumberSetting("Idle after (s)", "Seconds without input before limiting", 90, 15, 600, 15));
    private final NumberSetting idleFps = add(new NumberSetting("Idle FPS", "FPS cap while idle", 30, 5, 120, 5));
    private final BoolSetting minimalParticles = add(new BoolSetting("Minimal particles", "Force the particle setting to Minimal", false));
    private final BoolSetting noShadows = add(new BoolSetting("No entity shadows", "Disable entity shadows", false));

    private ParticleStatus savedParticles;
    private Boolean savedShadows;

    public Optimizer() { super("Dynamic FPS", "Lower FPS cap in the background or when idle, saves power", Category.PERFORMANCE); }

    public boolean shouldThrottle() { return isEnabled() && throttleFps() < Integer.MAX_VALUE; }

    public int throttleFps() {
        int cap = Integer.MAX_VALUE;
        if (unfocusedCap.get() && !mc.isWindowActive()) cap = Math.min(cap, unfocusedFps.getInt());
        if (idleCap.get() && InputActivity.idleMillis() > idleSeconds.get() * 1000) cap = Math.min(cap, idleFps.getInt());
        return cap;
    }

    @Override public String info() {
        int c = throttleFps();
        return c == Integer.MAX_VALUE ? null : c + " cap";
    }

    @Override public void onTick() {
        var o = mc.options;
        if (minimalParticles.get()) {
            if (savedParticles == null) savedParticles = o.particles().get();
            o.particles().set(ParticleStatus.MINIMAL);
        } else if (savedParticles != null) { o.particles().set(savedParticles); savedParticles = null; }
        if (noShadows.get()) {
            if (savedShadows == null) savedShadows = o.entityShadows().get();
            o.entityShadows().set(false);
        } else if (savedShadows != null) { o.entityShadows().set(savedShadows); savedShadows = null; }
    }

    @Override protected void onDisable() {
        var o = mc.options;
        if (savedParticles != null) o.particles().set(savedParticles);
        if (savedShadows != null) o.entityShadows().set(savedShadows);
        savedParticles = null; savedShadows = null;
    }
}
