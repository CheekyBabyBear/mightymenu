package dev.nexus.client.performance;

/** Last time the player touched the mouse or keyboard (fed by input mixins), for idle FPS limiting. */
public final class InputActivity {
    private static volatile long last = System.currentTimeMillis();

    private InputActivity() {}

    public static void touch() { last = System.currentTimeMillis(); }

    public static long idleMillis() { return System.currentTimeMillis() - last; }
}
