package dev.nexus.client.compat;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** 26.2+: screens live on Minecraft.gui, the HUD on Minecraft.gui.hud, the camera is GameRenderer#mainCamera. */
public final class Client {
    private Client() {}

    private static Minecraft mc() { return Minecraft.getInstance(); }

    public static Screen screen() { return mc().gui.screen(); }

    public static void setScreen(Screen screen) { mc().gui.setScreen(screen); }

    public static boolean hudHidden() { return mc().gui.hud.isHidden(); }

    public static Camera camera() { return mc().gameRenderer.mainCamera(); }
}
