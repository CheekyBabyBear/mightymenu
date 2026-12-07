package dev.nexus.client.core;

import com.google.gson.JsonObject;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.ColorSetting;
import dev.nexus.client.module.setting.ModeSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.module.setting.Setting;

import java.util.ArrayList;
import java.util.List;

/**
 * Mode-wide settings that are not tied to one module (theme, animations, GUI layout...).
 * They are stored inside each profile, so Normal and Nexus mode have independent copies.
 */
public final class ClientSettings {
    public final ModeSetting theme = new ModeSetting("Theme", "Accent palette", "Christmas", "Christmas", "Frost", "Candy Cane", "Classic", "Custom");
    public final ColorSetting customAccent = new ColorSetting("Custom accent", "Primary accent when theme is Custom", 0xFFE63946)
            .visibleWhen(() -> theme.is("Custom"));
    public final ColorSetting customAccent2 = new ColorSetting("Custom accent 2", "Secondary accent when theme is Custom", 0xFF2FBF71)
            .visibleWhen(() -> theme.is("Custom"));
    public final BoolSetting snowfall = new BoolSetting("Snowfall", "Gentle snow behind Nexus menus", true);
    public final NumberSetting snowDensity = new NumberSetting("Snow density", "How many snowflakes are drawn", 70, 10, 200, 5)
            .visibleWhen(snowfall::get);
    public final ModeSetting animations = new ModeSetting("Animation quality", "Menu animations. Low/Off saves a little GPU time in menus", "High", "High", "Low", "Off");
    public final BoolSetting toggleNotifications = new BoolSetting("Toggle notifications", "Show a toast when modules are toggled", true);
    public final BoolSetting customMenu = new BoolSetting("Nexus main menu", "Replace the vanilla title screen with the Nexus menu", true);
    public final BoolSetting blurBackground = new BoolSetting("GUI dimming", "Dim the world behind Nexus screens", true);
    public final BoolSetting winterBackgrounds = new BoolSetting("Winter menu backgrounds", "Snowy night background behind Singleplayer, Multiplayer, Options and other menus", true);
    public final BoolSetting nexusButtons = new BoolSetting("Nexus buttons", "Rounded frosted buttons in every menu instead of the stone texture", true);
    public final BoolSetting compatBadges = new BoolSetting("Server-rule badges", "Show the server-rules badge on every module", true);

    // Click GUI window layout (per mode, not shown on the Theme page)
    public final NumberSetting guiX = new NumberSetting("gui.x", "", -1, -1, 10000, 1);
    public final NumberSetting guiY = new NumberSetting("gui.y", "", -1, -1, 10000, 1);
    public final NumberSetting guiW = new NumberSetting("gui.w", "", 560, 360, 2000, 1);
    public final NumberSetting guiH = new NumberSetting("gui.h", "", 340, 220, 1500, 1);

    /** Settings shown on the Theme page. */
    public List<Setting<?>> all() {
        return List.of(theme, customAccent, customAccent2, snowfall, snowDensity, animations, toggleNotifications, customMenu, winterBackgrounds, nexusButtons, blurBackground, compatBadges);
    }

    private List<Setting<?>> persisted() {
        List<Setting<?>> l = new ArrayList<>(all());
        l.addAll(List.of(guiX, guiY, guiW, guiH));
        return l;
    }

    public JsonObject save() {
        JsonObject o = new JsonObject();
        for (Setting<?> s : persisted()) o.add(s.name, s.toJson());
        return o;
    }

    public void load(JsonObject o) {
        for (Setting<?> s : persisted()) s.reset();
        if (o == null) return;
        for (Setting<?> s : persisted()) if (o.has(s.name)) s.fromJson(o.get(s.name));
    }

    /** 0 = off, 1 = low, 2 = high. */
    public int animationLevel() { return animations.is("Off") ? 0 : animations.is("Low") ? 1 : 2; }

    public int accent(Edition e) {
        return switch (theme.get()) {
            case "Frost" -> 0xFF8FD3FF;
            case "Candy Cane" -> 0xFFFF4D5E;
            case "Classic" -> 0xFFB45CFF;
            case "Custom" -> customAccent.get();
            default -> e.accent; // Christmas: evergreen for Normal, holly red for Nexus
        };
    }

    public int accent2(Edition e) {
        return switch (theme.get()) {
            case "Frost" -> 0xFFE8F6FF;
            case "Candy Cane" -> 0xFFFFFFFF;
            case "Classic" -> 0xFF00E1FF;
            case "Custom" -> customAccent2.get();
            default -> e == Edition.NORMAL ? 0xFFE63946 : 0xFF2FBF71; // the other festive colour
        };
    }
}
