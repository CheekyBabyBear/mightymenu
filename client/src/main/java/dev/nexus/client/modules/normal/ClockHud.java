package dev.nexus.client.modules.normal;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class ClockHud extends TextHud {
    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("HH:mm");
    public ClockHud() { super("Clock", "Shows the real-world time", 0.005, 0.115); }
    @Override protected String text(boolean editor) { return LocalTime.now().format(F); }
}
