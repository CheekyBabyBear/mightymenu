package dev.nexus.client.gui;

import dev.nexus.client.module.ModuleProfiler;
import dev.nexus.client.modules.normal.EntityCulling;
import dev.nexus.client.performance.PerfMonitor;
import dev.nexus.client.performance.PerformanceMods;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

import java.util.Locale;

/**
 * Performance dashboard: live, measured numbers only (no estimates). Frame-time graph, FPS
 * averages and lows, memory, CPU/GPU info, world load, per-module cost and which dedicated
 * performance mods are installed.
 */
public final class PerformanceScreen extends NexusScreen {
    private final float[] graph = new float[240];

    public PerformanceScreen(Screen parent) { super("Performance", parent); }

    @Override protected String subtitle() { return "measured live"; }
    @Override protected int panelMaxHeight() { return 400; }

    private static String f(double v) { return String.format(Locale.ROOT, "%.0f", v); }
    private static String mb(long b) { return (b >> 20) + " MB"; }

    private int tile(GuiGraphics g, int x, int y, int w, String label, String value, int color) {
        Render.card(g, x, y, x + w, y + 34, 6, false);
        Render.text(g, label, x + 7, y + 6, Theme.TEXT_MUTED);
        g.pose().pushMatrix();
        g.pose().translate(x + 7, y + 17);
        g.pose().scale(1.4f, 1.4f);
        Render.text(g, value, 0, 0, color);
        g.pose().popMatrix();
        return x + w + 6;
    }

