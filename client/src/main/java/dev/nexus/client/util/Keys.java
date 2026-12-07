package dev.nexus.client.util;

import com.mojang.blaze3d.platform.InputConstants;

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
}
