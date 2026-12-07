package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.core.Edition;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.ColorSetting;
import dev.nexus.client.module.setting.KeySetting;
import dev.nexus.client.module.setting.ModeSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.module.setting.Setting;
import dev.nexus.client.util.Keys;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Nexus ClickGUI: category sidebar, search, module cards with expandable settings,
 * favourites, keybind editor, HSV colour picker, profiles and theme pages.
 * Everything is drawn with {@link Render} primitives so it needs no textures.
 */
public final class ClickGuiScreen extends Screen {
    private static final int ROW_H = 22, SET_H = 16, SIDEBAR_W = 104;
    private static Page lastPage = new Page(Category.HUD, null);

    private record Page(Category category, String special) {}

    private final NexusClient nc = NexusClient.get();
    private EditBox search;
    private Page page = lastPage;
    private final Map<Module, Float> expandAnim = new HashMap<>();
    private final Map<Module, Boolean> expanded = new HashMap<>();
    private final Map<Module, Float> toggleAnim = new HashMap<>();
    private double scroll, scrollTarget;
    private float open;
    private Setting<?> listening;      // keybind being edited
    private Module listeningModule;
    private NumberSetting dragging;    // slider being dragged
    private int dragX1, dragX2;
    private ColorSetting colorDrag; private int colorPart; private int colorX1, colorX2;
    private EditBox profileName;
    private String status = "";

    // layout cache
    private int px1, py1, px2, py2;
    private final List<Hit> hits = new ArrayList<>();

    private record Hit(int x1, int y1, int x2, int y2, Runnable click, Runnable rightClick) {}

    public ClickGuiScreen() {
        super(Component.literal("Nexus Client"));
    }

    @Override
    protected void init() {
        int w = Math.min(520, width - 20), h = Math.min(330, height - 20);
        px1 = (width - w) / 2; py1 = (height - h) / 2; px2 = px1 + w; py2 = py1 + h;
        if (!nc.modules().categories().contains(page.category) && page.special == null) page = new Page(Category.HUD, null);
        String prev = search == null ? "" : search.getValue();
        search = new EditBox(font, px1 + SIDEBAR_W + 10, py1 + 8, 150, 14, Component.literal("Search"));
        search.setHint(Component.literal("Search modules..."));
        search.setBordered(false);
        search.setValue(prev);
        search.setResponder(s -> { scrollTarget = 0; });
        addRenderableWidget(search);
        profileName = new EditBox(font, px1 + SIDEBAR_W + 14, py1 + 52, 120, 14, Component.literal("Profile"));
        profileName.setHint(Component.literal("new-profile"));
        profileName.setMaxLength(32);
        profileName.visible = "Profiles".equals(page.special);
        addRenderableWidget(profileName);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (nc.settings().blurBackground.get()) g.fillGradient(0, 0, width, height, 0x90000000, 0xB0050510);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        open = Render.approach(open, 1f, 0.18f);
        scroll = Render.approach((float) scroll, (float) scrollTarget, 0.3f);
        hits.clear();
        renderBackground(g, mx, my, delta);
        int accent = nc.accent(), accent2 = nc.accent2();
        int slide = (int) ((1 - open) * 20);
        g.pose().pushMatrix();
        g.pose().translate(0, slide);

        // panel
        Render.glass(g, px1, py1, px2, py2, 10);
        Render.roundRect(g, px1, py1, px1 + SIDEBAR_W, py2, 10, 0x60000000);

        // logo + edition badge
        Render.text(g, "NEXUS", px1 + 12, py1 + 10, accent);
        Render.text(g, "CLIENT", px1 + 12 + Render.width("NEXUS "), py1 + 10, 0xFFFFFFFF);
        Edition e = nc.edition();
        int bx = px1 + 10, by = py1 + 24;
        Render.roundRect(g, bx, by, bx + SIDEBAR_W - 20, by + 14, 4, Render.withAlpha(e.accent, 0x40));
        Render.textCentered(g, e.display.toUpperCase() + " EDITION", bx + (SIDEBAR_W - 20) / 2, by + 3, e.accent);

        // sidebar entries
        int y = py1 + 46;
        y = sidebarEntry(g, mx, my, y, "★ Favorites", new Page(null, "Favorites"));
        for (Category c : nc.modules().categories()) y = sidebarEntry(g, mx, my, y, c.display, new Page(c, null));
        y += 4;
        y = sidebarEntry(g, mx, my, y, "Profiles", new Page(null, "Profiles"));
        y = sidebarEntry(g, mx, my, y, "Theme", new Page(null, "Theme"));

        // bottom buttons
        int bby = py2 - 38;
        button(g, mx, my, px1 + 8, bby, px1 + SIDEBAR_W - 8, bby + 14, "HUD Editor", () -> minecraft.setScreen(new HudEditorScreen(this)));
        button(g, mx, my, px1 + 8, bby + 17, px1 + SIDEBAR_W - 8, bby + 31, "Switch edition", () -> minecraft.setScreen(new EditionScreen(this)));

        // search bar background
        Render.roundRect(g, px1 + SIDEBAR_W + 6, py1 + 5, px1 + SIDEBAR_W + 166, py1 + 21, 5, 0x70000000);
        String title = page.special != null ? page.special : page.category.display;
        if (!search.getValue().isBlank()) title = "Search";
        Render.text(g, title, px2 - 12 - Render.width(title), py1 + 9, 0xFFB8B8C8);
        Render.accentBar(g, px1 + SIDEBAR_W + 6, py1 + 25, px2 - 8, py1 + 26);

        // content
        int cx1 = px1 + SIDEBAR_W + 6, cy1 = py1 + 30, cx2 = px2 - 8, cy2 = py2 - 8;
        profileName.visible = "Profiles".equals(page.special) && search.getValue().isBlank();
        g.enableScissor(cx1, cy1, cx2, cy2);
        if (!search.getValue().isBlank()) drawModules(g, mx, my, cx1, cy1, cx2, cy2, nc.modules().search(search.getValue()));
        else if ("Favorites".equals(page.special)) drawModules(g, mx, my, cx1, cy1, cx2, cy2, nc.modules().modules().stream().filter(Module::isFavorite).toList());
        else if ("Profiles".equals(page.special)) drawProfiles(g, mx, my, cx1, cy1, cx2);
        else if ("Theme".equals(page.special)) drawSettingsList(g, mx, my, cx1 + 4, cy1 + 4, cx2 - 4, nc.settings().all(), null);
        else drawModules(g, mx, my, cx1, cy1, cx2, cy2, nc.modules().byCategory(page.category));
        g.disableScissor();
        if (!status.isEmpty()) Render.text(g, status, cx1 + 4, py2 - 4 - 9, 0xFF8888A0);
        g.pose().popMatrix();

        super.render(g, mx, my, delta);
        // accent glow line at top
        g.fill(px1 + 12, py1, px2 - 12, py1 + 1, Render.withAlpha(accent2, 0xAA));
    }