    @Override
    protected double body(GuiGraphics g, int mx, int my, int x1, int y, int x2, int bottom) {
        int top = y;
        int w = (x2 - x1 - 6 * 4) / 5;
        int x = x1;
        int fps = PerfMonitor.currentFps();
        x = tile(g, x, y, w, "Current FPS", fps + "", nc.accent());
        x = tile(g, x, y, w, "Average (5s)", f(PerfMonitor.avgFps()), Theme.TEXT);
        x = tile(g, x, y, w, "1% low", f(PerfMonitor.low1Fps()), PerfMonitor.low1Fps() < PerfMonitor.avgFps() * 0.5 ? Theme.GOLD : Theme.TEXT);
        x = tile(g, x, y, w, "0.1% low", f(PerfMonitor.low01Fps()), Theme.TEXT);
        tile(g, x, y, w, "Frame time", String.format(Locale.ROOT, "%.1f ms", PerfMonitor.lastFrameMs()), Theme.TEXT);
        y += 42;

        // frame-time graph
        int gh = 56;
        Render.card(g, x1, y, x2, y + gh, 6, false);
        int n = PerfMonitor.history(graph);
        float max = 1;
        for (float v : graph) max = Math.max(max, v);
        max = Math.max(max, 1000f / 30f);
        int gx1 = x1 + 6, gx2 = x2 - 6, gy2 = y + gh - 6, gy1 = y + 14;
        Render.text(g, "Frame times (last " + n + " frames, taller = slower)", x1 + 7, y + 4, Theme.TEXT_MUTED);
        // 60 FPS guide
        int guide = gy2 - (int) ((gy2 - gy1) * (16.7f / max));
        g.fill(gx1, guide, gx2, guide + 1, 0x30FFFFFF);
        Render.text(g, "60", gx2 - 12, guide - 9, Theme.TEXT_MUTED);
        float bw = (gx2 - gx1) / (float) graph.length;
        for (int i = 0; i < graph.length; i++) {
            float v = graph[i];
            if (v <= 0) continue;
            int bh = Math.max(1, (int) ((gy2 - gy1) * Math.min(1f, v / max)));
            int col = v > 33.4f ? Theme.HOLLY : v > 16.8f ? Theme.GOLD : Theme.EVERGREEN;
            g.fill(gx1 + (int) (i * bw), gy2 - bh, gx1 + (int) ((i + 1) * bw), gy2, col);
        }
        y += gh + 8;

        // system + world columns
        int colW = (x2 - x1 - 6) / 2;
        int cy = y;
        section(g, "System", x1 + 2, cy); cy += 12;
        long used = PerfMonitor.usedMemory(), maxM = Math.max(1, PerfMonitor.maxMemory());
        cy = row(g, x1, cy, colW, "Memory", mb(used) + " / " + mb(maxM) + " (" + (used * 100 / maxM) + "%)");
        Render.roundRect(g, x1 + 4, cy, x1 + colW - 4, cy + 4, 2, Theme.TRACK);
        Render.roundRect(g, x1 + 4, cy, x1 + 4 + (int) ((colW - 8) * (used / (double) maxM)), cy + 4, 2, used > maxM * 0.85 ? Theme.HOLLY : nc.accent());
        cy += 8;
        cy = row(g, x1, cy, colW, "Allocation rate", mb(PerfMonitor.allocationRate()) + "/s");
        double cpu = PerfMonitor.processCpu(), sys = PerfMonitor.systemCpu();
        cy = row(g, x1, cy, colW, "CPU (game / system)", cpu < 0 ? "unavailable" : f(cpu * 100) + "% / " + f(sys * 100) + "%");
        cy = row(g, x1, cy, colW, "CPU threads", PerfMonitor.cpuCores() + "");
        cy = row(g, x1, cy, colW, "GPU", trim(PerfMonitor.gpu(), colW - 90));
        cy = row(g, x1, cy, colW, "GPU vendor / API", trim(PerfMonitor.gpuVendor() + " / " + PerfMonitor.gpuApi(), colW - 110));
        cy = row(g, x1, cy, colW, "Java", System.getProperty("java.version"));

        int wx = x1 + colW + 6, wy = y;
        section(g, "World", wx + 2, wy); wy += 12;
        wy = row(g, wx, wy, colW, "Entities", PerfMonitor.entities() + "");
        wy = row(g, wx, wy, colW, "Loaded chunks", PerfMonitor.loadedChunks() + "");
        wy = row(g, wx, wy, colW, "Rendered sections", PerfMonitor.renderedSections() + "");
        wy = row(g, wx, wy, colW, "Render distance", PerfMonitor.renderDistance() + " chunks");
        EntityCulling ec = nc.modules().get(EntityCulling.class);
        wy = row(g, wx, wy, colW, "Culled per frame", ec.isEnabled() ? ec.culledEntities() + " entities, " + ec.culledBlockEntities() + " block entities" : "Entity Culling off");
        wy = row(g, wx, wy, colW, "Nexus modules cost", String.format(Locale.ROOT, "%.0f µs/frame", ModuleProfiler.totalMicros()));
        y = Math.max(cy, wy) + 6;

        // module profiler
        section(g, "Slowest active modules", x1 + 2, y); y += 12;
        var entries = ModuleProfiler.snapshot();
        if (entries.isEmpty()) { Render.text(g, "No active modules.", x1 + 6, y, Theme.TEXT_MUTED); y += 12; }
        for (int i = 0; i < Math.min(6, entries.size()); i++) {
            var e = entries.get(i);
            y = row(g, x1, y, x2 - x1, e.module().name, String.format(Locale.ROOT, "%.1f µs avg  •  %.0f µs peak", e.avgMicros(), e.peakMicros()));
        }
        y += 6;

        // performance mods
        section(g, "Dedicated performance mods", x1 + 2, y); y += 12;
        int px = x1 + 4;
        for (PerformanceMods.Entry e : PerformanceMods.ENTRIES) {
            boolean on = e.installed();
            String label = (on ? "✔ " : "✘ ") + e.name();
            int pw = Render.width(label) + 8;
            if (px + pw > x2) { px = x1 + 4; y += 14; }
            Render.pill(g, label, px, y, on ? Theme.EVERGREEN : Theme.TEXT_MUTED);
            px += pw + 4;
        }
        y += 16;
        Render.text(g, "Nexus does not replace these. Install them from the launcher's Mods page for the biggest gains.", x1 + 4, y, Theme.TEXT_MUTED);
        y += 14;

        button(g, mx, my, x1 + 4, y, x1 + 104, y + 14, "Reset stats", PerfMonitor::reset);
        button(g, mx, my, x1 + 108, y, x1 + 240, y + 14, "Run garbage collector", () -> {
            long before = PerfMonitor.usedMemory();
            System.gc();
            Runtime rt = Runtime.getRuntime();
            status = "GC done: " + mb(before) + " → " + mb(rt.totalMemory() - rt.freeMemory()) + " (only frees memory that was already garbage)";
        });
        y += 20;
        return y - top;
    }

    private int row(GuiGraphics g, int x, int y, int w, String k, String v) {
        Render.text(g, k, x + 6, y, Theme.TEXT_DIM);
        Render.text(g, v, x + w - 6 - Render.width(v), y, Theme.TEXT);
        return y + 11;
    }
}
