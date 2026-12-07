package dev.nexus.client.config;

import dev.nexus.client.NexusClient;
import dev.nexus.client.core.Edition;
import dev.nexus.client.module.Module;

import java.util.List;
import java.util.Map;

/** Built-in starting points. Applying one turns modules on/off; settings are left alone. */
public final class Presets {
    private Presets() {}

    public static final Map<String, List<String>> NORMAL = Map.of(
            "PvP", List.of("Module List", "FPS", "Ping", "CPS", "Keystrokes", "Armor HUD", "Potion HUD", "Custom Crosshair", "Toggle Sprint", "Zoom", "Dynamic FPS", "Entity Culling"),
            "Performance", List.of("FPS", "Dynamic FPS", "Entity Culling", "Particle Limiter", "Adaptive Quality"),
            "Minimal", List.of("FPS", "Coordinates", "Zoom"));

    public static final Map<String, List<String>> NEXUS = Map.of(
            "Survival utility", List.of("Module List", "FPS", "Coordinates", "Zoom", "Auto Tool", "Auto Eat", "Light Overlay", "World Info", "Waypoint Beams", "Dynamic FPS"),
            "Builder", List.of("Module List", "FPS", "Coordinates", "Fast Place", "Safe Walk", "Freecam", "Light Overlay"),
            "Minimal", List.of("FPS", "Coordinates", "Zoom"));

    public static Map<String, List<String>> forEdition(Edition e) { return e == Edition.NORMAL ? NORMAL : NEXUS; }

    /** Returns how many modules were enabled (restricted ones may be refused by server policy). */
    public static int apply(Edition e, String preset) {
        List<String> names = forEdition(e).get(preset);
        if (names == null) return 0;
        var mm = NexusClient.get().modules();
        int n = 0;
        for (Module m : mm.modules()) {
            boolean want = names.contains(m.name);
            m.setEnabled(want, false);
            if (want && m.isEnabled()) n++;
        }
        return n;
    }
}
