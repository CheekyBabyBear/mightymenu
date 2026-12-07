package dev.nexus.client.module.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Multi-select: any subset of a fixed list of options. */
public final class MultiSetting extends Setting<Set<String>> {
    public final List<String> options;

    public MultiSetting(String name, String description, List<String> options, String... defaults) {
        super(name, description, Collections.unmodifiableSet(new LinkedHashSet<>(List.of(defaults))));
        this.options = List.copyOf(options);
    }

    public boolean has(String option) { return value.contains(option); }

    public void toggle(String option) {
        if (!options.contains(option)) return;
        Set<String> next = new LinkedHashSet<>(value);
        if (!next.remove(option)) next.add(option);
        value = Collections.unmodifiableSet(next);
    }

    public String summary() {
        if (value.isEmpty()) return "None";
        if (value.size() == options.size()) return "All";
        return value.size() + " selected";
    }

    @Override public JsonElement toJson() {
        JsonArray a = new JsonArray();
        value.forEach(a::add);
        return a;
    }

    @Override public void fromJson(JsonElement e) {
        if (e == null || !e.isJsonArray()) return;
        Set<String> next = new LinkedHashSet<>();
        for (JsonElement x : e.getAsJsonArray()) if (options.contains(x.getAsString())) next.add(x.getAsString());
        value = Collections.unmodifiableSet(next);
    }
}
