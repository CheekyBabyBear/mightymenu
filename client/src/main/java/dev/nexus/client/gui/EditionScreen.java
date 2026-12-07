package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.core.Edition;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** In-game edition picker with the same two tiles as the launcher. */
public final class EditionScreen extends Screen {
    private final Screen parent;
    private float anim;

    public EditionScreen(Screen parent) {
        super(Component.literal("Choose edition"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float d) {
        g.fillGradient(0, 0, width, height, 0xC0000000, 0xE0050510);
    }

    private int[] tile(int i) {
        int w = Math.min(180, (width - 60) / 2), h = Math.min(170, height - 90);
        int x = width / 2 + (i == 0 ? -w - 10 : 10), y = height / 2 - h / 2 + 10;
        return new int[]{x, y, x + w, y + h};
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float d) {
        renderBackground(g, mx, my, d);
        anim = Render.approach(anim, 1, 0.15f);
        Render.textCentered(g, "CHOOSE YOUR EDITION", width / 2, tile(0)[1] - 24, 0xFFFFFFFF);
        Edition cur = NexusClient.get().edition();
        for (int i = 0; i < 2; i++) {
            Edition e = Edition.values()[i];
            int[] t = tile(i);
            boolean hov = Render.hovered(mx, my, t[0], t[1], t[2], t[3]);
            int lift = hov ? -3 : 0;
            Render.roundRect(g, t[0] - 2, t[1] - 2 + lift, t[2] + 2, t[3] + 2 + lift, 12, Render.withAlpha(e.accent, hov || e == cur ? 0xC0 : 0x50));
            Render.roundRect(g, t[0], t[1] + lift, t[2], t[3] + lift, 11, 0xF00C0C12);
            g.fillGradient(t[0] + 8, t[1] + 1 + lift, t[2] - 8, t[1] + 50 + lift, Render.withAlpha(e.accent, 0x50), 0x00000000);
            int cx = (t[0] + t[2]) / 2;
            Render.textCentered(g, e.display.toUpperCase(), cx, t[1] + 20 + lift, e.accent);
            Render.textCentered(g, "EDITION", cx, t[1] + 32 + lift, 0xFF9090A8);
            String[] lines = e == Edition.NORMAL
                    ? new String[]{"PvP HUD & keystrokes", "Zoom, crosshair, fullbright", "FPS optimizations", "No gameplay advantages"}
                    : new String[]{"Everything in Normal, plus", "Combat & movement modules", "ESP, finders & radar", "Only where servers allow"};
            for (int l = 0; l < lines.length; l++) Render.textCentered(g, lines[l], cx, t[1] + 60 + l * 13 + lift, 0xFFD0D0E0);
            String btn = e == cur ? "ACTIVE" : "SWITCH";
            Render.roundRect(g, cx - 34, t[3] - 28 + lift, cx + 34, t[3] - 12 + lift, 6, e == cur ? 0x40FFFFFF : e.accent);
            Render.textCentered(g, btn, cx, t[3] - 24 + lift, 0xFFFFFFFF);
        }
        Render.textCentered(g, "Each edition keeps its own profiles, keybinds and HUD layout.", width / 2, tile(0)[3] + 14, 0xFF7A7A90);
        super.render(g, mx, my, d);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
        for (int i = 0; i < 2; i++) {
            int[] t = tile(i);
            if (Render.hovered(ev.x(), ev.y(), t[0], t[1], t[2], t[3])) {
                NexusClient.get().switchEdition(Edition.values()[i]);
                minecraft.setScreen(parent instanceof ClickGuiScreen ? new ClickGuiScreen() : parent);
                return true;
            }
        }
        return super.mouseClicked(ev, dbl);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (e.key() == GLFW.GLFW_KEY_ESCAPE) { minecraft.setScreen(parent); return true; }
        return super.keyPressed(e);
    }
}
