package com.example.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Smooth (anti-aliased) rounded shapes for the ClickGui.
 *
 * Everything is drawn in real screen pixels instead of GUI pixels: at GUI scale 3 a corner
 * with radius 9 becomes a 27px arc, and every pixel on the curve gets an alpha equal to how
 * much of it the shape covers. That removes the "staircase" look the corners had before.
 *
 * Coordinates and radii are still given in normal GUI units, so callers don't change.
 */
public final class Draw {
    private Draw() { }

    /** Thickness of {@link #roundBorder} in GUI pixels. Under 1 looks crisper on high GUI scales. */
    public static float borderWidth = 0.75f;

    // ---------- public shapes ----------

    /** Filled rounded rectangle. */
    public static void roundRect(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        int s = scale();
        begin(ctx, s);
        fillRounded(ctx, x * s, y * s, w * s, h * s, r * s, color);
        end(ctx);
    }

    /** Rounded outline, drawn inside the given bounds. */
    public static void roundBorder(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        int s = scale();
        begin(ctx, s);
        strokeRounded(ctx, x * s, y * s, w * s, h * s, r * s, Math.max(1f, borderWidth * s), color);
        end(ctx);
    }

    /** Filled circle centred on (cx, cy). */
    public static void disc(DrawContext ctx, int cx, int cy, int r, int color) {
        if (r <= 0 || (color >>> 24) == 0) return;
        int s = scale();
        begin(ctx, s);
        int d = 2 * r * s;
        fillRounded(ctx, (cx - r) * s, (cy - r) * s, d, d, r * s, color);
        end(ctx);
    }

    public static final int TOGGLE_W = 26, TOGGLE_H = 12;
    private static final int TOGGLE_OFF = 0x55FFFFFF, TOGGLE_ON = 0xFF3DDCCB;

    /** Pill switch. {@code anim} goes from 0 (off) to 1 (on) and slides the knob. */
    public static void toggle(DrawContext ctx, int x, int y, float anim) {
        anim = Math.max(0f, Math.min(1f, anim));
        int s = scale();
        begin(ctx, s);
        int X = x * s, Y = y * s, W = TOGGLE_W * s, H = TOGGLE_H * s;
        fillRounded(ctx, X, Y, W, H, H / 2, lerpColor(TOGGLE_OFF, TOGGLE_ON, anim));
        strokeRounded(ctx, X, Y, W, H, H / 2, Math.max(1f, borderWidth * s), 0x66FFFFFF);
        int pad = Math.max(1, 2 * s);
        int knob = H - 2 * pad;
        int kx = X + pad + Math.round((W - 2 * pad - knob) * anim);
        fillRounded(ctx, kx, Y + pad, knob, knob, knob / 2, 0xFFFFFFFF);
        end(ctx);
    }

    // ---------- internals (all in screen pixels) ----------

    private static int scale() {
        double sf = MinecraftClient.getInstance().getWindow().getScaleFactor();
        return Math.max(1, (int) Math.round(sf));
    }

    private static void begin(DrawContext ctx, int s) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(1f / s, 1f / s);
    }

    private static void end(DrawContext ctx) {
        ctx.getMatrices().popMatrix();
    }

    /** How much of the pixel whose centre is (px, py) lies inside a circle of radius r at the origin. */
    private static float coverage(float px, float py, float r) {
        float d = (float) Math.sqrt(px * px + py * py);
        return clamp01(r - d + 0.5f);
    }

    private static void fillRounded(DrawContext ctx, int X, int Y, int W, int H, int R, int color) {
        R = Math.max(0, Math.min(R, Math.min(W, H) / 2));
        if (R == 0) { ctx.fill(X, Y, X + W, Y + H, color); return; }

        // middle band
        if (H - 2 * R > 0) ctx.fill(X, Y + R, X + W, Y + H - R, color);

        // top and bottom bands, one row at a time
        for (int j = 0; j < R; j++) {
            float dy = R - (j + 0.5f);
            int solidFrom = R;
            for (int i = 0; i < R; i++) {
                float c = coverage(R - (i + 0.5f), dy, R);
                if (c >= 0.999f) { solidFrom = i; break; }
                if (c <= 0.001f) continue;
                int col = withAlpha(color, c);
                int top = Y + j, bot = Y + H - 1 - j;
                int left = X + i, right = X + W - 1 - i;
                px(ctx, left, top, col);
                px(ctx, right, top, col);
                px(ctx, left, bot, col);
                px(ctx, right, bot, col);
            }
            ctx.fill(X + solidFrom, Y + j, X + W - solidFrom, Y + j + 1, color);
            ctx.fill(X + solidFrom, Y + H - 1 - j, X + W - solidFrom, Y + H - j, color);
        }
    }

    private static void strokeRounded(DrawContext ctx, int X, int Y, int W, int H, int R, float t, int color) {
        R = Math.max(0, Math.min(R, Math.min(W, H) / 2));
        int ti = Math.max(1, Math.round(t));
        float edgeAlpha = Math.min(1f, t / ti);           // fractional widths fade the straight edges
        int edge = withAlpha(color, edgeAlpha);

        // straight edges
        if (W - 2 * R > 0) {
            ctx.fill(X + R, Y, X + W - R, Y + ti, edge);
            ctx.fill(X + R, Y + H - ti, X + W - R, Y + H, edge);
        }
        if (H - 2 * R > 0) {
            ctx.fill(X, Y + R, X + ti, Y + H - R, edge);
            ctx.fill(X + W - ti, Y + R, X + W, Y + H - R, edge);
        }
        if (R == 0) return;

        // corner arcs: ring between radius R and R - t
        float inner = R - t;
        for (int j = 0; j < R; j++) {
            float dy = R - (j + 0.5f);
            for (int i = 0; i < R; i++) {
                float dx = R - (i + 0.5f);
                float c = coverage(dx, dy, R) - (inner > 0 ? coverage(dx, dy, inner) : 0f);
                if (c <= 0.001f) continue;
                int col = withAlpha(color, c);
                int top = Y + j, bot = Y + H - 1 - j;
                int left = X + i, right = X + W - 1 - i;
                px(ctx, left, top, col);
                px(ctx, right, top, col);
                px(ctx, left, bot, col);
                px(ctx, right, bot, col);
            }
        }
    }

    private static void px(DrawContext ctx, int x, int y, int color) {
        ctx.fill(x, y, x + 1, y + 1, color);
    }

    private static float clamp01(float v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }

    private static int withAlpha(int color, float mul) {
        int a = Math.round((color >>> 24) * clamp01(mul));
        return (a << 24) | (color & 0xFFFFFF);
    }

    public static int lerpColor(int a, int b, float t) {
        int aa = a >>> 24, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = b >>> 24, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
                | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }
}
