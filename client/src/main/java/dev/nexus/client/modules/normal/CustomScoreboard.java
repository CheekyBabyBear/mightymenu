package dev.nexus.client.modules.normal;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Scoreboard sidebar controls: hide it, scale it, or move it. Applied by wrapping the vanilla
 * scoreboard HUD element (registered in NexusClient), so server scoreboards still update normally.
 */
public final class CustomScoreboard extends Module {
    private final BoolSetting hide = add(new BoolSetting("Hide", "Hide the sidebar completely", false));
    private final NumberSetting scale = add(new NumberSetting("Scale", "Sidebar size", 0.85, 0.4, 1.5, 0.05));
    private final NumberSetting offsetX = add(new NumberSetting("Offset X", "Move left (negative) or right", 0, -400, 0, 1));
    private final NumberSetting offsetY = add(new NumberSetting("Offset Y", "Move up (negative) or down", 0, -200, 200, 1));

    public CustomScoreboard() { super("Custom Scoreboard", "Hide, scale or move the scoreboard sidebar", Category.HUD); }

    /** Returns false if the scoreboard should not be drawn; otherwise pushes the transform (caller pops). */
    public boolean begin(GuiGraphics g) {
        if (hide.get()) return false;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        float s = scale.getFloat();
        g.pose().pushMatrix();
        g.pose().translate(w + offsetX.getFloat(), h / 2f + offsetY.getFloat());
        g.pose().scale(s, s);
        g.pose().translate(-w, -h / 2f);
        return true;
    }

    public void end(GuiGraphics g) { g.pose().popMatrix(); }
}
