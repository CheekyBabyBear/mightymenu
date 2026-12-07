package dev.nexus.client.modules.normal;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.server.level.ParticleStatus;

/**
 * Performance helpers: caps FPS while the window is unfocused or minimised (saves
 * CPU/GPU and battery), and can force minimal particles and turn off entity shadows.
 * Original values are restored on disable.
 */
public final class Optimizer extends Module {
    private final BoolSetting unfocusedCap = add(new BoolSetting("Limit unfocused FPS", "Cap FPS when the game is in the background", true));
    private final NumberSetting unfocusedFps = add(new NumberSetting("Unfocused FPS", "FPS cap in the background", 15, 5, 60, 1));
    private final BoolSetting minimalParticles = add(new BoolSetting("Minimal particles", "Force the particle setting to Minimal", false));
    private final BoolSetting noShadows = add(new BoolSetting("No entity shadows", "Disable entity shadows", false));

    private Integer savedFps;
    private ParticleStatus savedParticles;
    private Boolean savedShadows;

    public Optimizer() { super("Optimizer", "FPS and resource savings", Category.PERFORMANCE); }

    public boolean shouldThrottle() { return isEnabled() && unfocusedCap.get() && !mc.isWindowActive(); }
    public int throttleFps() { return unfocusedFps.getInt(); }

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
        savedParticles = null; savedShadows = null; savedFps = null;
    }
}
