package dev.nexus.client.performance;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;

import java.lang.management.ManagementFactory;
import java.util.Arrays;

/**
 * Measures real frame times (recorded from {@code Minecraft#runTick} by a mixin) and samples
 * system statistics twice a second. Nothing here changes performance; it only reports it, so the
 * dashboard shows what the optimizations actually achieve.
 */
public final class PerfMonitor {
    private static final int FRAMES = 1200; // ~10-20 s of history
    private static final long[] frameNs = new long[FRAMES];
    private static int head, count;
    private static long lastFrame;

    // sampled stats (refreshed every 500 ms)
    private static long lastSample;
    private static double avgFps, low1Fps, low01Fps, lastFrameMs, cpuLoad = -1, systemCpuLoad = -1;
    private static long usedMem, maxMem, allocRate, lastUsed, lastUsedAt;
    private static int entities, chunks, renderedSections, renderDistance;
    private static String gpu = "?", gpuVendor = "?", gpuApi = "?";
    private static final long[] scratch = new long[FRAMES];

    private PerfMonitor() {}

    /** Called once per rendered frame. */
    public static void onFrame() {
        long now = System.nanoTime();
        if (lastFrame != 0) {
            long dt = now - lastFrame;
            if (dt > 0 && dt < 2_000_000_000L) {
                frameNs[head] = dt;
                head = (head + 1) % FRAMES;
                if (count < FRAMES) count++;
            }
        }
        lastFrame = now;
        if (now - lastSample > 500_000_000L) { lastSample = now; sample(); }
    }

    private static void sample() {
        int n = count;
        if (n > 0) {
            // only the last ~5 seconds for the averages
            long budget = 5_000_000_000L, total = 0;
            int used = 0;
            for (int i = 1; i <= n && total < budget; i++) {
                long v = frameNs[Math.floorMod(head - i, FRAMES)];
                scratch[used++] = v;
                total += v;
            }
            avgFps = used / (total / 1e9);
            Arrays.sort(scratch, 0, used);
            low1Fps = lowFps(used, 0.01);
            low01Fps = lowFps(used, 0.001);
            lastFrameMs = frameNs[Math.floorMod(head - 1, FRAMES)] / 1e6;
        }
        Runtime rt = Runtime.getRuntime();
        usedMem = rt.totalMemory() - rt.freeMemory();
        maxMem = rt.maxMemory();
        long t = System.nanoTime();
        if (lastUsedAt != 0 && usedMem > lastUsed) allocRate = (long) ((usedMem - lastUsed) / ((t - lastUsedAt) / 1e9));
        lastUsed = usedMem; lastUsedAt = t;
        try {
            if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
                cpuLoad = os.getProcessCpuLoad();
                systemCpuLoad = os.getCpuLoad();
            }
        } catch (Throwable ignored) {
            cpuLoad = -1;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            entities = mc.level.getEntityCount();
            chunks = mc.level.getChunkSource().getLoadedChunksCount();
            renderedSections = mc.levelRenderer.countRenderedSections();
        } else { entities = chunks = renderedSections = 0; }
        renderDistance = mc.options.getEffectiveRenderDistance();
        if ("?".equals(gpu)) {
            try {
                GpuDevice d = RenderSystem.tryGetDevice();
                if (d != null) { gpu = d.getRenderer(); gpuVendor = d.getVendor(); gpuApi = d.getBackendName() + " " + d.getVersion(); }
            } catch (Throwable ignored) {}
        }
    }

    private static double lowFps(int used, double fraction) {
        if (used == 0) return 0;
        int k = Math.max(1, (int) Math.ceil(used * fraction));
        long sum = 0;
        for (int i = used - k; i < used; i++) sum += scratch[i];
        return k / (sum / 1e9);
    }

    /** Copies the last {@code out.length} frame times (ms), oldest first. Returns how many were filled. */
    public static int history(float[] out) {
        int n = Math.min(out.length, count);
        for (int i = 0; i < n; i++) out[out.length - n + i] = frameNs[Math.floorMod(head - n + i, FRAMES)] / 1e6f;
        return n;
    }

    public static double avgFps() { return avgFps; }
    public static double low1Fps() { return low1Fps; }
    public static double low01Fps() { return low01Fps; }
    public static double lastFrameMs() { return lastFrameMs; }
    public static int currentFps() { return Minecraft.getInstance().getFps(); }
    public static long usedMemory() { return usedMem; }
    public static long maxMemory() { return maxMem; }
    public static long allocationRate() { return allocRate; }
    /** 0..1 or -1 when unavailable. */
    public static double processCpu() { return cpuLoad; }
    public static double systemCpu() { return systemCpuLoad; }
    public static int entities() { return entities; }
    public static int loadedChunks() { return chunks; }
    public static int renderedSections() { return renderedSections; }
    public static int renderDistance() { return renderDistance; }
    public static String gpu() { return gpu; }
    public static String gpuVendor() { return gpuVendor; }
    public static String gpuApi() { return gpuApi; }
    public static int cpuCores() { return Runtime.getRuntime().availableProcessors(); }

    public static void reset() { count = 0; head = 0; lastFrame = 0; }
}
