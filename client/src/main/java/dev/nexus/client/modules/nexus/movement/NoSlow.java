package dev.nexus.client.modules.nexus.movement;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;

/** Keeps full walking speed while eating, drinking, blocking or drawing a bow (LocalPlayerMixin). */
public final class NoSlow extends Module {
    public NoSlow() { super("No Slow", "No slowdown while using items", Category.MOVEMENT, true); }
}
