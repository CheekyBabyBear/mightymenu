package dev.nexus.client.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class NumberSetting extends Setting<Double> {
    public final double min, max, step;

    public NumberSetting(String name, String description, double def, double min, double max, double step) {
        super(name, description, def);
        this.min = min; this.max = max; this.step = step;
    }

    @Override public void set(Double v) {
        double c = Math.max(min, Math.min(max, v));
        if (step > 0) c = Math.round((c - min) / step) * step + min;
        value = Math.max(min, Math.min(max, c));
    }

    public float getFloat() { return value.floatValue(); }
    public int getInt() { return (int) Math.round(value); }
    public String display() { return step >= 1 ? String.valueOf(getInt()) : String.format(java.util.Locale.ROOT, "%.2f", value); }

    @Override public JsonElement toJson() { return new JsonPrimitive(value); }
    @Override public void fromJson(JsonElement e) { if (e != null && e.isJsonPrimitive()) set(e.getAsDouble()); }
}
