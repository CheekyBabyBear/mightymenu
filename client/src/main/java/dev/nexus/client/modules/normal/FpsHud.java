package dev.nexus.client.modules.normal;

public final class FpsHud extends TextHud {
    public FpsHud() { super("FPS", "Shows frames per second", 0.005, 0.01); }
    @Override protected String text(boolean editor) { return mc.getFps() + " FPS"; }
}
