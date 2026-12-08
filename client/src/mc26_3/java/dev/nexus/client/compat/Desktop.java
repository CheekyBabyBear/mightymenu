package dev.nexus.client.compat;

import com.mojang.blaze3d.Blaze3D;

import java.net.URI;
import java.nio.file.Path;

/** 26.3: opening paths moved to Blaze3D, and the TinyFD file picker library is no longer shipped. */
public final class Desktop {
    private Desktop() {}

    public static void openPath(Path path) { Blaze3D.openPath(path); }

    public static void openUri(String uri) { Blaze3D.openUri(URI.create(uri)); }

    public static String pickFile(String title, String pattern, String description) {
        throw new UnsupportedOperationException("No file picker on Minecraft 26.3");
    }
}
