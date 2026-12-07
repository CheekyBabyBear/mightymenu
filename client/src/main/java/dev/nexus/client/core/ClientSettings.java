package dev.nexus.client.core;

import com.google.gson.JsonObject;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.ColorSetting;
import dev.nexus.client.module.setting.ModeSetting;
import dev.nexus.client.module.setting.Setting;

import java.util.List;

/** Edition-wide settings that are not tied to one module (theme, notifications...). */
public final class ClientSettings {
    public final ModeSetting theme = new ModeSetting("Theme", "Accent palette", "Edition", "Edition", "Violet", "Cyan", "Ocean", "Custom");
    public final ColorSetting customAccent = new ColorSetting("Custom accent", "Primary accent when theme is Custom", 0xFFB45CFF);
    public final ColorSetting customAccent2 = new ColorSetting("Custom accent 2", "Secondary accent when theme is Custom", 0xFF00E1FF);
    public final BoolSetting toggleNotifications = new BoolSetting("Toggle notifications", "Show a toast when modules are toggled", true);
    public final BoolSetting customMenu = new BoolSetting("Nexus title screen", "Replace the title screen background", true);
    public final BoolSetting blurBackground = new BoolSetting("GUI dimming", "Dim the world behind Nexus screens", true);

    public List<Setting<?>> all() { return List.of(theme, customAccent, customAccent2, toggleNotifications, customMenu, blurBackground); }

    public JsonObject save() {
        JsonObject o = new JsonObject();
        for (Setting<?> s : all()) o.add(s.name, s.toJson());
        return o;
    }

    public void load(JsonObject o) {
        if (o == null) return;
        for (Setting<?> s : all()) if (o.has(s.name)) s.fromJson(o.get(s.name));
    }

    public int accent(Edition e) {
        return switch (theme.get()) {
            case "Violet" -> 0xFFB45CFF;
            case "Cyan" -> 0xFF00E1FF;
            case "Ocean" -> 0xFF3D7BFF;
            case "Custom" -> customAccent.get();
            default -> e.accent;
        };
    }

    public int accent2(Edition e) {
        return switch (theme.get()) {
            case "Violet" -> 0xFF6A4CFF;
            case "Cyan" -> 0xFF3D7BFF;
            case "Ocean" -> 0xFF00E1FF;
            case "Custom" -> customAccent2.get();
            default -> e.accent2;
        };
    }
}
