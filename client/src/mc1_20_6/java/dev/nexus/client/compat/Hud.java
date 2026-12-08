package dev.nexus.client.compat;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.gui.GuiGraphics;

/** 1.20.6 and older: HudRenderCallback passes the partial tick directly (there is no DeltaTracker yet). */
public final class Hud {
    private Hud() {}

    public interface Layer { void render(GuiGraphics g, float partialTick); }

    public interface Wrapper { void render(GuiGraphics g, float partialTick, Runnable original); }

    public static Wrapper crosshair = (g, t, original) -> original.run();
    public static Wrapper scoreboard = (g, t, original) -> original.run();

    public static void register(Layer overlay, Wrapper crosshairWrapper, Wrapper scoreboardWrapper) {
        HudRenderCallback.EVENT.register(overlay::render);
        crosshair = crosshairWrapper;
        scoreboard = scoreboardWrapper;
    }
}
