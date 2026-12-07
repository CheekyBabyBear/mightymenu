package dev.nexus.client.core;

/**
 * The two modes of Nexus Client. They share one module manager but each mode only exposes
 * its own modules and keeps a completely separate configuration tree (profiles, keybinds,
 * HUD layout, GUI layout and client settings).
 *
 * <p>Accent colours follow the Christmas theme: Normal is evergreen, Nexus is holly red.</p>
 */
public enum Edition {
    NORMAL("Normal", 0xFF2FBF71, 0xFF1A8F55),
    NEXUS("Nexus", 0xFFE63946, 0xFFB3122E);

    public final String display;
    public final int accent;
    public final int accent2;

    Edition(String display, int accent, int accent2) {
        this.display = display;
        this.accent = accent;
        this.accent2 = accent2;
    }

    public Edition other() { return this == NORMAL ? NEXUS : NORMAL; }

    public static Edition parse(String s, Edition fallback) {
        if (s == null) return fallback;
        try {
            return valueOf(s.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
