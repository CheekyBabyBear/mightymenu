package dev.nexus.client.module;

/**
 * How a module relates to multiplayer server rules. Shown as a badge in the ClickGUI and
 * in the module list so players always know what they are turning on.
 */
public enum Compat {
    /** Only changes what you see or adds information already available to you (HUDs, zoom, FPS). */
    CLIENT_SIDE("Client-side", 0xFF7BD88F, "Visual/QoL only. Safe on any server."),
    /** Displays information about the world that vanilla hides (ESP, finders). Allowed on many servers, banned on some. */
    VISUAL_ADVANTAGE("Visual advantage", 0xFFF2C14E, "Shows information vanilla hides. Check the server's rules."),
    /** Changes how you move, fight or interact. Runs in singleplayer or on servers you mark as allowed. */
    MAY_BREAK_RULES("May break server rules", 0xFFE63946, "Changes gameplay. Only runs in singleplayer or on servers you allow.");

    public final String label;
    public final int color;
    public final String explanation;

    Compat(String label, int color, String explanation) {
        this.label = label;
        this.color = color;
        this.explanation = explanation;
    }
}
