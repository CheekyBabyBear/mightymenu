package dev.nexus.client.gui;

import dev.nexus.client.baritone.BaritoneBridge;
import dev.nexus.client.core.ServerPolicy;
import dev.nexus.client.core.Waypoints;
import dev.nexus.client.util.Render;
import dev.nexus.client.util.Worlds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Baritone control centre: status, destination selection (coordinates or Nexus waypoints),
 * mining, farming, exploring, following, schematic building and pause/resume/cancel.
 * Commands are only sent in singleplayer or on servers you allowed.
 */
public final class BaritoneScreen extends NexusScreen {
    private EditBox x, y, z, mine, follow;

    public BaritoneScreen(Screen parent) { super("Baritone", parent); }

    @Override protected String subtitle() { return BaritoneBridge.available() ? "connected" : "not installed"; }

    @Override
    protected void init() {
        super.init();
        int bx = px1 + 16, by = py1 + 96;
        x = box(bx, by, 50, "X"); y = box(bx + 56, by, 40, "Y"); z = box(bx + 102, by, 50, "Z");
        if (minecraft.player != null) {
            x.setValue(String.valueOf(minecraft.player.getBlockX()));
            y.setValue(String.valueOf(minecraft.player.getBlockY()));
            z.setValue(String.valueOf(minecraft.player.getBlockZ()));
        }
        mine = box(bx, by + 46, 180, "diamond_ore iron_ore");
        mine.setMaxLength(200);
        follow = box(bx, by + 92, 120, "player name");
    }

    private EditBox box(int bx, int by, int w, String hint) {
        EditBox b = new EditBox(font, bx, by, w, 12, Component.literal(hint));
        b.setHint(Component.literal(hint));
        b.setBordered(false);
        addRenderableWidget(b);
        return b;
    }

    /** Keeps an input box glued to its drawn background while the page scrolls. */
    private void place(EditBox b, int bx, int by) {
        b.setX(bx);
        b.setY(by);
        b.visible = by > py1 + 30 && by + 10 < py2 - 8;
    }

    private boolean allowed() {
        if (!BaritoneBridge.available()) { status = "Baritone is not installed"; return false; }
        if (minecraft.level == null) { status = "Join a world first"; return false; }
        if (!ServerPolicy.restrictedAllowedHere()) { status = "Automation is blocked on this server. Use /nexus server allow if its rules permit it."; return false; }
        return true;
    }

    private void run(String cmd) {
        if (!allowed()) return;
        status = BaritoneBridge.execute(cmd) ? "Sent: " + cmd : "Baritone rejected '" + cmd + "'" + (BaritoneBridge.lastError() != null ? ": " + BaritoneBridge.lastError() : "");
    }

