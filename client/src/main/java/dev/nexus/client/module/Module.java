package dev.nexus.client.module;

import com.google.gson.JsonObject;
import dev.nexus.client.NexusClient;
import dev.nexus.client.core.Edition;
import dev.nexus.client.core.ServerPolicy;
import dev.nexus.client.module.setting.KeySetting;
import dev.nexus.client.module.setting.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class Module {
    protected static final Minecraft mc = Minecraft.getInstance();

    public final String name;
    public final String description;
    public final Category category;
    /** Restricted modules affect gameplay; they obey {@link ServerPolicy}. */
    public final boolean restricted;
    /** Server-rules badge shown in the GUI. */
    public Compat compat;
    /** Modules switched on automatically when this one is enabled. */
    private final List<Class<? extends Module>> dependencies = new ArrayList<>();
    /** Free-form note shown in the GUI (version limits, "needs Baritone", ...). */
    private String compatibilityNote;
    private boolean enabled;
    private boolean favorite;
    private final List<Setting<?>> settings = new ArrayList<>();
    public final KeySetting keybind;

    protected Module(String name, String description, Category category) {
        this(name, description, category, false);
    }

    protected Module(String name, String description, Category category, boolean restricted) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.restricted = restricted;
        this.compat = restricted ? Compat.MAY_BREAK_RULES : Compat.CLIENT_SIDE;
        this.keybind = new KeySetting("Keybind", "Key that toggles this module", -1);
    }

    protected <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    /** Marks a non-restricted module that still reveals hidden information (ESP, finders). */
    protected void visualAdvantage() { if (!restricted) compat = Compat.VISUAL_ADVANTAGE; }

    protected void dependsOn(Class<? extends Module> dep) { dependencies.add(dep); }
    public List<Class<? extends Module>> dependencies() { return Collections.unmodifiableList(dependencies); }

    protected void note(String text) { compatibilityNote = text; }
    public String compatibilityNote() { return compatibilityNote; }

    public List<Setting<?>> settings() { return Collections.unmodifiableList(settings); }

    public boolean availableIn(Edition e) { return category.editions.contains(e); }

    /** Null when the module runs on this Minecraft version, else why it does not (see VersionSupport). */
    public String unsupportedReason() { return dev.nexus.client.compat.VersionSupport.unsupportedReason(name); }
    public boolean supportedOnThisVersion() { return unsupportedReason() == null; }
    public boolean isEnabled() { return enabled; }
    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean f) { favorite = f; }

    public void toggle() { setEnabled(!enabled); }

    public void setEnabled(boolean value) { setEnabled(value, true); }

    public void setEnabled(boolean value, boolean notify) {
        if (value == enabled) return;
        if (value) {
            if (!availableIn(NexusClient.get().edition())) return;
            if (!supportedOnThisVersion()) {
                if (notify) NexusClient.get().notifications().push(name, "Not available on " + dev.nexus.client.compat.VersionSupport.minecraftVersion(), 0xFFFF5470);
                return;
            }
            if (restricted && !ServerPolicy.restrictedAllowedHere()) {
                NexusClient.get().notifications().push(name, "Blocked on this server. Use /nexus server allow if its rules permit it.", 0xFFFF5470);
                return;
            }
        }
        enabled = value;
        if (value) {
            for (Class<? extends Module> dep : dependencies) {
                Module d = NexusClient.get().modules().get(dep);
                if (!d.isEnabled()) d.setEnabled(true, false);
            }
        }
        NexusClient.get().modules().onToggled(this, notify);
        try {
            if (value) onEnable(); else onDisable();
        } catch (Throwable t) {
            NexusClient.LOG.error("Module {} failed to {}", name, value ? "enable" : "disable", t);
        }
        if (notify && NexusClient.get().settings().toggleNotifications.get()) {
            NexusClient.get().notifications().push(name, value ? "Enabled" : "Disabled", value ? 0xFF4CFFB0 : 0xFFFF5470);
        }
    }

    protected void onEnable() {}
    protected void onDisable() {}
    public void onTick() {}
    public void onHud(GuiGraphics g, float tickDelta) {}
    /** Called after entities are drawn; use {@link dev.nexus.client.render.WorldRender} helpers. */
    public void onWorldRender(net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext ctx) {}

    /** Text shown next to the module in the ArrayList HUD, or null. */
    public String info() { return null; }

    protected boolean inWorld() { return mc.player != null && mc.level != null; }

    public JsonObject save() {
        JsonObject o = new JsonObject();
        o.addProperty("enabled", enabled);
        o.addProperty("favorite", favorite);
        o.add("key", keybind.toJson());
        JsonObject s = new JsonObject();
        for (Setting<?> set : settings) s.add(set.name, set.toJson());
        o.add("settings", s);
        return o;
    }

    public void load(JsonObject o) {
        if (o == null) return;
        if (o.has("favorite")) favorite = o.get("favorite").getAsBoolean();
        if (o.has("key")) keybind.fromJson(o.get("key"));
        if (o.has("settings")) {
            JsonObject s = o.getAsJsonObject("settings");
            for (Setting<?> set : settings) if (s.has(set.name)) set.fromJson(s.get(set.name));
        }
        boolean want = o.has("enabled") && o.get("enabled").getAsBoolean();
        setEnabled(want, false);
    }

    public void resetSettings() {
        for (Setting<?> s : settings) s.reset();
    }
}
