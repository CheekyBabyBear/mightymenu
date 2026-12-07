package dev.nexus.client.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** ARGB colour, edited with the HSV picker in the ClickGUI. */
public final class ColorSetting extends Setting<Integer> {
    public ColorSetting(String name, String description, int argb) { super(name, description, argb); }

    public int alpha() { return (value >>> 24) & 0xFF; }

    @Override public JsonElement toJson() { return new JsonPrimitive(String.format("#%08X", value)); }
    @Override public void fromJson(JsonElement e) {
        if (e == null || !e.isJsonPrimitive()) return;
        String s = e.getAsString().replace("#", "");
        try { value = (int) Long.parseLong(s, 16); } catch (NumberFormatException ignored) {}
    }
}