    @Override
    protected double body(GuiGraphics g, int mx, int my, int x1, int yy, int x2, int bottom) {
        boolean ok = BaritoneBridge.available();
        boolean inputs = ok;
        if (!inputs) for (EditBox b : new EditBox[]{x, y, z, mine, follow}) b.visible = false;
        int top = yy;
        // status card
        Render.card(g, x1, yy, x2, yy + 40, 6, false);
        if (!ok) {
            Render.text(g, "Baritone is not installed.", x1 + 8, yy + 6, Theme.GOLD);
            Render.text(g, "Download the Fabric build of Baritone that matches your Minecraft version and drop it in mods/.", x1 + 8, yy + 17, Theme.TEXT_DIM);
            Render.text(g, "Nexus detects it on the next start; all controls on this page then work.", x1 + 8, yy + 27, Theme.TEXT_DIM);
            button(g, mx, my, x2 - 140, yy + 13, x2 - 8, yy + 27, "Baritone releases", () -> Util.getPlatform().openUri("https://github.com/cabaletta/baritone/releases"));
            return 48;
        }
        boolean pathing = BaritoneBridge.isPathing();
        String proc = BaritoneBridge.activeProcess();
        Render.text(g, (pathing ? "● Pathing" : "○ Idle") + (proc != null ? "  •  " + proc : ""), x1 + 8, yy + 6, pathing ? Theme.EVERGREEN : Theme.TEXT_DIM);
        String goal = BaritoneBridge.goal();
        Render.text(g, trim("Goal: " + (goal == null ? "none" : goal), x2 - x1 - 230), x1 + 8, yy + 17, Theme.TEXT);
        var eta = BaritoneBridge.etaTicks();
        if (eta.isPresent()) Render.text(g, "ETA ~" + Math.round(eta.get() / 20) + " s", x1 + 8, yy + 28, Theme.TEXT_MUTED);
        button(g, mx, my, x2 - 210, yy + 13, x2 - 146, yy + 27, "Pause", () -> run("pause"));
        button(g, mx, my, x2 - 142, yy + 13, x2 - 78, yy + 27, "Resume", () -> run("resume"));
        primary(g, mx, my, x2 - 74, yy + 13, x2 - 8, yy + 27, "Cancel", () -> run("cancel"));
        yy += 48;

        // destination
        section(g, "Destination", x1 + 4, yy); yy += 12;
        place(x, x1 + 8, yy + 5); place(y, x1 + 64, yy + 5); place(z, x1 + 110, yy + 5);
        Render.roundRect(g, x1 + 4, yy + 2, x1 + 58, yy + 16, 4, 0x60000000);
        Render.roundRect(g, x1 + 60, yy + 2, x1 + 104, yy + 16, 4, 0x60000000);
        Render.roundRect(g, x1 + 106, yy + 2, x1 + 162, yy + 16, 4, 0x60000000);
        primary(g, mx, my, x1 + 170, yy + 2, x1 + 240, yy + 16, "Go to", () -> run("goto " + x.getValue().trim() + " " + y.getValue().trim() + " " + z.getValue().trim()));
        button(g, mx, my, x1 + 244, yy + 2, x1 + 320, yy + 16, "Here", () -> {
            if (minecraft.player == null) return;
            x.setValue("" + minecraft.player.getBlockX()); y.setValue("" + minecraft.player.getBlockY()); z.setValue("" + minecraft.player.getBlockZ());
        });
        button(g, mx, my, x1 + 324, yy + 2, x1 + 410, yy + 16, "Set goal only", () -> run("goal " + x.getValue().trim() + " " + y.getValue().trim() + " " + z.getValue().trim()));
        yy += 22;
        // waypoints
        List<Waypoints.Waypoint> wps = nc.waypoints().all().stream().filter(w -> w.world().equals(Worlds.worldKey()) && w.dimension().equals(Worlds.dimensionKey())).toList();
        if (!wps.isEmpty()) {
            Render.text(g, "Waypoints:", x1 + 6, yy + 3, Theme.TEXT_DIM);
            int wx = x1 + 6 + Render.width("Waypoints: ") + 4;
            for (Waypoints.Waypoint w : wps) {
                int bw = Render.width(w.name()) + 12;
                if (wx + bw > x2) break;
                button(g, mx, my, wx, yy, wx + bw, yy + 14, w.name(), () -> run("goto " + w.x() + " " + w.y() + " " + w.z()));
                wx += bw + 4;
            }
            yy += 18;
        } else yy += 18;

        // mining
        section(g, "Mining", x1 + 4, yy); yy += 12;
        place(mine, x1 + 8, yy + 5);
        Render.roundRect(g, x1 + 4, yy + 2, x1 + 196, yy + 16, 4, 0x60000000);
        primary(g, mx, my, x1 + 200, yy + 2, x1 + 260, yy + 16, "Mine", () -> run("mine " + mine.getValue().trim()));
        int px = x1 + 266;
        for (String preset : new String[]{"diamond_ore", "ancient_debris", "iron_ore", "coal_ore"}) {
            int bw = Render.width(preset) + 10;
            button(g, mx, my, px, yy + 2, px + bw, yy + 16, preset, () -> mine.setValue(preset + (preset.endsWith("_ore") ? " deepslate_" + preset : "")));
            px += bw + 3;
        }
        yy += 22;

        // follow / farm / explore
        section(g, "Automation", x1 + 4, yy); yy += 12;
        place(follow, x1 + 8, yy + 5);
        Render.roundRect(g, x1 + 4, yy + 2, x1 + 136, yy + 16, 4, 0x60000000);
        button(g, mx, my, x1 + 140, yy + 2, x1 + 200, yy + 16, "Follow", () -> run("follow player " + follow.getValue().trim()));
        button(g, mx, my, x1 + 206, yy + 2, x1 + 266, yy + 16, "Farm", () -> run("farm"));
        button(g, mx, my, x1 + 270, yy + 2, x1 + 336, yy + 16, "Explore", () -> run("explore"));
        button(g, mx, my, x1 + 340, yy + 2, x1 + 410, yy + 16, "Come here", () -> run("come"));
        yy += 22;

        // schematics
        section(g, "Schematics", x1 + 4, yy); yy += 12;
        Path dir = minecraft.gameDirectory.toPath().resolve("schematics");
        List<Path> files = List.of();
        if (Files.isDirectory(dir)) {
            try (Stream<Path> s = Files.list(dir)) { files = s.filter(Files::isRegularFile).limit(30).toList(); } catch (Exception ignored) {}
        }
        button(g, mx, my, x1 + 4, yy, x1 + 104, yy + 14, "Open folder", () -> { try { Files.createDirectories(dir); } catch (Exception ignored) {} Util.getPlatform().openPath(dir); });
        yy += 18;
        if (files.isEmpty()) { Render.text(g, "Put schematic files in the schematics folder to build them here.", x1 + 6, yy, Theme.TEXT_MUTED); yy += 12; }
        for (Path f : files) {
            String n = f.getFileName().toString();
            Render.card(g, x1 + 4, yy, x2 - 4, yy + 16, 4, false);
            Render.text(g, n, x1 + 10, yy + 4, Theme.TEXT);
            button(g, mx, my, x2 - 70, yy + 1, x2 - 8, yy + 15, "Build", () -> run("build " + n));
            yy += 18;
        }
        return yy - top + 4;
    }
}
