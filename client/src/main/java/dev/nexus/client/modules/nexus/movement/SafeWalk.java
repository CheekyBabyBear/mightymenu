package dev.nexus.client.modules.nexus.movement;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;

/** Stops you walking off edges as if sneaking, without slowing you (PlayerEdgeMixin). */
public final class SafeWalk extends Module {
    public SafeWalk() { super("Safe Walk", "Never fall off block edges", Category.MOVEMENT, true); }
}
