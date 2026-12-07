package dev.nexus.client.modules.normal;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;

/** Tab list with exact ping numbers (colour-coded) instead of signal bars. */
public final class BetterTabList extends Module {
    private final BoolSetting numericPing = add(new BoolSetting("Numeric ping", "Show ping in ms instead of bars", true));

    public BetterTabList() { super("Better Tab List", "Exact ping numbers in the player list", Category.HUD); }

    /** Called from PlayerTabOverlayMixin; returns true when it drew the ping itself. */
    public boolean drawPing(GuiGraphics g, int width, int x, int y, PlayerInfo info) {
        if (!numericPing.get()) return false;
        int ping = info.getLatency();
        int color = ping < 0 ? 0xFF8A8A8A : ping < 80 ? 0xFF55FF77 : ping < 150 ? 0xFFF2C14E : ping < 300 ? 0xFFFF9F43 : 0xFFFF5470;
        String s = ping < 0 ? "?" : ping + "";
        var font = mc.font;
        g.drawString(font, s, x + width - font.width(s) - 1, y, color, true);
        return true;
    }
}
