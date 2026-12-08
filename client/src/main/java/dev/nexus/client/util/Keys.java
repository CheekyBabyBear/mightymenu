package dev.nexus.client.util;



import dev.nexus.client.compat.Client;
import dev.nexus.client.compat.Input;
import net.minecraft.client.Minecraft;

public final class Keys {
    private Keys() {}

    public static String name(int key) {
        if (key < 0) return "None";
        try {
            return Input.keyName(key);
        } catch (Exception e) {
            return "Key " + key;
        }
    }

    /** True while a keyboard key is physically held (and no screen is open). */
    public static boolean held(int key) {
        Minecraft mc = Minecraft.getInstance();
        return key >= 0 && Client.screen() == null && mc.getWindow() != null && Input.isDown(key);
    }
}
