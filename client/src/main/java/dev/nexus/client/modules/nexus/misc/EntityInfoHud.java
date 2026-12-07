package dev.nexus.client.modules.nexus.misc;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Counts nearby entities by type, most common first. */
public final class EntityInfoHud extends HudModule {
    private final NumberSetting rows = add(new NumberSetting("Rows", "Types to list", 6, 1, 15, 1));
    private List<Map.Entry<String, Integer>> top = List.of();
    private int total, timer;

    public EntityInfoHud() { super("Entity Info", "Nearby entity counts by type", Category.MISC, false, 0.75, 0.25); }

    @Override public void onTick() {
        if (!inWorld() || timer-- > 0) return;
        timer = 20;
        Map<String, Integer> m = new HashMap<>();
        total = 0;
        for (var e : mc.level.entitiesForRendering()) { m.merge(e.getType().getDescription().getString(), 1, Integer::sum); total++; }
        top = m.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(rows.getInt()).toList();
    }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        Render.text(g, "Entities: " + total, 0, 0, 0xFFFFFFFF);
        int y = 11, w = 70;
        for (var e : top) {
            String s = e.getValue() + "  " + e.getKey();
            Render.text(g, s, 0, y, 0xFFB8C0D0);
            w = Math.max(w, Render.width(s)); y += 10;
        }
        width = w; height = y - 1;
    }
}
