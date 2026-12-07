package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Drag HUD elements around with a live preview. Left-drag moves, right-click toggles,
 * scroll resizes, middle-click resets the scale. Elements snap to screen edges and centre lines.
 */
public final class HudEditorScreen extends Screen {
    private static final int SNAP = 4;
    private final Screen parent;
    private HudModule dragging;
    private int offX, offY;
    private boolean snapX, snapY;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("Nexus HUD Editor"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float d) {
        g.fill(0, 0, width, height, 0x40000000);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        renderBackground(g, mx, my, delta);
        int accent = NexusClient.get().accent();
        if (dragging != null) {
            if (snapX) g.fill(width / 2, 0, width / 2 + 1, height, Render.withAlpha(accent, 0x90));
            if (snapY) g.fill(0, height / 2, width, height / 2 + 1, Render.withAlpha(accent, 0x90));
        }
        for (HudModule h : NexusClient.get().modules().hudModules()) {
            int x = h.screenX(), y = h.screenY(), w = h.scaledW(), hh = h.scaledH();
            boolean hov = Render.hovered(mx, my, x, y, x + w, y + hh);
            int border = h.isEnabled() ? Render.withAlpha(accent, hov ? 0xFF : 0x90) : 0x60FFFFFF;
            g.renderOutline(x - 3, y - 3, w + 6, hh + 6, border);
            if (h.isEnabled()) h.render(g, delta, true);
            else {
                g.fill(x - 2, y - 2, x + w + 2, y + hh + 2, 0x50000000);
                Render.text(g, h.name, x, y, 0xFF777788);
            }
            if (hov) Render.text(g, h.name + (h.isEnabled() ? "" : " (off)"), x, y - 13, 0xFFFFFFFF);
        }
        String help = "Drag to move • Right-click: toggle • Scroll: resize • Esc: back";
        int w = Render.width(help) + 16;
        Render.glass(g, width / 2 - w / 2, height - 24, width / 2 + w / 2, height - 8, 5);
        Render.textCentered(g, help, width / 2, height - 20, 0xFFE0E0F0);
    }

    private HudModule at(double mx, double my) {
        List<HudModule> list = NexusClient.get().modules().hudModules();
        for (int i = list.size() - 1; i >= 0; i--) {
            HudModule h = list.get(i);
            if (Render.hovered(mx, my, h.screenX() - 3, h.screenY() - 3, h.screenX() + h.scaledW() + 3, h.screenY() + h.scaledH() + 3)) return h;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        HudModule h = at(e.x(), e.y());
        if (h == null) return false;
        switch (e.button()) {
            case 0 -> { dragging = h; offX = (int) e.x() - h.screenX(); offY = (int) e.y() - h.screenY(); }
            case 1 -> h.toggle();
            case 2 -> h.scale.reset();
            default -> {}
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging == null) return false;
        int nx = (int) e.x() - offX, ny = (int) e.y() - offY;
        int w = dragging.scaledW(), h = dragging.scaledH();
        if (Math.abs(nx) < SNAP) nx = 0;
        if (Math.abs(ny) < SNAP) ny = 0;
        if (Math.abs(nx + w - width) < SNAP) nx = width - w;
        if (Math.abs(ny + h - height) < SNAP) ny = height - h;
        snapX = Math.abs(nx + w / 2 - width / 2) < SNAP;
        snapY = Math.abs(ny + h / 2 - height / 2) < SNAP;
        if (snapX) nx = width / 2 - w / 2;
        if (snapY) ny = height / 2 - h / 2;
        dragging.moveTo(nx, ny);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) { dragging = null; snapX = snapY = false; return true; }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        HudModule m = at(mx, my);
        if (m == null) return false;
        m.scale.set(m.scale.get() + (v > 0 ? 0.05 : -0.05));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (e.key() == GLFW.GLFW_KEY_ESCAPE) { minecraft.setScreen(parent); return true; }
        return super.keyPressed(e);
    }

    @Override public void removed() { NexusClient.get().config().saveActive(NexusClient.get().edition()); }
}
