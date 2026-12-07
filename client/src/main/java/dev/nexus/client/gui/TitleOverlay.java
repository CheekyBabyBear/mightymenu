package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.core.Edition;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Nexus title screen: an animated layered "aurora" sky drawn from gradient bands and
 * drifting particles in the edition's colours, plus the edition badge.
 */
public final class TitleOverlay {
    private TitleOverlay() {}

    public static void background(GuiGraphics g, int w, int h) {
        Edition e = NexusClient.get().edition();
        double t = System.currentTimeMillis() / 1000.0;
        g.fillGradient(0, 0, w, h, 0xFF05050A, 0xFF0B0B16);
        // layered aurora bands
        int bands = 4;
        for (int b = 0; b < bands; b++) {
            int col = b % 2 == 0 ? e.accent : e.accent2;
            double phase = t * (0.15 + b * 0.05) + b * 1.7;
            int step = 4;
            for (int x = 0; x < w; x += step) {
                double wave = Math.sin(x / (90.0 + b * 30) + phase) * 0.5 + Math.sin(x / 47.0 - phase * 1.3) * 0.25;
                int cy = (int) (h * (0.25 + b * 0.12) + wave * h * 0.08);
                int thick = (int) (h * 0.10);
                g.fillGradient(x, cy - thick, x + step, cy, 0x00000000, Render.withAlpha(col, 0x22));
                g.fillGradient(x, cy, x + step, cy + thick, Render.withAlpha(col, 0x22), 0x00000000);
            }
        }
        // drifting stars
        java.util.Random r = new java.util.Random(42);
        for (int i = 0; i < 90; i++) {
            double sx = (r.nextDouble() * w + t * (4 + r.nextDouble() * 10)) % w;
            double sy = r.nextDouble() * h;
            int a = (int) (90 + 120 * (0.5 + 0.5 * Math.sin(t * 2 + i)));
            g.fill((int) sx, (int) sy, (int) sx + 1, (int) sy + 1, Render.withAlpha(0xFFFFFF, Math.min(255, a)));
        }
        g.fillGradient(0, h - h / 3, w, h, 0x00000000, 0x90000000);
    }

    public static void badge(GuiGraphics g, int w) {
        Edition e = NexusClient.get().edition();
        String s = "NEXUS CLIENT • " + e.display.toUpperCase() + " EDITION";
        int bw = Render.width(s) + 14;
        Render.glass(g, 6, 6, 6 + bw, 22, 5);
        Render.accentBar(g, 9, 20, 3 + bw, 21);
        Render.text(g, s, 13, 10, 0xFFFFFFFF);
        Render.text(g, "Right Shift: menu", 8, 26, 0xFF7A7A90);
    }
}
