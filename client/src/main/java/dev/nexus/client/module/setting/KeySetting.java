package dev.nexus.client.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** GLFW key code; -1 means unbound. */
public final class KeySetting extends Setting<Integer> {
    public KeySetting(String name, String description, int def) { super(name, description, def); }
    @Override public JsonElement toJson() { return new JsonPrimitive(value); }
    @Override public void fromJson(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsInt(); }
}
