package dev.nexus.client.util;

import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Drawing helpers for the Nexus look: rounded "liquid glass" panels and accents. */
public final class Render {
    private Render() {}

    public static int alpha(int argb, float a) {
        int base = (argb >>> 24) & 0xFF;
        return (Math.round(base * Math.max(0, Math.min(1, a))) << 24) | (argb & 0xFFFFFF);
    }

    public static int withAlpha(int rgb, int a) { return (a << 24) | (rgb & 0xFFFFFF); }

    public static int lerpColor(int a, int b, float t) {
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    /** Filled rectangle with rounded corners, drawn as horizontal spans (no shaders needed). */
    public static void roundRect(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min((x2 - x1) / 2, (y2 - y1) / 2)));
        if (r == 0) { g.fill(x1, y1, x2, y2, color); return; }
        g.fill(x1, y1 + r, x2, y2 - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            g.fill(x1 + inset, y1 + i, x2 - inset, y1 + i + 1, color);
            g.fill(x1 + inset, y2 - i - 1, x2 - inset, y2 - i, color);
        }
    }

    /**
     * "Liquid glass" panel: translucent charcoal body, a soft top highlight
     * and a thin accent rim. Cheap enough to draw every frame.
     */
    public static void glass(GuiGraphics g, int x1, int y1, int x2, int y2, int r) {
        int accent = NexusClient.get().accent();
        roundRect(g, x1 - 1, y1 - 1, x2 + 1, y2 + 1, r + 1, withAlpha(accent, 0x55));
        roundRect(g, x1, y1, x2, y2, r, 0xB0101016);
        int h = Math.max(1, (y2 - y1) / 2);
        g.fillGradient(x1 + r, y1 + 1, x2 - r, y1 + h, 0x22FFFFFF, 0x00FFFFFF);
    }

    public static void accentBar(GuiGraphics g, int x1, int y1, int x2, int y2) {
        int a = NexusClient.get().accent(), b = NexusClient.get().accent2();
        int w = x2 - x1;
        int steps = Math.max(1, w / 2);
        for (int i = 0; i < steps; i++) {
            int sx = x1 + i * w / steps, ex = x1 + (i + 1) * w / steps;
            g.fill(sx, y1, ex, y2, lerpColor(a, b, i / (float) steps));
        }
    }

    public static void text(GuiGraphics g, String s, int x, int y, int color) {
        g.drawString(Minecraft.getInstance().font, s, x, y, color, true);
    }

    public static void textCentered(GuiGraphics g, String s, int cx, int y, int color) {
        var f = Minecraft.getInstance().font;
        g.drawString(f, s, cx - f.width(s) / 2, y, color, true);
    }

    public static int width(String s) { return Minecraft.getInstance().font.width(s); }

    public static boolean hovered(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx < x2 && my >= y1 && my < y2;
    }

    /** Smooth exponential approach used for animations. */
    public static float approach(float current, float target, float speed) {
        return current + (target - current) * Math.min(1f, speed);
    }

    public static int hsvToArgb(float h, float s, float v, int alpha) {
        int rgb = java.awt.Color.HSBtoRGB(h, s, v) & 0xFFFFFF;
        return (alpha << 24) | rgb;
    }

    public static float[] argbToHsv(int argb) {
        return java.awt.Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);
    }
}
