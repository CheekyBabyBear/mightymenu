package dev.nexus.client.modules.normal;

import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.module.setting.ColorSetting;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;

/** Base for single-line text HUD elements. */
public abstract class TextHud extends HudModule {
    protected final ColorSetting color = add(new ColorSetting("Color", "Text colour", 0xFFFFFFFF));

    protected TextHud(String name, String description, double x, double y) { super(name, description, x, y); }

    protected abstract String text(boolean editor);

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        String t = text(editor);
        width = Render.width(t) + 2;
        height = 9;
        Render.text(g, t, 1, 1, color.get());
    }
}
