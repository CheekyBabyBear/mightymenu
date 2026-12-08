package dev.nexus.client.modules.normal;


import dev.nexus.client.compat.Client;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.ColorSetting;
import dev.nexus.client.module.setting.ModeSetting;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;

/** Replaces the vanilla crosshair (wired through HudElementRegistry.replaceElement). */
public final class CustomCrosshair extends Module {
    private final ModeSetting style = add(new ModeSetting("Style", "Shape", "Cross", "Cross", "Dot", "Circle", "T"));
    private final NumberSetting size = add(new NumberSetting("Size", "Arm length", 5, 1, 20, 1));
    private final NumberSetting gap = add(new NumberSetting("Gap", "Space in the middle", 2, 0, 10, 1));
    private final NumberSetting thickness = add(new NumberSetting("Thickness", "Line width", 1, 1, 5, 1));
    private final ColorSetting color = add(new ColorSetting("Color", "Crosshair colour", 0xFFFFFFFF));
    private final BoolSetting targetColor = add(new BoolSetting("Target highlight", "Change colour when aiming at an entity", true));
    private final ColorSetting target = add(new ColorSetting("Target color", "Colour when aiming at an entity", 0xFFFF5470));
    private final BoolSetting outline = add(new BoolSetting("Outline", "Black outline", true));

    public CustomCrosshair() { super("Custom Crosshair", "Configurable crosshair", Category.VISUAL); }

    private void rect(GuiGraphics g, int x1, int y1, int x2, int y2, int c) {
        if (outline.get()) g.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xC0000000);
        g.fill(x1, y1, x2, y2, c);
    }

    public void draw(GuiGraphics g) {
        if (Client.hudHidden() || !mc.options.getCameraType().isFirstPerson()) return;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        int c = (targetColor.get() && mc.crosshairPickEntity instanceof LivingEntity) ? target.get() : color.get();
        int s = size.getInt(), gp = gap.getInt(), t = thickness.getInt(), h = t / 2;
        switch (style.get()) {
            case "Dot" -> rect(g, cx - h - 1, cy - h - 1, cx + h + 1, cy + h + 1, c);
            case "Circle" -> {
                int r = s;
                for (int a = 0; a < 360; a += 6) {
                    int px = cx + (int) Math.round(Math.cos(Math.toRadians(a)) * r), py = cy + (int) Math.round(Math.sin(Math.toRadians(a)) * r);
                    g.fill(px, py, px + t, py + t, c);
                }
                g.fill(cx, cy, cx + 1, cy + 1, c);
            }
            default -> {
                if (!style.is("T")) rect(g, cx - h, cy - gp - s, cx - h + t, cy - gp, c);
                rect(g, cx - h, cy + gp + 1, cx - h + t, cy + gp + 1 + s, c);
                rect(g, cx - gp - s, cy - h, cx - gp, cy - h + t, c);
                rect(g, cx + gp + 1, cy - h, cx + gp + 1 + s, cy - h + t, c);
            }
        }
    }
}
