package dev.nexus.client.modules.nexus.automation;

/** Automatic navigation: Baritone explores outward from where you are. */
public final class AutoExplore extends BaritoneModule {
    public AutoExplore() { super("Auto Explore", "Baritone walks outward to explore new chunks"); }

    @Override protected String command() { return "explore"; }
}
