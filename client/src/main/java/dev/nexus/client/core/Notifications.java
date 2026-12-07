package dev.nexus.client.core;

import dev.nexus.client.util.Render;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Toast-style notifications drawn in the top-right corner. */
public final class Notifications {
    private static final long LIFETIME = 2600;

    private static final class Toast {
        final String title, body; final int color; final long born; float slide;
        Toast(String t, String b, int c) { title = t; body = b; color = c; born = System.currentTimeMillis(); }
    }

    private final List<Toast> toasts = new ArrayList<>();

    public synchronized void push(String title, String body, int color) {
        toasts.add(new Toast(title, body, color));
        while (toasts.size() > 6) toasts.remove(0);
    }

    public synchronized void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth();
        int y = 6;
        long now = System.currentTimeMillis();
        Iterator<Toast> it = toasts.iterator();
        while (it.hasNext()) {
            Toast t = it.next();
            long age = now - t.born;
            if (age > LIFETIME + 300) { it.remove(); continue; }
            float target = age > LIFETIME ? 0f : 1f;
            t.slide = Render.approach(t.slide, target, 0.25f);
            int w = Math.max(Render.width(t.title), Render.width(t.body)) + 18;
            int x = sw - (int) (w * t.slide) - 6;
            Render.glass(g, x, y, x + w, y + 24, 5);
            g.fill(x + 3, y + 4, x + 5, y + 20, t.color);
            Render.text(g, t.title, x + 9, y + 3, 0xFFFFFFFF);
            Render.text(g, t.body, x + 9, y + 13, 0xFFB8B8C8);
            float life = 1f - Math.min(1f, age / (float) LIFETIME);
            g.fill(x + 6, y + 22, x + 6 + (int) ((w - 12) * life), y + 23, Render.withAlpha(t.color, 0xAA));
            y += 28;
        }
    }
}
