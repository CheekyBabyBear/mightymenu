package dev.nexus.client.compat;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/**
 * Adapter: the Nexus HUD layer plus the crosshair and scoreboard replacements. Fabric's
 * HudElementRegistry exists from 1.21.6; older versions use HudRenderCallback and mixins.
 */
public final class Hud {
    private Hud() {}

    /** Draws a HUD layer; partialTick is the game-time partial tick. */
    public interface Layer { void render(GuiGraphics g, float partialTick); }

    /** Draws instead of (or around) the vanilla element; run original to draw the vanilla one. */
    public interface Wrapper { void render(GuiGraphics g, float partialTick, Runnable original); }

    public static void register(Layer overlay, Wrapper crosshair, Wrapper scoreboard) {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("nexus", "hud"), (g, delta) -> overlay.render(g, partial(delta)));
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> crosshair.render(g, partial(delta), () -> original.render(g, delta)));
        HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, original -> (g, delta) -> scoreboard.render(g, partial(delta), () -> original.render(g, delta)));
    }

    private static float partial(DeltaTracker delta) { return delta.getGameTimeDeltaPartialTick(true); }
}
