package dev.nexus.client.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Free text (edited inline in the ClickGUI). Length is capped so configs stay small. */
public final class TextSetting extends Setting<String> {
    public final int maxLength;

    public TextSetting(String name, String description, String def, int maxLength) {
        super(name, description, def);
        this.maxLength = maxLength;
    }

    public TextSetting(String name, String description, String def) { this(name, description, def, 64); }

    @Override public void set(String v) {
        if (v == null) v = "";
        value = v.length() > maxLength ? v.substring(0, maxLength) : v;
    }

    @Override public JsonElement toJson() { return new JsonPrimitive(value); }
    @Override public void fromJson(JsonElement e) { if (e != null && e.isJsonPrimitive()) set(e.getAsString()); }
}
