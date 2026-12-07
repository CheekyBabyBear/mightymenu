package dev.nexus.client.module;

import dev.nexus.client.core.Edition;

import java.util.EnumSet;
import java.util.Set;

public enum Category {
    // NORMAL edition
    HUD("HUD", EnumSet.of(Edition.NORMAL, Edition.NEXUS)),
    VISUAL("Visual", EnumSet.of(Edition.NORMAL, Edition.NEXUS)),
    PERFORMANCE("Performance", EnumSet.of(Edition.NORMAL, Edition.NEXUS)),
    UTILITY("Utility", EnumSet.of(Edition.NORMAL, Edition.NEXUS)),
    // NEXUS edition only
    COMBAT("Combat", EnumSet.of(Edition.NEXUS)),
    MOVEMENT("Movement", EnumSet.of(Edition.NEXUS)),
    RENDER("Render", EnumSet.of(Edition.NEXUS)),
    WORLD("World", EnumSet.of(Edition.NEXUS)),
    PLAYER("Player", EnumSet.of(Edition.NEXUS)),
    MISC("Misc", EnumSet.of(Edition.NEXUS));

    public final String display;
    public final Set<Edition> editions;

    Category(String display, Set<Edition> editions) {
        this.display = display;
        this.editions = editions;
    }
}
