package dev.nexus.client.module.hud;

import com.google.gson.JsonObject;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A draggable HUD element. Position is stored as a fraction of the screen so layouts
 * survive window resizes; the HUD editor moves elements by updating x/y.
 */
public abstract class HudModule extends Module {
    public double x, y; // 0..1 of the screen
    protected int width = 40, height = 12;
    public final NumberSetting scale = add(new NumberSetting("Scale", "Element size", 1.0, 0.5, 3.0, 0.05));
    public final BoolSetting background = add(new BoolSetting("Background", "Draw a glass panel behind the element", true));

    protected HudModule(String name, String description, double x, double y) {
        this(name, description, Category.HUD, false, x, y);
    }

    protected HudModule(String name, String description, Category category, boolean restricted, double x, double y) {
        super(name, description, category, restricted);
        this.x = x;
        this.y = y;
    }

    /** Draws the element at the origin and returns nothing; must set width/height. */
    protected abstract void draw(GuiGraphics g, float tickDelta, boolean editor);

    public int screenX() { return (int) Math.round(x * mc.getWindow().getGuiScaledWidth()); }
    public int screenY() { return (int) Math.round(y * mc.getWindow().getGuiScaledHeight()); }
    public int scaledW() { return (int) Math.ceil(width * scale.get()); }
    public int scaledH() { return (int) Math.ceil(height * scale.get()); }

    public void render(GuiGraphics g, float tickDelta, boolean editor) {
        int sx = screenX(), sy = screenY();
        g.pose().pushMatrix();
        g.pose().translate(sx, sy);
        g.pose().scale(scale.getFloat(), scale.getFloat());
        if (background.get()) Render.glass(g, -2, -2, width + 2, height + 2, 4);
        draw(g, tickDelta, editor);
        g.pose().popMatrix();
    }

    @Override
    public void onHud(GuiGraphics g, float tickDelta) {
        render(g, tickDelta, false);
    }

    public void moveTo(int px, int py) {
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        px = Math.max(0, Math.min(sw - scaledW(), px));
        py = Math.max(0, Math.min(sh - scaledH(), py));
        x = px / (double) sw;
        y = py / (double) sh;
    }

    @Override
    public JsonObject save() {
        JsonObject o = super.save();
        o.addProperty("x", x);
        o.addProperty("y", y);
        return o;
    }

    @Override
    public void load(JsonObject o) {
        if (o != null && o.has("x")) { x = o.get("x").getAsDouble(); y = o.get("y").getAsDouble(); }
        super.load(o);
    }
}
