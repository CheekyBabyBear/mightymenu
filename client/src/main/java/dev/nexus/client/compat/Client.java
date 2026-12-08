package dev.nexus.client.compat;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Adapter: screens, HUD visibility and the main camera, which moved around between versions. */
public final class Client {
    private Client() {}

    private static Minecraft mc() { return Minecraft.getInstance(); }

    /** The open screen, or null in game. */
    public static Screen screen() { return mc().screen; }

    public static void setScreen(Screen screen) { mc().setScreen(screen); }

    /** True when the player hid the HUD (F1). */
    public static boolean hudHidden() { return mc().options.hideGui; }

    public static Camera camera() { return mc().gameRenderer.getMainCamera(); }
}