    private int sidebarEntry(GuiGraphics g, int mx, int my, int y, String label, Page target) {
        boolean sel = search.getValue().isBlank() && ((target.special != null && target.special.equals(page.special)) || (target.special == null && page.special == null && target.category == page.category));
        boolean hov = Render.hovered(mx, my, px1 + 6, y, px1 + SIDEBAR_W - 6, y + 15);
        if (sel) Render.roundRect(g, px1 + 6, y, px1 + SIDEBAR_W - 6, y + 15, 4, Render.withAlpha(nc.accent(), 0x50));
        else if (hov) Render.roundRect(g, px1 + 6, y, px1 + SIDEBAR_W - 6, y + 15, 4, 0x30FFFFFF);
        if (sel) g.fill(px1 + 6, y + 3, px1 + 8, y + 12, nc.accent());
        Render.text(g, label, px1 + 13, y + 4, sel ? 0xFFFFFFFF : 0xFFB8B8C8);
        hits.add(new Hit(px1 + 6, y, px1 + SIDEBAR_W - 6, y + 15, () -> { page = target; lastPage = target; search.setValue(""); scrollTarget = 0; status = ""; }, null));
        return y + 17;
    }

    private void button(GuiGraphics g, int mx, int my, int x1, int y1, int x2, int y2, String label, Runnable r) {
        boolean hov = Render.hovered(mx, my, x1, y1, x2, y2);
        Render.roundRect(g, x1, y1, x2, y2, 4, hov ? Render.withAlpha(nc.accent(), 0x70) : 0x50FFFFFF);
        Render.textCentered(g, label, (x1 + x2) / 2, y1 + (y2 - y1 - 8) / 2, 0xFFFFFFFF);
        hits.add(new Hit(x1, y1, x2, y2, r, null));
    }

