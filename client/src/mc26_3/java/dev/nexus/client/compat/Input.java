package dev.nexus.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

/**
 * 26.3: Minecraft moved from GLFW to SDL. Key codes are SDL scancodes now, so saved keybinds
 * from 26.2 and older do not carry over (each Minecraft version has its own instance folder).
 */
public final class Input {
    private Input() {}

    public static final int KEY_ESCAPE = InputConstants.KEY_ESCAPE;
    public static final int KEY_BACKSPACE = InputConstants.KEY_BACKSPACE;
    public static final int KEY_ENTER = InputConstants.KEY_RETURN;
    /** SDL_SCANCODE_KP_ENTER (InputConstants has no constant for it). */
    public static final int KEY_KP_ENTER = 88;
    public static final int KEY_C = InputConstants.KEY_C;
    public static final int KEY_K = InputConstants.KEY_K;
    public static final int KEY_L = InputConstants.KEY_L;
    public static final int KEY_LEFT_ALT = InputConstants.KEY_LALT;
    public static final int KEY_RIGHT_SHIFT = InputConstants.KEY_RSHIFT;

    public static boolean isDown(int key) { return key >= 0 && InputConstants.isKeyDown(key); }

    public static String keyName(int key) {
        return InputConstants.Type.KEYBOARD.getOrCreate(key).getDisplayName().getString();
    }

    private static KeyMapping.Category category;

    public static KeyMapping keyMapping(String translationKey, int defaultKey) {
        if (category == null) category = KeyMapping.Category.register(net.minecraft.resources.Identifier.fromNamespaceAndPath("nexus", "nexus"));
        return new KeyMapping(translationKey, InputConstants.Type.KEYBOARD, defaultKey, category);
    }
}
