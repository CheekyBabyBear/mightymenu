package dev.nexus.client.compat;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;

/**
 * 1.21.5 and older: no HudElementRegistry. The Nexus layer uses HudRenderCallback; the crosshair
 * and scoreboard wrappers are called from GuiHudMixin around the vanilla methods.
 */
public final class Hud {
    private Hud() {}

    public interface Layer { void render(GuiGraphics g, DeltaTracker delta); }

    public interface Wrapper { void render(GuiGraphics g, DeltaTracker delta, Layer original); }

    public static Wrapper crosshair = (g, d, original) -> original.render(g, d);
    public static Wrapper scoreboard = (g, d, original) -> original.render(g, d);

    public static void register(Layer overlay, Wrapper crosshairWrapper, Wrapper scoreboardWrapper) {
        HudRenderCallback.EVENT.register(overlay::render);
        crosshair = crosshairWrapper;
        scoreboard = scoreboardWrapper;
    }
}
