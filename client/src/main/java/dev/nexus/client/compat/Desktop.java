package dev.nexus.client.compat;

import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;

/** Adapter: opening folders/links and the native file picker. */
public final class Desktop {
    private Desktop() {}

    public static void openPath(Path path) { Util.getPlatform().openPath(path); }

    public static void openUri(String uri) { Util.getPlatform().openUri(uri); }

    /**
     * Native "open file" dialog. Returns the picked path, null when cancelled.
     * Throws when this version has no file picker.
     */
    public static String pickFile(String title, String pattern, String description) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            filters.put(stack.UTF8(pattern)).flip();
            return TinyFileDialogs.tinyfd_openFileDialog(title, "", filters, description, false);
        }
    }
}