    private void drawModules(GuiGraphics g, int mx, int my, int x1, int y1, int x2, int y2, List<Module> list) {
        int y = y1 + 4 - (int) scroll;
        int total = 0;
        for (Module m : list) {
            float ex = Render.approach(expandAnim.getOrDefault(m, 0f), expanded.getOrDefault(m, false) ? 1f : 0f, 0.3f);
            expandAnim.put(m, ex);
            List<Setting<?>> vis = new ArrayList<>();
            for (Setting<?> s : m.settings()) if (s.isVisible()) vis.add(s);
            int setH = settingsHeight(vis) + SET_H + 6; // + keybind row
            int h = ROW_H + (int) (setH * ex);
            boolean inView = y + h >= y1 && y <= y2;
            if (inView) {
                boolean hov = Render.hovered(mx, my, x1 + 2, y, x2 - 2, y + ROW_H) && my >= y1 && my < y2;
                Render.roundRect(g, x1 + 2, y, x2 - 2, y + h - 2, 6, hov ? 0x50202030 : 0x40181822);
                float ta = Render.approach(toggleAnim.getOrDefault(m, m.isEnabled() ? 1f : 0f), m.isEnabled() ? 1f : 0f, 0.3f);
                toggleAnim.put(m, ta);
                if (ta > 0.01f) g.fill(x1 + 2, y + 4, x1 + 4, y + ROW_H - 6, Render.alpha(nc.accent(), ta));
                Render.text(g, m.name, x1 + 10, y + 3, m.isEnabled() ? 0xFFFFFFFF : 0xFFC8C8D8);
                if (m.restricted) Render.text(g, "⚠", x1 + 12 + Render.width(m.name), y + 3, 0xFFFFD166);
                Render.text(g, trim(m.description, x2 - x1 - 90), x1 + 10, y + 12, 0xFF7A7A90);
                // toggle switch
                int sx = x2 - 34, sy = y + 6;
                Render.roundRect(g, sx, sy, sx + 22, sy + 10, 5, Render.lerpColor(0xFF2A2A36, nc.accent(), ta));
                int knob = sx + 1 + (int) (12 * ta);
                Render.roundRect(g, knob, sy + 1, knob + 8, sy + 9, 4, 0xFFFFFFFF);
                // favourite star
                Render.text(g, m.isFavorite() ? "★" : "☆", x2 - 48, y + 7, m.isFavorite() ? 0xFFFFD166 : 0xFF555566);
                if (my >= y1 && my < y2) {
                    hits.add(new Hit(x2 - 50, y + 4, x2 - 38, y + 18, () -> m.setFavorite(!m.isFavorite()), null));
                    hits.add(new Hit(x1 + 2, y, x2 - 2, y + ROW_H, m::toggle, () -> expanded.put(m, !expanded.getOrDefault(m, false))));
                }
                if (ex > 0.02f) {
                    int sy1 = y + ROW_H, sy2 = y + h - 4;
                    g.enableScissor(x1, Math.max(y1, sy1), x2, Math.min(y2, sy2));
                    int yy = drawSettingsList(g, mx, my, x1 + 12, sy1, x2 - 10, vis, m);
                    drawKeyRow(g, mx, my, x1 + 12, yy, x2 - 10, m);
                    g.disableScissor();
                }
            }
            y += h + 2;
            total += h + 2;
        }
        if (list.isEmpty()) Render.textCentered(g, "Nothing here yet", (x1 + x2) / 2, y1 + 30, 0xFF7A7A90);
        double maxScroll = Math.max(0, total - (y2 - y1) + 8);
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
    }

    private int settingsHeight(List<Setting<?>> vis) {
        int h = 0;
        for (Setting<?> s : vis) h += s instanceof ColorSetting cs && colorOpen.containsKey(cs) ? SET_H + 34 : SET_H;
        return h;
    }

    private final Map<ColorSetting, Boolean> colorOpen = new HashMap<>();

