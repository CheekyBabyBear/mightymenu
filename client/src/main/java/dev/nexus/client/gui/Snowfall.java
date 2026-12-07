package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Random;

/**
 * Lightweight snowfall for Nexus menus. Flakes live in a fixed-size array (no per-frame
 * allocation) and move by real elapsed time, so speed is independent of FPS. Three depth
 * layers give parallax; big flakes are drawn as small six-armed crystals.
 */
public final class Snowfall {
    private static final int MAX = 220;
    private static final float[] X = new float[MAX], Y = new float[MAX], SPEED = new float[MAX], DRIFT = new float[MAX], PHASE = new float[MAX];
    private static final byte[] SIZE = new byte[MAX];
    private static final Random RNG = new Random();
    private static long last;
    private static int lastW, lastH;

    private Snowfall() {}

    private static void respawn(int i, int w, int h, boolean anywhere) {
        X[i] = RNG.nextFloat() * w;
        Y[i] = anywhere ? RNG.nextFloat() * h : -4 - RNG.nextFloat() * 20;
        int layer = RNG.nextInt(10);
        SIZE[i] = (byte) (layer < 6 ? 1 : layer < 9 ? 2 : 3);
        SPEED[i] = 8 + SIZE[i] * 9 + RNG.nextFloat() * 8;
        DRIFT[i] = 4 + RNG.nextFloat() * 10;
        PHASE[i] = RNG.nextFloat() * 6.28f;
    }

    /** Draws snow if enabled in the current mode's settings. */
    public static void render(GuiGraphics g, int w, int h) {
        var s = NexusClient.get().settings();
        if (!s.snowfall.get() || s.animationLevel() == 0) return;
        int count = Math.min(MAX, s.snowDensity.getInt() * (s.animationLevel() == 1 ? 1 : 1));
        long now = System.nanoTime();
        if (w != lastW || h != lastH || last == 0) {
            for (int i = 0; i < MAX; i++) respawn(i, w, h, true);
            lastW = w; lastH = h; last = now;
        }
        float dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
        last = now;
        double t = now / 1_000_000_000.0;
        for (int i = 0; i < count; i++) {
            Y[i] += SPEED[i] * dt;
            float x = X[i] + (float) Math.sin(t * 0.8 + PHASE[i]) * DRIFT[i];
            if (Y[i] > h + 4) { respawn(i, w, h, false); continue; }
            int a = SIZE[i] == 1 ? 0x70 : SIZE[i] == 2 ? 0xA8 : 0xE0;
            int c = Render.withAlpha(Theme.SNOW, a);
            int ix = (int) x, iy = (int) Y[i];
            switch (SIZE[i]) {
                case 1 -> g.fill(ix, iy, ix + 1, iy + 1, c);
                case 2 -> { g.fill(ix, iy, ix + 2, iy + 2, c); }
                default -> {
                    // tiny crystal: plus + diagonals
                    g.fill(ix - 2, iy, ix + 3, iy + 1, c);
                    g.fill(ix, iy - 2, ix + 1, iy + 3, c);
                    int d = Render.withAlpha(Theme.SNOW, a / 2);
                    g.fill(ix - 1, iy - 1, ix, iy, d); g.fill(ix + 1, iy - 1, ix + 2, iy, d);
                    g.fill(ix - 1, iy + 1, ix, iy + 2, d); g.fill(ix + 1, iy + 1, ix + 2, iy + 2, d);
                }
            }
        }
    }

    /** Full-screen winter backdrop: night gradient, aurora glow in the mode colours, snow drifts. */
    public static void winterBackground(GuiGraphics g, int w, int h) {
        var nc = NexusClient.get();
        g.fillGradient(0, 0, w, h, Theme.BG_TOP, Theme.BG_BOTTOM);
        double t = nc.settings().animationLevel() == 0 ? 0 : System.currentTimeMillis() / 1000.0;
        int a1 = nc.accent(), a2 = nc.accent2();
        int step = nc.settings().animationLevel() == 2 ? 4 : 8;
        for (int b = 0; b < 3; b++) {
            int col = b == 1 ? a2 : a1;
            double phase = t * (0.12 + b * 0.04) + b * 1.9;
            for (int x = 0; x < w; x += step) {
                double wave = Math.sin(x / (110.0 + b * 40) + phase) * 0.5 + Math.sin(x / 53.0 - phase * 1.2) * 0.2;
                int cy = (int) (h * (0.18 + b * 0.11) + wave * h * 0.07);
                int thick = (int) (h * 0.09);
                g.fillGradient(x, cy - thick, x + step, cy, 0x00000000, Render.withAlpha(col, 0x1C));
                g.fillGradient(x, cy, x + step, cy + thick, Render.withAlpha(col, 0x1C), 0x00000000);
            }
        }
        // stars
        Random r = new Random(1225);
        for (int i = 0; i < 70; i++) {
            int sx = (int) (r.nextDouble() * w), sy = (int) (r.nextDouble() * h * 0.6);
            int a = (int) (70 + 110 * (0.5 + 0.5 * Math.sin(t * 1.7 + i)));
            g.fill(sx, sy, sx + 1, sy + 1, Render.withAlpha(0xFFFFFF, a));
        }
        // snow drifts along the bottom
        for (int x = 0; x < w; x += 2) {
            int dh = (int) (14 + Math.sin(x / 37.0) * 5 + Math.sin(x / 13.0 + 2) * 2);
            g.fillGradient(x, h - dh, x + 2, h, 0x30E8F4FF, 0x60E8F4FF);
        }
        render(g, w, h);
    }
}
