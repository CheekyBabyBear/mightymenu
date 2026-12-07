package dev.nexus.client.core;

/**
 * The two editions of Nexus Client. They share one module manager but each edition
 * only exposes its own modules and keeps a completely separate configuration tree.
 */
public enum Edition {
    NORMAL("Normal", 0xFF5EC8FF, 0xFF4C7DFF),
    NEXUS("Nexus", 0xFFB45CFF, 0xFF00E1FF);

    public final String display;
    public final int accent;
    public final int accent2;

    Edition(String display, int accent, int accent2) {
        this.display = display;
        this.accent = accent;
        this.accent2 = accent2;
    }

    public static Edition parse(String s, Edition fallback) {
        if (s == null) return fallback;
        try {
            return valueOf(s.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
