package dev.nexus.client.module;

import dev.nexus.client.core.Edition;

import java.util.EnumSet;
import java.util.Set;

public enum Category {
    // NORMAL edition (also listed in NEXUS, but each edition keeps its own settings for them)
    HUD("HUD", "▣", EnumSet.of(Edition.NORMAL, Edition.NEXUS)),
    VISUAL("Visual", "✦", EnumSet.of(Edition.NORMAL, Edition.NEXUS)),
    PERFORMANCE("Performance", "⚡", EnumSet.of(Edition.NORMAL, Edition.NEXUS)),
    UTILITY("Utility", "✎", EnumSet.of(Edition.NORMAL, Edition.NEXUS)),
    // NEXUS edition only
    COMBAT("Combat", "⚔", EnumSet.of(Edition.NEXUS)),
    MOVEMENT("Movement", "➶", EnumSet.of(Edition.NEXUS)),
    PLAYER("Player", "☺", EnumSet.of(Edition.NEXUS)),
    RENDER("Render", "◉", EnumSet.of(Edition.NEXUS)),
    WORLD("World", "❖", EnumSet.of(Edition.NEXUS)),
    AUTOMATION("Automation", "⚙", EnumSet.of(Edition.NEXUS)),
    MISC("Misc", "☃", EnumSet.of(Edition.NEXUS));

    public final String display;
    /** Small glyph drawn in the sidebar (vanilla font covers these via its Unicode fallback). */
    public final String icon;
    public final Set<Edition> editions;

    Category(String display, String icon, Set<Edition> editions) {
        this.display = display;
        this.icon = icon;
        this.editions = editions;
    }
}
