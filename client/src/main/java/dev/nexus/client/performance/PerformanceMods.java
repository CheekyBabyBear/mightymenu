package dev.nexus.client.performance;

import net.fabricmc.loader.api.FabricLoader;

import java.util.List;

/**
 * Well-known performance mods Nexus Client is designed to run alongside. Nexus implements
 * lightweight, client-side equivalents of a few of their ideas (culling, particle limits,
 * dynamic FPS) but deliberately does not re-implement renderer or server-logic rewrites.
 */
public final class PerformanceMods {
    private PerformanceMods() {}

    public record Entry(String name, String modId, String modrinthSlug, String what) {
        public boolean installed() {
            try { return FabricLoader.getInstance().isModLoaded(modId); } catch (Throwable t) { return false; }
        }
    }

    public static final List<Entry> ENTRIES = List.of(
            new Entry("Sodium", "sodium", "sodium", "Rendering engine rewrite"),
            new Entry("Lithium", "lithium", "lithium", "Game logic optimizations"),
            new Entry("FerriteCore", "ferritecore", "ferrite-core", "Memory usage reduction"),
            new Entry("ImmediatelyFast", "immediatelyfast", "immediatelyfast", "Immediate-mode rendering (GUI, text, HUD)"),
            new Entry("Entity Culling", "entityculling", "entityculling", "Occlusion culling for entities"),
            new Entry("ModernFix", "modernfix", "modernfix", "Startup time and memory"),
            new Entry("Dynamic FPS", "dynamic_fps", "dynamic-fps", "Background FPS limiting"),
            new Entry("More Culling", "moreculling", "moreculling", "Block culling"),
            new Entry("Enhanced Block Entities", "enhancedblockentities", "ebe", "Faster chests/signs/beds"));

    public static int installedCount() {
        int n = 0;
        for (Entry e : ENTRIES) if (e.installed()) n++;
        return n;
    }
}
