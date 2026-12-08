package dev.nexus.client.compat;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

/** Adapter: small gameplay calls whose signatures differ between versions. */
public final class Gameplay {
    private Gameplay() {}

    /** Swings the main hand (arm animation, sent to the server like a vanilla swing). */
    public static void swingMainHand(Player player) { player.swing(InteractionHand.MAIN_HAND); }
}
