package dev.nexus.client.modules.normal;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;

/**
 * Configurable particle reduction: drops a percentage of newly spawned particles and caps how
 * many can be added per tick. Big explosions and mob farms stop tanking FPS.
 */
public final class ParticleLimiter extends Module {
    private final NumberSetting reduction = add(new NumberSetting("Reduction %", "Share of new particles to skip", 50, 0, 95, 5));
    private final NumberSetting perTick = add(new NumberSetting("Max per tick", "Hard cap on particles added per game tick", 200, 20, 2000, 20));

    private int addedThisTick, dropped, shownDropped;
    private long acc;
    private int tickCounter;

    public ParticleLimiter() { super("Particle Limiter", "Reduce particles from explosions, farms and effects", Category.PERFORMANCE); }

    /** Returns true if this particle should be skipped. Called from ParticleEngine#add. */
    public boolean drop() {
        double red = reduction.get();
        AdaptiveQuality aq = NexusClient.get().modules().get(AdaptiveQuality.class);
        if (aq.isEnabled()) red = Math.max(red, aq.particleReduction());
        if (addedThisTick >= perTick.getInt()) { dropped++; return true; }
        // deterministic spread instead of Random: keeps every N-th particle
        acc += 100;
        if (acc >= 100 * 100) acc -= 100 * 100;
        boolean skip = (acc / 100) % 100 < red;
        if (skip) { dropped++; return true; }
        addedThisTick++;
        return false;
    }

    @Override public void onTick() {
        addedThisTick = 0;
        if (++tickCounter >= 20) { tickCounter = 0; shownDropped = dropped; dropped = 0; }
    }

    @Override public String info() { return shownDropped + "/s"; }
}
