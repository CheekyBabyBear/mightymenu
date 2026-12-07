package dev.nexus.client.module;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Measures how much time each module spends in tick/HUD/world callbacks. Used by the
 * Module Debugger and the performance dashboard so slow modules are visible, not guessed.
 * Values are an exponential moving average in microseconds.
 */
public final class ModuleProfiler {
    private static final Map<Module, double[]> STATS = new IdentityHashMap<>();

    private ModuleProfiler() {}

    static void record(Module m, long nanos) {
        double[] s = STATS.computeIfAbsent(m, k -> new double[2]);
        double us = nanos / 1000.0;
        s[0] = s[0] == 0 ? us : s[0] * 0.95 + us * 0.05;
        s[1] = Math.max(s[1] * 0.999, us);
    }

    public record Entry(Module module, double avgMicros, double peakMicros) {}

    public static List<Entry> snapshot() {
        List<Entry> out = new ArrayList<>();
        STATS.forEach((m, s) -> { if (m.isEnabled()) out.add(new Entry(m, s[0], s[1])); });
        out.sort((a, b) -> Double.compare(b.avgMicros, a.avgMicros));
        return out;
    }

    public static double totalMicros() {
        double t = 0;
        for (var e : STATS.entrySet()) if (e.getKey().isEnabled()) t += e.getValue()[0];
        return t;
    }
}
