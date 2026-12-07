package dev.nexus.client.gui;

import dev.nexus.client.accounts.AccountManager;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Account switcher. Offline names switch instantly (singleplayer / LAN / offline-mode servers).
 * Microsoft accounts are signed in and switched in the Nexus Launcher, which keeps them encrypted
 * on this PC; the game never stores or sends Microsoft tokens anywhere.
 */
public class AccountScreen extends NexusScreen {
    private EditBox name;

    public AccountScreen(Screen parent) { super("Accounts", parent); }

    @Override protected String subtitle() { return "switch without restarting"; }

    @Override
    protected void init() {
        super.init();
        name = new EditBox(font, px1 + 16, py1 + 40, 150, 12, Component.literal("Username"));
        name.setHint(Component.literal("Offline username"));
        name.setMaxLength(16);
        name.setBordered(false);
        addRenderableWidget(name);
    }

    @Override
    protected double body(GuiGraphics g, int mx, int my, int x1, int y, int x2, int bottom) {
        AccountManager am = nc.accounts();
        int start = y;
        boolean inWorld = minecraft.level != null;

        // current
        section(g, "Signed in as", x1 + 4, y); y += 12;
        String current = minecraft.getUser().getName();
        Render.card(g, x1, y, x2, y + 24, 6, false);
        Render.text(g, current, x1 + 10, y + 8, Theme.TEXT);
        String kind = am.usingOffline() ? "OFFLINE" : AccountManager.isMicrosoft(minecraft.getUser()) ? "MICROSOFT" : "OFFLINE (launcher)";
        Render.pill(g, kind, x1 + 18 + Render.width(current), y + 7, am.usingOffline() || !AccountManager.isMicrosoft(minecraft.getUser()) ? Theme.GOLD : 0xFF4CA3FF);
        if (am.usingOffline() && visible(y, y + 24))
            button(g, mx, my, x2 - 130, y + 5, x2 - 8, y + 19, "Use launcher account", () -> run(am::useLauncherAccount), !inWorld);
        y += 32;

        // add
        section(g, "Add offline name", x1 + 4, y); y += 12;
        Render.card(g, x1, y, x2, y + 22, 6, false);
        name.setX(x1 + 10); name.setY(y + 7);
        name.visible = visible(y, y + 22);
        if (visible(y, y + 22)) {
            button(g, mx, my, x1 + 170, y + 4, x1 + 220, y + 18, "Add", () -> run(() -> { am.add(name.getValue().trim()); name.setValue(""); status = "Added"; }));
            button(g, mx, my, x1 + 226, y + 4, x1 + 320, y + 18, "Add & switch", () -> run(() -> {
                String n = name.getValue().trim(); am.add(n); am.switchToOffline(n); name.setValue(""); status = "Now playing as " + n;
            }), !inWorld);
        }
        y += 30;

        // list
        section(g, "Offline names", x1 + 4, y); y += 12;
        if (am.offlineNames().isEmpty()) { Render.text(g, "No offline names yet.", x1 + 8, y + 2, Theme.TEXT_MUTED); y += 14; }
        for (String n : am.offlineNames()) {
            boolean active = am.usingOffline() && current.equalsIgnoreCase(n);
            boolean hov = visible(y, y + 20) && Render.hovered(mx, my, x1, y, x2, y + 20);
            Render.card(g, x1, y, x2, y + 20, 5, hov);
            Render.text(g, n, x1 + 10, y + 6, active ? nc.accent() : Theme.TEXT);
            if (active) Render.pill(g, "ACTIVE", x1 + 18 + Render.width(n), y + 5, nc.accent());
            if (visible(y, y + 20)) {
                if (!active) button(g, mx, my, x2 - 128, y + 3, x2 - 68, y + 17, "Switch", () -> run(() -> { am.switchToOffline(n); status = "Now playing as " + n; }), !inWorld);
                button(g, mx, my, x2 - 62, y + 3, x2 - 8, y + 17, "Remove", () -> run(() -> am.remove(n)));
            }
            y += 24;
        }
        y += 6;

        // info
        section(g, "How accounts work", x1 + 4, y); y += 12;
        String[] lines = {
                "Offline names have no Mojang session. They work in singleplayer, on LAN and on",
                "servers running in offline mode only. Online-mode servers will reject them.",
                "Microsoft accounts: sign in and switch in the Nexus Launcher (Accounts page).",
                "They are stored encrypted on this PC and are never sent anywhere except Microsoft/Mojang.",
                inWorld ? "Leave the world to switch accounts." : "Switching applies to the next world or server you join."
        };
        for (String l : lines) { Render.text(g, l, x1 + 8, y, Theme.TEXT_DIM); y += 11; }
        return y - start + 6;
    }

    private void run(Runnable r) {
        try { r.run(); } catch (RuntimeException e) { status = e.getMessage(); }
    }
}
