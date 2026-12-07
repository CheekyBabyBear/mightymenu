package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Simple scrolling text page used for the changelog and about pages (text ships in the jar). */
public final class InfoScreen extends NexusScreen {
    private final List<String> lines;

    private InfoScreen(String title, Screen parent, List<String> lines) {
        super(title, parent);
        this.lines = lines;
    }

    public static InfoScreen changelog(Screen parent) { return new InfoScreen("Changelog", parent, resource("changelog.txt")); }
    public static InfoScreen about(Screen parent) { return new InfoScreen("About", parent, resource("about.txt")); }

    private static List<String> resource(String name) {
        List<String> out = new ArrayList<>();
        try (InputStream in = InfoScreen.class.getResourceAsStream("/assets/nexus/text/" + name)) {
            if (in == null) return List.of("(missing " + name + ")");
            for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) out.add(l);
        } catch (Exception e) {
            NexusClient.LOG.warn("Could not read {}", name, e);
            out.add("Could not read " + name);
        }
        return out;
    }

    @Override
    protected double body(GuiGraphics g, int mx, int my, int x1, int y, int x2, int bottom) {
        int start = y, w = x2 - x1 - 16;
        for (String raw : lines) {
            if (raw.startsWith("# ")) { y += 4; section(g, raw.substring(2), x1 + 4, y); y += 13; continue; }
            boolean bullet = raw.startsWith("- ");
            String text = bullet ? raw.substring(2) : raw;
            for (var seq : font.split(net.minecraft.network.chat.Component.literal(text), w - (bullet ? 10 : 0))) {
                if (bullet) { Render.text(g, "•", x1 + 6, y, nc.accent()); bullet = false; }
                g.drawString(font, seq, x1 + (raw.startsWith("- ") ? 16 : 6), y, Theme.TEXT_DIM, false);
                y += 11;
            }
            if (raw.isBlank()) y += 4;
        }
        return y - start + 6;
    }
}
