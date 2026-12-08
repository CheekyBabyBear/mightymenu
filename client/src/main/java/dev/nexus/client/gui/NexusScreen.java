package dev.nexus.client.gui;



import dev.nexus.client.compat.Client;
import dev.nexus.client.compat.Input;
import dev.nexus.client.NexusClient;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Base for full-screen Nexus pages (dashboard, mod manager, Baritone, accounts...): winter
 * backdrop with snow, a frosted main panel with a header, a back button, a scrollable body and
 * a simple click-target system so every drawn button is also clickable.
 */
public abstract class NexusScreen extends Screen {
    protected final Screen parent;
    protected final NexusClient nc = NexusClient.get();
    protected final List<Hit> hits = new ArrayList<>();
    protected int px1, py1, px2, py2;
    protected double scroll, scrollTarget, contentHeight;
    protected String status = "";
    private float open;

    protected record Hit(int x1, int y1, int x2, int y2, Runnable click, Runnable rightClick) {}

    protected NexusScreen(String title, Screen parent) {
        super(Component.literal(title));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int w = Math.min(panelMaxWidth(), width - 24), h = Math.min(panelMaxHeight(), height - 24);
        px1 = (width - w) / 2; py1 = (height - h) / 2; px2 = px1 + w; py2 = py1 + h;
    }

    protected int panelMaxWidth() { return 620; }
    protected int panelMaxHeight() { return 380; }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        if (minecraft.level == null) Snowfall.winterBackground(g, width, height);
        else {
            g.fillGradient(0, 0, width, height, 0xA0050A14, 0xD00C1A2E);
            Snowfall.render(g, width, height);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        hits.clear();
        int anim = nc.settings().animationLevel();
        open = anim == 0 ? 1 : Render.approach(open, 1f, anim == 2 ? 0.18f : 0.35f);
        scroll = anim == 0 ? scrollTarget : Render.approach((float) scroll, (float) scrollTarget, 0.3f);
        int slide = (int) ((1 - open) * 16);
        g.pose().pushMatrix();
        g.pose().translate(0, slide);
        Render.glass(g, px1, py1, px2, py2, 10);
        // header
        Render.text(g, "❄", px1 + 10, py1 + 9, Theme.SNOW);
        Render.text(g, getTitle().getString(), px1 + 22, py1 + 9, Theme.TEXT);
        String sub = subtitle();
        if (sub != null) Render.text(g, sub, px1 + 26 + Render.width(getTitle().getString()), py1 + 9, Theme.TEXT_MUTED);
        button(g, mx, my, px2 - 58, py1 + 6, px2 - 8, py1 + 20, "← Back", this::onClose);
        Render.accentBar(g, px1 + 8, py1 + 25, px2 - 8, py1 + 26);
        int bx1 = px1 + 8, by1 = py1 + 30, bx2 = px2 - 8, by2 = py2 - (status.isEmpty() ? 8 : 18);
        g.enableScissor(bx1, by1, bx2, by2);
        double h = body(g, mx, my - slide, bx1, by1 - (int) scroll, bx2, by2);
        g.disableScissor();
        contentHeight = h;
        double max = Math.max(0, h - (by2 - by1));
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        if (!status.isEmpty()) Render.text(g, status, px1 + 12, py2 - 14, Theme.TEXT_DIM);
        g.pose().popMatrix();
        super.render(g, mx, my, delta);
    }

    protected String subtitle() { return null; }

    /**
     * Draws the page body starting at y (already scrolled). Returns the total content height.
     * Only register hits that are inside the visible body area (use {@link #visible}).
     */
    protected abstract double body(GuiGraphics g, int mx, int my, int x1, int y, int x2, int bodyBottom);

    protected boolean visible(int y1, int y2) { return y2 > py1 + 30 && y1 < py2 - 8; }

    protected void button(GuiGraphics g, int mx, int my, int x1, int y1, int x2, int y2, String label, Runnable r) {
        button(g, mx, my, x1, y1, x2, y2, label, r, true);
    }

    protected void button(GuiGraphics g, int mx, int my, int x1, int y1, int x2, int y2, String label, Runnable r, boolean enabled) {
        boolean hov = enabled && Render.hovered(mx, my, x1, y1, x2, y2);
        Render.roundRect(g, x1, y1, x2, y2, 4, !enabled ? 0x30FFFFFF : hov ? Render.withAlpha(nc.accent(), 0x90) : 0x40FFFFFF);
        Render.textCentered(g, label, (x1 + x2) / 2, y1 + (y2 - y1 - 8) / 2, enabled ? Theme.TEXT : Theme.TEXT_MUTED);
        if (enabled && r != null) hits.add(new Hit(x1, y1, x2, y2, r, null));
    }

    /** Accent-filled primary button. */
    protected void primary(GuiGraphics g, int mx, int my, int x1, int y1, int x2, int y2, String label, Runnable r) {
        boolean hov = Render.hovered(mx, my, x1, y1, x2, y2);
        Render.roundRect(g, x1, y1, x2, y2, 5, hov ? Render.lerpColor(nc.accent(), 0xFFFFFFFF, 0.15f) : nc.accent());
        Render.textCentered(g, label, (x1 + x2) / 2, y1 + (y2 - y1 - 8) / 2, 0xFFFFFFFF);
        hits.add(new Hit(x1, y1, x2, y2, r, null));
    }

    protected void section(GuiGraphics g, String title, int x, int y) {
        Render.text(g, title.toUpperCase(), x, y, nc.accent());
    }

    protected static String trim(String s, int w) {
        if (s == null) return "";
        if (Render.width(s) <= w) return s;
        while (s.length() > 3 && Render.width(s + "...") > w) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mx = event.x(), my = event.y() - (1 - open) * 16;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (Render.hovered(mx, my, h.x1, h.y1, h.x2, h.y2)) {
                if (event.button() == 0 && h.click != null) h.click.run();
                else if (event.button() == 1 && h.rightClick != null) h.rightClick.run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (super.mouseScrolled(mx, my, h, v)) return true;
        scrollTarget = Math.max(0, scrollTarget - v * 24);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == Input.KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() { Client.setScreen(parent); }
}
