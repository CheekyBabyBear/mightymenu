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

    public interface Layer { void render(GuiGraphics g, DeltaTracker delta); }

    /** Draws instead of (or around) the vanilla element; call original to draw the vanilla one. */
    public interface Wrapper { void render(GuiGraphics g, DeltaTracker delta, Layer original); }

    public static void register(Layer overlay, Wrapper crosshair, Wrapper scoreboard) {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("nexus", "hud"), overlay::render);
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> crosshair.render(g, delta, original::render));
        HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, original -> (g, delta) -> scoreboard.render(g, delta, original::render));
    }
}
