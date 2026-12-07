package dev.nexus.client.util;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

public final class Keys {
    private Keys() {}

    public static String name(int key) {
        if (key < 0) return "None";
        try {
            return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
        } catch (Exception e) {
            return "Key " + key;
        }
    }

    /** True while a keyboard key is physically held (and no screen is open). */
    public static boolean held(int key) {
        Minecraft mc = Minecraft.getInstance();
        return key >= 0 && mc.screen == null && mc.getWindow() != null && InputConstants.isKeyDown(mc.getWindow(), key);
    }
}
