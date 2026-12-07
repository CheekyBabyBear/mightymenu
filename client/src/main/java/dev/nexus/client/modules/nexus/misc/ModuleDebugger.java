package dev.nexus.client.modules.nexus.misc;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.ModuleProfiler;
import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Locale;

/** Live list of the modules costing the most time per frame/tick (from the module profiler). */
public final class ModuleDebugger extends HudModule {
    private final NumberSetting rows = add(new NumberSetting("Rows", "Modules to list", 6, 1, 20, 1));

    public ModuleDebugger() { super("Module Debugger", "Shows which modules cost the most time", Category.MISC, false, 0.75, 0.45); }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        String head = String.format(Locale.ROOT, "Modules: %.0f µs total", ModuleProfiler.totalMicros());
        Render.text(g, head, 0, 0, 0xFFFFFFFF);
        int y = 11, w = Render.width(head), n = 0;
        for (var e : ModuleProfiler.snapshot()) {
            if (n++ >= rows.getInt()) break;
            String s = String.format(Locale.ROOT, "%6.1f µs  %s", e.avgMicros(), e.module().name);
            Render.text(g, s, 0, y, 0xFFB8C0D0);
            w = Math.max(w, Render.width(s)); y += 10;
        }
        width = w; height = y - 1;
    }
}
