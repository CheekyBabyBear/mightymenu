package dev.nexus.client.modules.nexus;



import dev.nexus.client.compat.Client;
import dev.nexus.client.compat.Gameplay;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.concurrent.ThreadLocalRandom;

/** While the attack key is held, attacks entities at a randomised CPS. */
public final class AutoClicker extends Module {
    private final NumberSetting minCps = add(new NumberSetting("Min CPS", "Lowest clicks per second", 8, 1, 20, 1));
    private final NumberSetting maxCps = add(new NumberSetting("Max CPS", "Highest clicks per second", 12, 1, 20, 1));
    private long next;

    public AutoClicker() { super("Auto Clicker", "Clicks for you while attack is held", Category.COMBAT, true); }

    @Override public void onTick() {
        if (!inWorld() || Client.screen() != null || !mc.options.keyAttack.isDown()) return;
        long now = System.currentTimeMillis();
        if (now < next) return;
        double lo = Math.min(minCps.get(), maxCps.get()), hi = Math.max(minCps.get(), maxCps.get());
        double cps = lo + ThreadLocalRandom.current().nextDouble() * (hi - lo + 1e-9);
        next = now + (long) (1000 / cps);
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult eh && hit.getType() == HitResult.Type.ENTITY) {
            mc.gameMode.attack(mc.player, eh.getEntity());
        }
        Gameplay.swingMainHand(mc.player);
    }

    @Override public String info() { return minCps.getInt() + "-" + maxCps.getInt(); }
}
