package dev.nexus.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.nexus.client.NexusClient;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Screenshot Manager: browse the screenshots folder as a thumbnail grid, preview one large,
 * open it or the folder in the OS, or move it to a "deleted" subfolder (recoverable, nothing is
 * erased). Thumbnails are decoded and downscaled off the render thread and at most
 * {@link #MAX_TEXTURES} are kept in GPU memory.
 */
public final class ScreenshotScreen extends NexusScreen {
    private static final int THUMB_W = 160, THUMB_H = 90, MAX_TEXTURES = 24;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final Path dir;
    private final List<Path> files = new ArrayList<>();
    private final Map<Path, Identifier> textures = new LinkedHashMap<>(16, 0.75f, true);
    private final Map<Path, CompletableFuture<NativeImage>> loading = new HashMap<>();
    private Path selected;
    private int counter;

    public ScreenshotScreen(Screen parent) {
        super("Screenshots", parent);
        this.dir = NexusClient.get() == null ? Path.of("screenshots") : net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
        refresh();
    }

    @Override protected String subtitle() { return files.size() + " images"; }

    private void refresh() {
        files.clear();
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".png"))
                    .sorted((a, b) -> Long.compare(b.toFile().lastModified(), a.toFile().lastModified()))
                    .forEach(files::add);
        } catch (Exception e) {
            status = "Could not read screenshots folder: " + e.getMessage();
        }
    }

    private Identifier texture(Path p) {
        Identifier id = textures.get(p);
        if (id != null) return id;
        CompletableFuture<NativeImage> f = loading.get(p);
        if (f == null) {
            if (loading.size() < 3) loading.put(p, CompletableFuture.supplyAsync(() -> decode(p)));
            return null;
        }
        if (!f.isDone()) return null;
        loading.remove(p);
        NativeImage img = f.getNow(null);
        if (img == null) return null;
        id = NexusClient.id("screenshot_thumb_" + (counter++));
        minecraft.getTextureManager().register(id, new DynamicTexture(() -> "nexus screenshot thumb", img));
        textures.put(p, id);
        while (textures.size() > MAX_TEXTURES) {
            var eldest = textures.entrySet().iterator().next();
            minecraft.getTextureManager().release(eldest.getValue());
            textures.remove(eldest.getKey());
        }
        return id;
    }

    private static NativeImage decode(Path p) {
        try (InputStream in = Files.newInputStream(p); NativeImage full = NativeImage.read(in)) {
            NativeImage small = new NativeImage(THUMB_W, THUMB_H, false);
            full.resizeSubRectTo(0, 0, full.getWidth(), full.getHeight(), small);
            return small;
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    protected double body(GuiGraphics g, int mx, int my, int x1, int y, int x2, int bottom) {
        int top = y;
        button(g, mx, my, x1 + 2, y + 2, x1 + 92, y + 16, "Open folder", () -> Util.getPlatform().openPath(dir));
        button(g, mx, my, x1 + 96, y + 2, x1 + 156, y + 16, "Refresh", this::refresh);
        if (selected != null) {
            Path sel = selected;
            button(g, mx, my, x2 - 196, y + 2, x2 - 136, y + 16, "Open", () -> Util.getPlatform().openPath(sel));
            button(g, mx, my, x2 - 132, y + 2, x2 - 62, y + 16, "Copy path", () -> { minecraft.keyboardHandler.setClipboard(sel.toAbsolutePath().toString()); status = "Path copied"; });
            button(g, mx, my, x2 - 58, y + 2, x2 - 2, y + 16, "Delete", () -> delete(sel));
        }
        y += 22;
        if (files.isEmpty()) {
            Render.textCentered(g, "No screenshots yet. Press " + minecraft.options.keyScreenshot.getTranslatedKeyMessage().getString() + " in game to take one.", (x1 + x2) / 2, y + 30, Theme.TEXT_MUTED);
            return 80;
        }
        int gap = 8;
        int cols = Math.max(1, (x2 - x1 + gap) / (THUMB_W + gap));
        int startX = x1 + ((x2 - x1) - (cols * (THUMB_W + gap) - gap)) / 2;
        for (int i = 0; i < files.size(); i++) {
            Path p = files.get(i);
            int cx = startX + (i % cols) * (THUMB_W + gap), cy = y + (i / cols) * (THUMB_H + 22);
            if (cy + THUMB_H + 20 < py1 + 30 || cy > bottom) continue; // off-screen: don't load
            boolean hov = Render.hovered(mx, my, cx, cy, cx + THUMB_W, cy + THUMB_H + 18);
            boolean sel = p.equals(selected);
            Render.roundRect(g, cx - 2, cy - 2, cx + THUMB_W + 2, cy + THUMB_H + 20, 5, sel ? nc.accent() : hov ? 0x60FFFFFF : 0x30FFFFFF);
            Identifier tex = texture(p);
            if (tex != null) g.blit(RenderPipelines.GUI_TEXTURED, tex, cx, cy, 0, 0, THUMB_W, THUMB_H, THUMB_W, THUMB_H);
            else { g.fill(cx, cy, cx + THUMB_W, cy + THUMB_H, 0xFF101826); Render.textCentered(g, "❄ loading", cx + THUMB_W / 2, cy + THUMB_H / 2 - 4, Theme.TEXT_MUTED); }
            Render.text(g, trim(p.getFileName().toString().replace(".png", ""), THUMB_W - 4), cx + 2, cy + THUMB_H + 3, Theme.TEXT_DIM);
            if (visible(cy, cy + THUMB_H + 18)) hits.add(new Hit(cx, cy, cx + THUMB_W, cy + THUMB_H + 18, () -> {
                if (p.equals(selected)) Util.getPlatform().openPath(p); else { selected = p; status = DATE.format(Instant.ofEpochMilli(p.toFile().lastModified())) + "  •  " + (p.toFile().length() / 1024) + " KB  •  click again to open"; }
            }, null));
        }
        int rows = (files.size() + cols - 1) / cols;
        return (y - top) + rows * (THUMB_H + 22) + 8;
    }

    /** Moves the file into screenshots/deleted so it can be recovered. */
    private void delete(Path p) {
        try {
            Path trash = dir.resolve("deleted");
            Files.createDirectories(trash);
            Files.move(p, trash.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            Identifier id = textures.remove(p);
            if (id != null) minecraft.getTextureManager().release(id);
            selected = null;
            refresh();
            status = "Moved to screenshots/deleted";
        } catch (Exception e) {
            status = "Could not delete: " + e.getMessage();
        }
    }

    @Override
    public void removed() {
        for (Identifier id : textures.values()) minecraft.getTextureManager().release(id);
        textures.clear();
        for (var f : loading.values()) f.thenAccept(img -> { if (img != null) img.close(); });
        loading.clear();
    }
}