    /** Draws settings rows; returns the y after the last row. */
    private int drawSettingsList(GuiGraphics g, int mx, int my, int x1, int y, int x2, List<Setting<?>> list, Module owner) {
        for (Setting<?> s : list) {
            if (!s.isVisible()) continue;
            Render.text(g, s.name, x1, y + 4, 0xFFC8C8D8);
            boolean hovRow = Render.hovered(mx, my, x1, y, x2, y + SET_H);
            if (hovRow) status = s.description;
            if (s instanceof BoolSetting b) {
                int sx = x2 - 20;
                Render.roundRect(g, sx, y + 4, sx + 18, y + 12, 4, b.get() ? nc.accent() : 0xFF2A2A36);
                int k = b.get() ? sx + 11 : sx + 1;
                Render.roundRect(g, k, y + 5, k + 6, y + 11, 3, 0xFFFFFFFF);
                hits.add(new Hit(x1, y, x2, y + SET_H, b::toggle, b::reset));
            } else if (s instanceof NumberSetting n) {
                int sx1 = x2 - 110, sx2 = x2 - 30;
                double t = (n.get() - n.min) / (n.max - n.min);
                Render.roundRect(g, sx1, y + 7, sx2, y + 10, 1, 0xFF2A2A36);
                Render.roundRect(g, sx1, y + 7, sx1 + (int) ((sx2 - sx1) * t), y + 10, 1, nc.accent());
                int kx = sx1 + (int) ((sx2 - sx1) * t);
                Render.roundRect(g, kx - 3, y + 5, kx + 3, y + 12, 3, 0xFFFFFFFF);
                Render.text(g, n.display(), x2 - 26, y + 4, 0xFFFFFFFF);
                final int fx1 = sx1, fx2 = sx2;
                hits.add(new Hit(sx1 - 4, y, sx2 + 4, y + SET_H, () -> { dragging = n; dragX1 = fx1; dragX2 = fx2; updateDrag(mouseX()); }, n::reset));
            } else if (s instanceof ModeSetting md) {
                String v = "‹ " + md.get() + " ›";
                Render.text(g, v, x2 - Render.width(v), y + 4, nc.accent());
                hits.add(new Hit(x1, y, x2, y + SET_H, () -> md.cycle(1), () -> md.cycle(-1)));
            } else if (s instanceof ColorSetting c) {
                Render.roundRect(g, x2 - 26, y + 3, x2, y + 13, 3, 0xFF000000);
                Render.roundRect(g, x2 - 25, y + 4, x2 - 1, y + 12, 3, c.get() | 0xFF000000);
                hits.add(new Hit(x1, y, x2, y + SET_H, () -> { if (colorOpen.remove(c) == null) colorOpen.put(c, true); }, c::reset));
                if (colorOpen.containsKey(c)) {
                    y += SET_H;
                    drawColorPicker(g, x1, y, x2, c);
                    y += 34 - SET_H;
                }
            } else if (s instanceof KeySetting ks) {
                drawKeyValue(g, x1, y, x2, ks, null);
            }
            y += SET_H;
        }
        return y;
    }

    private void drawColorPicker(GuiGraphics g, int x1, int y, int x2, ColorSetting c) {
        float[] hsv = Render.argbToHsv(c.get());
        int bx1 = x1 + 4, bx2 = x2 - 4;
        String[] labels = {"H", "S", "V", "A"};
        for (int part = 0; part < 4; part++) {
            int ry = y + part * 8 + 1;
            int steps = 48;
            for (int i = 0; i < steps; i++) {
                float t = i / (float) steps;
                int col = switch (part) {
                    case 0 -> Render.hsvToArgb(t, 1, 1, 255);
                    case 1 -> Render.hsvToArgb(hsv[0], t, hsv[2], 255);
                    case 2 -> Render.hsvToArgb(hsv[0], hsv[1], t, 255);
                    default -> Render.withAlpha(c.get(), (int) (t * 255));
                };
                int sx = bx1 + 10 + (bx2 - bx1 - 10) * i / steps, ex = bx1 + 10 + (bx2 - bx1 - 10) * (i + 1) / steps;
                g.fill(sx, ry, ex, ry + 6, col);
            }
            float val = part == 3 ? c.alpha() / 255f : hsv[part];
            int kx = bx1 + 10 + (int) ((bx2 - bx1 - 10) * val);
            g.fill(kx - 1, ry - 1, kx + 1, ry + 7, 0xFFFFFFFF);
            Render.text(g, labels[part], bx1, ry - 1, 0xFF8888A0);
            final int p = part, fx1 = bx1 + 10;
            hits.add(new Hit(fx1, ry - 1, bx2, ry + 7, () -> { colorDrag = c; colorPart = p; colorX1 = fx1; colorX2 = bx2; updateColorDrag(mouseX()); }, null));
        }
    }

    private void drawKeyRow(GuiGraphics g, int mx, int my, int x1, int y, int x2, Module m) {
        Render.text(g, "Keybind", x1, y + 4, 0xFFC8C8D8);
        drawKeyValue(g, x1, y, x2, m.keybind, m);
    }

    private void drawKeyValue(GuiGraphics g, int x1, int y, int x2, KeySetting ks, Module m) {
        boolean l = listening == ks;
        String v = l ? "Press a key... (Esc clears)" : Keys.name(ks.get());
        int w = Render.width(v) + 10;
        Render.roundRect(g, x2 - w, y + 2, x2, y + 14, 3, l ? Render.withAlpha(nc.accent(), 0x80) : 0x60FFFFFF);
        Render.text(g, v, x2 - w + 5, y + 4, 0xFFFFFFFF);
        hits.add(new Hit(x2 - w, y + 2, x2, y + 14, () -> { listening = ks; listeningModule = m; }, () -> ks.set(-1)));
    }

