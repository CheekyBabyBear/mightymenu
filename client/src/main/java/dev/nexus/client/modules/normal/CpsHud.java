package dev.nexus.client.modules.normal;

import dev.nexus.client.util.ClickTracker;

public final class CpsHud extends TextHud {
    public CpsHud() { super("CPS", "Clicks per second (left | right)", 0.005, 0.15); }
    @Override protected String text(boolean editor) { return ClickTracker.left() + " | " + ClickTracker.right() + " CPS"; }
}
