package dev.nexus.client.modules.normal;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;

/**
 * Press sneak once to start sneaking, again to stop. Uses Minecraft's own accessibility
 * "Sneak: Toggle" option, so it behaves exactly like vanilla; your previous setting is restored.
 */
public final class ToggleSneak extends Module {
    private Boolean saved;

    public ToggleSneak() { super("Toggle Sneak", "Tap sneak to toggle it instead of holding", Category.UTILITY); }

    @Override protected void onEnable() {
        saved = mc.options.toggleCrouch().get();
        mc.options.toggleCrouch().set(true);
    }

    @Override protected void onDisable() {
        if (saved != null) mc.options.toggleCrouch().set(saved);
        saved = null;
    }

    @Override public String info() { return mc.player != null && mc.player.isShiftKeyDown() ? "Sneaking" : null; }
}