    private void drawProfiles(GuiGraphics g, int mx, int my, int x1, int y1, int x2) {
        var cfg = nc.config();
        Edition e = nc.edition();
        Render.text(g, "Active profile: §f" + cfg.activeProfile() + "  §7(" + e.display + " edition profiles only)", x1 + 8, y1 + 6, 0xFFB8B8C8);
        Render.roundRect(g, x1 + 6, y1 + 18, x1 + 140, y1 + 36, 4, 0x70000000);
        button(g, mx, my, x1 + 146, y1 + 19, x1 + 196, y1 + 35, "Save", () -> {
            String n = profileName.getValue().isBlank() ? cfg.activeProfile() : profileName.getValue().trim();
            try { cfg.saveProfile(e, n); status = "Saved profile " + n; } catch (IllegalArgumentException ex) { status = ex.getMessage(); }
        });
        String server = dev.nexus.client.core.ServerPolicy.currentServerKey();
        if (server != null && !"singleplayer".equals(server)) {
            button(g, mx, my, x1 + 200, y1 + 19, x1 + 330, y1 + 35, "Use for this server", () -> {
                cfg.bindServer(e, server, cfg.activeProfile()); status = "Profile " + cfg.activeProfile() + " auto-loads on " + server;
            });
        }
        int y = y1 + 44;
        for (String p : cfg.profiles(e)) {
            boolean active = p.equals(cfg.activeProfile());
            Render.roundRect(g, x1 + 6, y, x2 - 6, y + 18, 4, active ? Render.withAlpha(nc.accent(), 0x40) : 0x40181822);
            Render.text(g, p, x1 + 12, y + 5, 0xFFFFFFFF);
            button(g, mx, my, x2 - 150, y + 2, x2 - 104, y + 16, "Load", () -> { cfg.loadProfile(e, p); status = "Loaded " + p; });
            button(g, mx, my, x2 - 100, y + 2, x2 - 54, y + 16, "Export", () -> {
                try { status = "Exported to " + cfg.exportProfile(e, p).getFileName(); } catch (Exception ex) { status = ex.getMessage(); }
            });
            button(g, mx, my, x2 - 50, y + 2, x2 - 10, y + 16, "Del", () -> { if (!active) { cfg.deleteProfile(e, p); status = "Deleted " + p; } else status = "Can't delete the active profile"; });
            y += 20;
        }
        Render.text(g, "Import: put files in nexus/exports and run /nexus profile import <file>", x1 + 8, y + 6, 0xFF7A7A90);
    }

    private static String trim(String s, int w) {
        if (Render.width(s) <= w) return s;
        while (s.length() > 3 && Render.width(s + "...") > w) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    private double mouseX() {
        return minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
    }

    private void updateDrag(double mx) {
        if (dragging == null) return;
        double t = Math.max(0, Math.min(1, (mx - dragX1) / (double) (dragX2 - dragX1)));
        dragging.set(dragging.min + t * (dragging.max - dragging.min));
    }

    private void updateColorDrag(double mx) {
        if (colorDrag == null) return;
        float t = (float) Math.max(0, Math.min(1, (mx - colorX1) / (double) (colorX2 - colorX1)));
        float[] hsv = Render.argbToHsv(colorDrag.get());
        int a = colorDrag.alpha();
        if (colorPart == 3) a = (int) (t * 255); else hsv[colorPart] = t;
        colorDrag.set(Render.hsvToArgb(hsv[0], hsv[1], hsv[2], a));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mx = event.x(), my = event.y() - (1 - open) * 20;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (Render.hovered(mx, my, h.x1, h.y1, h.x2, h.y2)) {
                if (event.button() == 0 && h.click != null) h.click.run();
                else if (event.button() == 1 && h.rightClick != null) h.rightClick.run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging != null) { updateDrag(event.x()); return true; }
        if (colorDrag != null) { updateColorDrag(event.x()); return true; }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        colorDrag = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scrollTarget -= v * 24;
        if (scrollTarget < 0) scrollTarget = 0;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (listening != null) {
            int key = event.key();
            ((KeySetting) listening).set(key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_BACKSPACE ? -1 : key);
            listening = null;
            listeningModule = null;
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        if (super.keyPressed(event)) return true;
        if (!search.isFocused() && !profileName.isFocused() && event.key() == net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(nc.clickGuiKey()).getValue()) { onClose(); return true; }
        return false;
    }

    @Override
    public void removed() {
        nc.config().saveActive(nc.edition());
        nc.config().saveShared();
    }
}
