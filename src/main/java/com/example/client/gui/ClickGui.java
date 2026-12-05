package com.example.client.gui;

import com.example.client.Client;
import com.example.client.Module;
import com.example.client.Setting;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class ClickGui extends Screen {
    static final int M = 16, CW = 150, CH = 60, GAP = 8, PW = 168;

    private static Module.Category tab = Module.Category.COMBAT;
    private static Module selected = null;

    private float scroll = 0, maxScroll = 0, openAnim = 0;
    private Setting.Num sliding;
    private int slideX, slideW;
    private int gridY = 52, gridBottom = 200, cols = 1;

    public ClickGui() { super(Text.literal("ClickGui")); }

    @Override public boolean shouldPause() { return false; }

    // ---------- helpers ----------
    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void ding(boolean on) {
        if (client == null) return;
        float pitch = on ? 1.6f : 1.0f;
        Object[] sounds = { SoundEvents.BLOCK_NOTE_BLOCK_BELL, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value() };
        try {
            // Find the "make a UI sound" method no matter what this Minecraft version calls it
            for (java.lang.reflect.Method m : PositionedSoundInstance.class.getMethods()) {
                if (!java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length != 2 || p[1] != float.class) continue;
                if (!SoundInstance.class.isAssignableFrom(m.getReturnType())) continue;
                for (Object snd : sounds) {
                    if (p[0].isInstance(snd)) {
                        client.getSoundManager().play((SoundInstance) m.invoke(null, snd, pitch));
                        return;
                    }
                }
            }
        } catch (Exception ignored) { }
    }

    private void toggleModule(Module m) { m.toggle(); ding(m.isEnabled()); }

    private int tabX(int index) {
        int x = M;
        Module.Category[] cats = Module.Category.values();
        for (int i = 0; i < index; i++) x += textRenderer.getWidth(cats[i].label) + 20 + 6;
        return x;
    }
    private int tabW(int index) { return textRenderer.getWidth(Module.Category.values()[index].label) + 20; }

    private void layout() {
        gridY = 52;
        gridBottom = height - 20;
        int usable = width - 2 * M - (selected != null ? PW + GAP : 0);
        cols = Math.max(1, (usable + GAP) / (CW + GAP));
        int count = Client.inCategory(tab).size();
        int rows = (count + cols - 1) / cols;
        int contentH = rows * (CH + GAP);
        maxScroll = Math.max(0, contentH - (gridBottom - gridY));
        scroll = Math.max(0, Math.min(maxScroll, scroll));
    }

    private int cardX(int i) { return M + (i % cols) * (CW + GAP); }
    private int cardY(int i) { return gridY + (i / cols) * (CH + GAP) - (int) scroll; }

    private List<OrderedText> descLines() {
        return textRenderer.wrapLines(Text.literal(selected.description), PW - 20);
    }
    private int settingsStartY() { return gridY + 22 + Math.min(3, descLines().size()) * 10 + 6; }
    private static int rowH(Setting s) { return s instanceof Setting.Num ? 28 : 18; }
    private int panelH() {
        int h = settingsStartY() - gridY + 8;
        for (Setting s : selected.settings) h += rowH(s);
        return h;
    }
    private int panelX() { return width - M - PW; }

    // ---------- drawing ----------
    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int a = (int) (240 * openAnim);
        ctx.fillGradient(0, 0, width, height, (a << 24) | 0x0E6B78, (a << 24) | 0x07303F);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        openAnim = Math.min(1f, openAnim + 0.1f);
        super.render(ctx, mx, my, delta);
        layout();

        ctx.drawTextWithShadow(textRenderer, Text.literal("MightyMenu").formatted(Formatting.BOLD), M, 10, 0xFFFFFFFF);

        // tabs
        Module.Category[] cats = Module.Category.values();
        for (int i = 0; i < cats.length; i++) {
            int x = tabX(i), w = tabW(i), y = 26;
            boolean on = cats[i] == tab, hov = in(mx, my, x, y, w, 16);
            Draw.roundRect(ctx, x, y, w, 16, 8, on ? 0x66FFFFFF : (hov ? 0x40FFFFFF : 0x24FFFFFF));
            Draw.roundBorder(ctx, x, y, w, 16, 8, on ? 0xCCFFFFFF : 0x55FFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(cats[i].label), x + w / 2, y + 4, 0xFFFFFFFF);
        }

        // cards
        List<Module> mods = Client.inCategory(tab);
        ctx.enableScissor(0, gridY, width, gridBottom);
        for (int i = 0; i < mods.size(); i++) {
            int x = cardX(i), y = cardY(i);
            if (y + CH < gridY || y > gridBottom) continue;
            drawCard(ctx, mods.get(i), x, y, mx, my);
        }
        ctx.disableScissor();

        if (selected != null) drawPanel(ctx, mx, my);

        ctx.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Click: on/off  |  Right-click: settings  |  Scroll: more"),
                width / 2, height - 14, 0xFFB5DDE0);
    }

    private void drawCard(DrawContext ctx, Module m, int x, int y, int mx, int my) {
        boolean hover = in(mx, my, x, y, CW, CH) && my >= gridY && my < gridBottom;
        Draw.roundRect(ctx, x + 1, y + 2, CW, CH, 9, 0x30000000);
        Draw.roundRect(ctx, x, y, CW, CH, 9, hover ? 0x4CFFFFFF : 0x36FFFFFF);
        Draw.roundBorder(ctx, x, y, CW, CH, 9, m == selected ? 0xFF7CF5E8 : 0x66FFFFFF);

        // icon bubble with the first letter
        int icx = x + 22, icy = y + 22;
        Draw.disc(ctx, icx, icy, 13, 0x30FFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(m.name.substring(0, 1)).formatted(Formatting.BOLD),
                icx, icy - 4, 0xFFFFFFFF);

        ctx.drawTextWithShadow(textRenderer, Text.literal(m.name).formatted(Formatting.BOLD), x + 42, y + 7, 0xFFFFFFFF);
        List<OrderedText> lines = textRenderer.wrapLines(Text.literal(m.description), CW - 50);
        for (int i = 0; i < Math.min(2, lines.size()); i++)
            ctx.drawTextWithShadow(textRenderer, lines.get(i), x + 42, y + 19 + i * 10, 0xFFCDE9EC);

        if (!m.settings.isEmpty()) {
            Draw.roundRect(ctx, x + 10, y + 42, 50, 12, 6, 0x30FFFFFF);
            Draw.roundBorder(ctx, x + 10, y + 42, 50, 12, 6, 0x66FFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Settings"), x + 35, y + 44, 0xFFFFFFFF);
        }

        m.toggleAnim += ((m.isEnabled() ? 1f : 0f) - m.toggleAnim) * 0.25f;
        Draw.toggle(ctx, x + CW - 36, y + 42, m.toggleAnim);
    }

    private void drawPanel(DrawContext ctx, int mx, int my) {
        int px = panelX(), py = gridY, ph = panelH();
        Draw.roundRect(ctx, px + 1, py + 2, PW, ph, 9, 0x30000000);
        Draw.roundRect(ctx, px, py, PW, ph, 9, 0x40FFFFFF);
        Draw.roundBorder(ctx, px, py, PW, ph, 9, 0x88FFFFFF);

        ctx.drawTextWithShadow(textRenderer, Text.literal(selected.name).formatted(Formatting.BOLD), px + 10, py + 8, 0xFFFFFFFF);
        boolean hx = in(mx, my, px + PW - 18, py + 4, 14, 14);
        ctx.drawTextWithShadow(textRenderer, "x", px + PW - 14, py + 8, hx ? 0xFFFF7777 : 0xFFFFFFFF);

        List<OrderedText> lines = descLines();
        for (int i = 0; i < Math.min(3, lines.size()); i++)
            ctx.drawTextWithShadow(textRenderer, lines.get(i), px + 10, py + 22 + i * 10, 0xFFCDE9EC);

        int sy = settingsStartY();
        for (Setting s : selected.settings) {
            if (s instanceof Setting.Bool b) {
                b.anim += ((b.value ? 1f : 0f) - b.anim) * 0.25f;
                ctx.drawTextWithShadow(textRenderer, b.name, px + 10, sy + 5, 0xFFFFFFFF);
                Draw.toggle(ctx, px + PW - 36, sy + 3, b.anim);
            } else if (s instanceof Setting.Num n) {
                ctx.drawTextWithShadow(textRenderer, n.name, px + 10, sy + 2, 0xFFFFFFFF);
                String v = String.format("%.2f", n.value);
                ctx.drawTextWithShadow(textRenderer, v, px + PW - 10 - textRenderer.getWidth(v), sy + 2, 0xFFCDE9EC);
                int sx = px + 10, sw = PW - 20;
                Draw.roundRect(ctx, sx, sy + 16, sw, 4, 2, 0x55FFFFFF);
                int fw = (int) (sw * n.fraction());
                if (fw > 0) Draw.roundRect(ctx, sx, sy + 16, fw, 4, 2, 0xFF3DDCCB);
                Draw.disc(ctx, sx + fw, sy + 18, 4, 0xFFFFFFFF);
            }
            sy += rowH(s);
        }
    }

    // ---------- input ----------
    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int btn = click.button();

        // tabs
        Module.Category[] cats = Module.Category.values();
        for (int i = 0; i < cats.length; i++) {
            if (in(mx, my, tabX(i), 26, tabW(i), 16)) { tab = cats[i]; scroll = 0; return true; }
        }

        // settings panel
        if (selected != null) {
            int px = panelX(), py = gridY;
            if (in(mx, my, px, py, PW, panelH())) {
                if (in(mx, my, px + PW - 18, py + 4, 14, 14)) { selected = null; return true; }
                int sy = settingsStartY();
                for (Setting s : selected.settings) {
                    int rh = rowH(s);
                    if (my >= sy && my < sy + rh && btn == 0) {
                        if (s instanceof Setting.Bool b) { b.value = !b.value; ding(b.value); }
                        else if (s instanceof Setting.Num n) {
                            sliding = n; slideX = px + 10; slideW = PW - 20;
                            n.setFromFraction((mx - slideX) / slideW);
                        }
                        return true;
                    }
                    sy += rh;
                }
                return true;
            }
        }

        // cards
        if (my >= gridY && my < gridBottom) {
            List<Module> mods = Client.inCategory(tab);
            for (int i = 0; i < mods.size(); i++) {
                int x = cardX(i), y = cardY(i);
                if (!in(mx, my, x, y, CW, CH)) continue;
                Module m = mods.get(i);
                if (btn == 1) { selected = (selected == m) ? null : m; return true; }
                if (btn == 0) {
                    if (!m.settings.isEmpty() && in(mx, my, x + 10, y + 42, 50, 12)) selected = m;
                    else toggleModule(m);
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double ox, double oy) {
        if (sliding != null) {
            sliding.setFromFraction((click.x() - slideX) / slideW);
            return true;
        }
        return super.mouseDragged(click, ox, oy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        sliding = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double hAmount, double vAmount) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - (float) vAmount * 18f));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
        return super.keyPressed(input);
    }
}
