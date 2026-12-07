package dev.nexus.client.modules.normal;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Comparator;
import java.util.List;

/** The classic "ArrayList": enabled modules sorted by width, with the edition badge on top. */
public final class ModuleListHud extends HudModule {
    public ModuleListHud() {
        super("Module List", "Lists enabled modules and the active edition", 0.80, 0.0);
        background.set(false);
        setEnabledDefault();
    }

    private void setEnabledDefault() { /* enabled by default via config defaults */ }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        var nc = NexusClient.get();
        String badge = "NEXUS CLIENT  " + nc.edition().display.toUpperCase();
        int bw = Render.width(badge) + 10;
        Render.glass(g, 0, 0, bw, 13, 4);
        Render.accentBar(g, 2, 11, bw - 2, 12);
        Render.text(g, badge, 5, 2, 0xFFFFFFFF);
        List<Module> on = nc.modules().modules().stream().filter(Module::isEnabled).filter(m -> !(m instanceof HudModule))
                .sorted(Comparator.comparingInt((Module m) -> -Render.width(label(m)))).toList();
        int y = 16, w = bw;
        int i = 0;
        for (Module m : on) {
            String l = label(m);
            int c = Render.lerpColor(nc.accent(), nc.accent2(), on.size() <= 1 ? 0 : i / (float) (on.size() - 1));
            g.fill(0, y - 1, Render.width(l) + 6, y + 9, 0x90101016);
            g.fill(0, y - 1, 1, y + 9, c);
            Render.text(g, l, 4, y, c);
            w = Math.max(w, Render.width(l) + 6);
            y += 10; i++;
        }
        width = w;
        height = y;
    }

    private static String label(Module m) {
        String info = m.info();
        return info == null ? m.name : m.name + " §7" + info;
    }
}
