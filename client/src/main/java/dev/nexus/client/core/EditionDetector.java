package dev.nexus.client.core;

import java.nio.file.Files;
import java.nio.file.Path;

/** Works out which edition the launcher started us in: -Dnexus.mode, then the marker file. */
public final class EditionDetector {
    private EditionDetector() {}

    public static Edition detect(Path gameDir) {
        String prop = System.getProperty("nexus.mode");
        if (prop != null) return Edition.parse(prop, Edition.NORMAL);
        Path marker = gameDir.resolve("nexus").resolve("launch-mode.txt");
        try {
            if (Files.isRegularFile(marker)) return Edition.parse(Files.readString(marker), Edition.NORMAL);
        } catch (Exception ignored) {
        }
        return Edition.NORMAL;
    }
}
