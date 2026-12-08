package dev.nexus.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Adapter: keyboard input. Key codes are whatever the running Minecraft version uses
 * (GLFW key codes up to 26.2, SDL scancodes from 26.3), so modules only use these constants.
 * Each version that differs replaces this file in its overlay.
 */
public final class Input {
    private Input() {}

    public static final int KEY_ESCAPE = GLFW.GLFW_KEY_ESCAPE;
    public static final int KEY_BACKSPACE = GLFW.GLFW_KEY_BACKSPACE;
    public static final int KEY_ENTER = GLFW.GLFW_KEY_ENTER;
    public static final int KEY_KP_ENTER = GLFW.GLFW_KEY_KP_ENTER;
    public static final int KEY_C = GLFW.GLFW_KEY_C;
    public static final int KEY_K = GLFW.GLFW_KEY_K;
    public static final int KEY_L = GLFW.GLFW_KEY_L;
    public static final int KEY_LEFT_ALT = GLFW.GLFW_KEY_LEFT_ALT;
    public static final int KEY_RIGHT_SHIFT = GLFW.GLFW_KEY_RIGHT_SHIFT;

    /** True while the key is physically held. */
    public static boolean isDown(int key) {
        Minecraft mc = Minecraft.getInstance();
        return key >= 0 && mc.getWindow() != null && InputConstants.isKeyDown(mc.getWindow(), key);
    }

    /** Localised name of a keyboard key. */
    public static String keyName(int key) {
        return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
    }

    private static KeyMapping.Category category;

    /** A keyboard key mapping in the "Nexus Client" category (register it with Fabric's key mapping helper). */
    public static KeyMapping keyMapping(String translationKey, int defaultKey) {
        if (category == null) category = KeyMapping.Category.register(net.minecraft.resources.Identifier.fromNamespaceAndPath("nexus", "nexus"));
        return new KeyMapping(translationKey, InputConstants.Type.KEYSYM, defaultKey, category);
    }
}
