package dev.nexus.client.gui;


import dev.nexus.client.compat.Client;
import dev.nexus.client.NexusClient;
import dev.nexus.client.core.Edition;
import dev.nexus.client.util.Render;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import net.fabricmc.loader.api.FabricLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Christmas main menu that replaces the vanilla title screen (toggle: Nexus settings → "Nexus main
 * menu"). Every entry opens a real screen; nothing here is decorative.
 */
public final class NexusMainMenu extends Screen {
    /** Set while the user explicitly asked for the vanilla title screen. */
    public static boolean showVanilla;

    private record Entry(String icon, String label, Supplier<Screen> open) {}
    private record Hit(int x1, int y1, int x2, int y2, Runnable r) {}

    private final List<Hit> hits = new ArrayList<>();
    private float intro;

    public NexusMainMenu() { super(Component.literal("Nexus")); }

    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float d) {
        Snowfall.winterBackground(g, width, height);
    }

    private List<Entry> primary() {
        return List.of(
                new Entry("▶", "Singleplayer", () -> new SelectWorldScreen(this)),
                new Entry("☰", "Multiplayer", () -> new JoinMultiplayerScreen(this)));
    }

    /** In-Game Account Switcher (mod id "ias"), installed by the Nexus Launcher when the player says yes. */
    private static boolean accountSwitcher() {
        try { return FabricLoader.getInstance().isModLoaded("ias"); } catch (Throwable t) { return false; }
    }

    /**
     * IAS adds its account button to the vanilla title screen, so the Accounts entry opens that
     * screen instead of reaching into IAS internals. Microsoft sign-in happens in IAS itself.
     */
    private Screen accountsScreen() { showVanilla = true; return new TitleScreen(); }

    private List<Entry> grid() {
        List<Entry> list = new ArrayList<>(List.of(
                new Entry("✦", "Modules", ClickGuiScreen::new),
                new Entry("⬢", "Mod Manager", () -> new ModManagerScreen(this)),
                new Entry("⚡", "Performance", () -> new PerformanceScreen(this)),
                new Entry("⛏", "Baritone", () -> new BaritoneScreen(this)),
                new Entry("▣", "Screenshots", () -> new ScreenshotScreen(this)),
                new Entry("✎", "HUD Editor", () -> new HudEditorScreen(this)),
                new Entry("⚙", "Game Options", () -> new OptionsScreen(this, minecraft.options)),
                new Entry("✉", "Changelog", () -> InfoScreen.changelog(this)),
                new Entry("ℹ", "About", () -> InfoScreen.about(this))));
        if (accountSwitcher()) list.add(new Entry("☺", "Accounts", this::accountsScreen));
        return list;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float d) {
        super.render(g, mx, my, d);
        hits.clear();
        NexusClient nc = NexusClient.get();
        int anim = nc.settings().animationLevel();
        intro = anim == 0 ? 1 : Render.approach(intro, 1, anim == 2 ? 0.08f : 0.2f);
        int cx = width / 2;
        int top = Math.max(16, height / 2 - 130) + (int) ((1 - intro) * 20);

        // logo
        g.pose().pushMatrix();
        g.pose().translate(cx, top);
        g.pose().scale(3f, 3f);
        String logo = "NEXUS";
        Render.text(g, logo, -Render.width(logo) / 2 + 1, 1, 0x80000000);
        Render.text(g, logo, -Render.width(logo) / 2, 0, Theme.SNOW);
        g.pose().popMatrix();
        Render.textCentered(g, "CLIENT  ·  ❄ Winter Edition ❄", cx, top + 30, Theme.GOLD);

        // mode badge (the mode is chosen in the Nexus Launcher before launch)
        int sy = top + 46;
        Edition e = nc.edition();
        String badge = e.display.toUpperCase() + " MODE";
        int bw0 = Render.width(badge) + 24;
        Render.roundRect(g, cx - bw0 / 2, sy, cx + bw0 / 2, sy + 18, 6, e.accent);
        Render.textCentered(g, badge, cx, sy + 5, 0xFFFFFFFF);

        // primary buttons
        int by = sy + 28, bw = 200;
        for (Entry en : primary()) {
            boolean hov = Render.hovered(mx, my, cx - bw / 2, by, cx + bw / 2, by + 22);
            Render.shadow(g, cx - bw / 2, by, cx + bw / 2, by + 22, 6, 4);
            Render.roundRect(g, cx - bw / 2, by, cx + bw / 2, by + 22, 6, hov ? Render.lerpColor(nc.accent(), 0xFFFFFFFF, 0.15f) : nc.accent());
            Render.textCentered(g, en.icon + "  " + en.label, cx, by + 7, 0xFFFFFFFF);
            hits.add(new Hit(cx - bw / 2, by, cx + bw / 2, by + 22, () -> Client.setScreen(en.open.get())));
            by += 26;
        }

        // grid of tools
        List<Entry> grid = grid();
        int cols = 5, tw = 76, th = 34, gap = 6;
        int gx = cx - (cols * tw + (cols - 1) * gap) / 2, gy = by + 6;
        for (int i = 0; i < grid.size(); i++) {
            Entry en = grid.get(i);
            int x1 = gx + (i % cols) * (tw + gap), y1 = gy + (i / cols) * (th + gap);
            boolean hov = Render.hovered(mx, my, x1, y1, x1 + tw, y1 + th);
            Render.card(g, x1, y1, x1 + tw, y1 + th, 7, hov);
            if (hov) Render.roundRect(g, x1, y1 + th - 2, x1 + tw, y1 + th, 1, nc.accent());
            Render.textCentered(g, en.icon, x1 + tw / 2, y1 + 6, hov ? nc.accent() : Theme.SNOW);
            Render.textCentered(g, en.label, x1 + tw / 2, y1 + 20, Theme.TEXT);
            hits.add(new Hit(x1, y1, x1 + tw, y1 + th, () -> Client.setScreen(en.open.get())));
        }
        int rows = (grid.size() + cols - 1) / cols;
        int fy = gy + rows * (th + gap) + 4;

        // footer: vanilla menu + quit
        button(g, mx, my, cx - 100, fy, cx - 2, fy + 16, "Vanilla menu", () -> { showVanilla = true; Client.setScreen(new TitleScreen()); });
        button(g, mx, my, cx + 2, fy, cx + 100, fy + 16, "Quit game", minecraft::stop);

        // corners: version + account
        String ver = "Minecraft " + SharedConstants.getCurrentVersion().name() + "  ·  Fabric";
        Render.text(g, ver, 6, height - 12, Theme.TEXT_MUTED);
        String acc = minecraft.getUser().getName();
        int aw = Render.width(acc) + 22;
        boolean ias = accountSwitcher();
        boolean accHov = ias && Render.hovered(mx, my, width - aw - 6, 6, width - 6, 22);
        Render.roundRect(g, width - aw - 6, 6, width - 6, 22, 6, accHov ? 0x60FFFFFF : 0x35FFFFFF);
        Render.text(g, "☺ " + acc, width - aw + 2, 10, Theme.TEXT);
        if (ias) {
            hits.add(new Hit(width - aw - 6, 6, width - 6, 22, () -> Client.setScreen(accountsScreen())));
            if (accHov) Render.text(g, "Switch account (In-Game Account Switcher)", width - Render.width("Switch account (In-Game Account Switcher)") - 6, 26, Theme.TEXT_MUTED);
        }
        Render.text(g, "Cosmetics: planned", width - Render.width("Cosmetics: planned") - 6, height - 12, Theme.TEXT_MUTED);
    }

    private void button(GuiGraphics g, int mx, int my, int x1, int y1, int x2, int y2, String label, Runnable r) {
        boolean hov = Render.hovered(mx, my, x1, y1, x2, y2);
        Render.roundRect(g, x1, y1, x2, y2, 5, hov ? 0x60FFFFFF : 0x30FFFFFF);
        Render.textCentered(g, label, (x1 + x2) / 2, y1 + (y2 - y1 - 8) / 2, Theme.TEXT_DIM);
        hits.add(new Hit(x1, y1, x2, y2, r));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
        if (ev.button() == 0) for (Hit h : hits) if (Render.hovered(ev.x(), ev.y(), h.x1, h.y1, h.x2, h.y2)) { h.r.run(); return true; }
        return super.mouseClicked(ev, dbl);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (NexusClient.get().clickGuiKey().matches(e)) { Client.setScreen(new ClickGuiScreen()); return true; }
        return super.keyPressed(e);
    }
}
