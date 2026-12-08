package dev.nexus.client.compat;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.entity.player.Player;

/** 26.3: swings take an animation; like vanilla attacks, the swing itself is client-side. */
public final class Gameplay {
    private Gameplay() {}

    public static void swingMainHand(Player player) { player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false); }
}
