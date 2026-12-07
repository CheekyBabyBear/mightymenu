package dev.nexus.client.modules.normal;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.performance.PerfMonitor;

/**
 * Dynamic performance settings: watches the measured average FPS and, when it stays below your
 * target, gradually tightens entity culling distances and particle reduction (used by
 * {@link EntityCulling} and {@link ParticleLimiter}). When FPS recovers it relaxes again.
 * It never touches render distance or video settings.
 */
public final class AdaptiveQuality extends Module {
    private final NumberSetting target = add(new NumberSetting("Target FPS", "FPS to aim for", 60, 30, 240, 5));
    private float level; // 0 = full quality, 1 = most aggressive
    private int cooldown;

    public AdaptiveQuality() {
        super("Adaptive Quality", "Auto-tune culling and particles to hold a target FPS", Category.PERFORMANCE);
        dependsOn(EntityCulling.class);
        dependsOn(ParticleLimiter.class);
    }

    @Override public void onTick() {
        if (--cooldown > 0) return;
        cooldown = 20;
        double fps = PerfMonitor.avgFps();
        if (fps <= 0) return;
        double t = target.get();
        if (fps < t * 0.92) level = Math.min(1f, level + 0.1f);
        else if (fps > t * 1.15) level = Math.max(0f, level - 0.05f);
    }

    @Override protected void onDisable() { level = 0; }

    /** Multiplier for culling distances: 1.0 down to 0.4. */
    public double cullScale() { return 1.0 - 0.6 * level; }
    /** Minimum particle reduction %: 0 up to 85. */
    public double particleReduction() { return 85 * level; }
    @Override public String info() { return Math.round(level * 100) + "%"; }
}
