package dev.nexus.client.modules.nexus;



import dev.nexus.client.compat.Client;
import dev.nexus.client.compat.Gameplay;
import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Attacks the entity under the crosshair when the attack cooldown is ready. */
public final class Triggerbot extends Module {
    private final NumberSetting cooldown = add(new NumberSetting("Cooldown", "Attack charge required (1 = full)", 1.0, 0.1, 1.0, 0.05));
    private final BoolSetting players = add(new BoolSetting("Players", "Attack players", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", "Attack other living entities", true));
    private final BoolSetting ignoreFriends = add(new BoolSetting("Ignore friends", "Never attack friends", true));
    private final NumberSetting delay = add(new NumberSetting("Reaction ticks", "Ticks to wait after acquiring a target", 1, 0, 10, 1));
    private Entity lastTarget;
    private int seen;

    public Triggerbot() { super("Triggerbot", "Attacks what you aim at", Category.COMBAT, true); }

    public static boolean validTarget(Entity e, boolean players, boolean mobs, boolean ignoreFriends) {
        if (!(e instanceof LivingEntity le) || !le.isAlive() || le.isDeadOrDying()) return false;
        if (e instanceof Player p) {
            if (!players) return false;
            if (ignoreFriends && NexusClient.get().friends().isFriend(p.getGameProfile().name())) return false;
            return true;
        }
        return mobs;
    }

    @Override public void onTick() {
        if (!inWorld() || Client.screen() != null || mc.gameMode == null) return;
        Entity t = mc.crosshairPickEntity;
        if (!validTarget(t, players.get(), mobs.get(), ignoreFriends.get())) { lastTarget = null; seen = 0; return; }
        if (t != lastTarget) { lastTarget = t; seen = 0; }
        if (seen++ < delay.getInt()) return;
        if (mc.player.getAttackStrengthScale(0.5f) < cooldown.getFloat()) return;
        mc.gameMode.attack(mc.player, t);
        Gameplay.swingMainHand(mc.player);
    }
}
