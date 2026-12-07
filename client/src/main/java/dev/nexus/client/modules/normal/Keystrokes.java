package dev.nexus.client.modules.normal;

import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.util.ClickTracker;
import dev.nexus.client.util.Render;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;

public final class Keystrokes extends HudModule {
    private final BoolSetting mouse = add(new BoolSetting("Mouse buttons", "Show LMB/RMB with CPS", true));
    private final BoolSetting space = add(new BoolSetting("Space bar", "Show the jump key", true));
    private final float[] glow = new float[7];

    public Keystrokes() {
        super("Keystrokes", "Shows movement keys and clicks", 0.005, 0.6);
        background.set(false);
    }

    private void key(GuiGraphics g, int i, KeyMapping k, String label, int x, int y, int w, int h) {
        boolean down = k.isDown();
        glow[i] = Render.approach(glow[i], down ? 1f : 0f, 0.35f);
        int bg = Render.lerpColor(0xA0101016, Render.withAlpha(dev.nexus.client.NexusClient.get().accent(), 0xD0), glow[i]);
        Render.roundRect(g, x, y, x + w, y + h, 3, bg);
        Render.textCentered(g, label, x + w / 2, y + (h - 8) / 2, down ? 0xFF000000 | 0xFFFFFF : 0xFFE0E0F0);
    }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        var o = mc.options;
        int s = 22, gap = 2;
        key(g, 0, o.keyUp, "W", s + gap, 0, s, s);
        key(g, 1, o.keyLeft, "A", 0, s + gap, s, s);
        key(g, 2, o.keyDown, "S", s + gap, s + gap, s, s);
        key(g, 3, o.keyRight, "D", 2 * (s + gap), s + gap, s, s);
        int y = 2 * (s + gap);
        int full = 3 * s + 2 * gap;
        if (mouse.get()) {
            int half = (full - gap) / 2;
            key(g, 4, o.keyAttack, "LMB " + ClickTracker.left(), 0, y, half, 16);
            key(g, 5, o.keyUse, "RMB " + ClickTracker.right(), half + gap, y, half, 16);
            y += 16 + gap;
        }
        if (space.get()) { key(g, 6, o.keyJump, "-----", 0, y, full, 11); y += 11; }
        width = full;
        height = y;
    }
}
