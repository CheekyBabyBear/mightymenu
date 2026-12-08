package dev.nexus.client.compat;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.gui.GuiGraphics;

/**
 * 1.21.5 and older: no HudElementRegistry. The Nexus layer uses HudRenderCallback; the crosshair
 * and scoreboard wrappers are called from GuiHudMixin around the vanilla methods.
 */
public final class Hud {
    private Hud() {}

    public interface Layer { void render(GuiGraphics g, float partialTick); }

    public interface Wrapper { void render(GuiGraphics g, float partialTick, Runnable original); }

    public static Wrapper crosshair = (g, t, original) -> original.run();
    public static Wrapper scoreboard = (g, t, original) -> original.run();

    public static void register(Layer overlay, Wrapper crosshairWrapper, Wrapper scoreboardWrapper) {
        HudRenderCallback.EVENT.register((g, delta) -> overlay.render(g, delta.getGameTimeDeltaPartialTick(true)));
        crosshair = crosshairWrapper;
        scoreboard = scoreboardWrapper;
    }
}
