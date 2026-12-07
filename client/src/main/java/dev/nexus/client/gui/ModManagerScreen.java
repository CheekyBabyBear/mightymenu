package dev.nexus.client.gui;

import dev.nexus.client.config.BackupManager;
import dev.nexus.client.modmanager.ModEntry;
import dev.nexus.client.modmanager.ModManager;
import dev.nexus.client.modmanager.ModUpdates;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Mod Manager: installed mods with info, compatibility problems, search and category filters,
 * enable/disable/remove (queued until restart), local jar import, Modrinth update checks,
 * mod profiles and configuration backup/restore.
 */
public final class ModManagerScreen extends NexusScreen {
    private static final String[] FILTERS = {"All", "Enabled", "Disabled", "Problems", "Pending", "Performance", "Library", "Gameplay", "Visual"};
    private enum Tab { MODS, PROFILES, BACKUPS }

    private final ModManager mm = nc.modManager();
    private final BackupManager backups = nc.backups();
    private EditBox search, profileName;
    private String filter = "All";
    private Tab tab = Tab.MODS;
    private ModEntry selected;
    private boolean showLibraries;
    private final Map<String, ModUpdates.Update> updates = new HashMap<>();
    private boolean checking;

    public ModManagerScreen(Screen parent) { super("Mod Manager", parent); }

    @Override protected int panelMaxWidth() { return 680; }
    @Override protected int panelMaxHeight() { return 400; }

    @Override protected String subtitle() {
        long loaded = mm.mods().stream().filter(m -> m.loaded() && !m.nested() && !m.builtin()).count();
        return loaded + " mods  •  Minecraft " + ModManager.minecraftVersion() + (mm.restartRequired() ? "  •  restart required" : "");
    }

    @Override
    protected void init() {
        super.init();
        String prev = search == null ? "" : search.getValue();
        search = new EditBox(font, px1 + 14, py1 + 36, 140, 12, Component.literal("Search"));
        search.setHint(Component.literal("Search mods..."));
        search.setBordered(false);
        search.setValue(prev);
        search.setResponder(s -> scrollTarget = 0);
        addRenderableWidget(search);
        profileName = new EditBox(font, px1 + 14, py1 + 36, 120, 12, Component.literal("Profile"));
        profileName.setHint(Component.literal("profile-name"));
        profileName.setMaxLength(32);
        profileName.setBordered(false);
        addRenderableWidget(profileName);
    }

    @Override
    protected double body(GuiGraphics g, int mx, int my, int x1, int y, int x2, int bottom) {
        search.visible = tab == Tab.MODS;
        profileName.visible = tab == Tab.PROFILES;
        int top = y;
        // tab bar (not scrolled)
        int ty = py1 + 32;
        int tx = x2 - 3 * 76;
        for (Tab t : Tab.values()) {
            String label = switch (t) { case MODS -> "Mods"; case PROFILES -> "Profiles"; case BACKUPS -> "Backups"; };
            boolean sel = tab == t;
            Render.roundRect(g, tx, ty, tx + 72, ty + 16, 5, sel ? Render.withAlpha(nc.accent(), 0x90) : 0x30FFFFFF);
            Render.textCentered(g, label, tx + 36, ty + 4, Theme.TEXT);
            hits.add(new Hit(tx, ty, tx + 72, ty + 16, () -> { tab = t; scrollTarget = 0; status = ""; }, null));
            tx += 76;
        }
        if (tab == Tab.MODS || tab == Tab.PROFILES) Render.roundRect(g, x1 + 2, ty, x1 + 150, ty + 16, 5, 0x60000000);
        y += 22;
        return switch (tab) {
            case MODS -> mods(g, mx, my, x1, y, x2, bottom) + 22;
            case PROFILES -> profiles(g, mx, my, x1, y, x2) + 22;
            case BACKUPS -> backupsTab(g, mx, my, x1, y, x2) + 22;
        };
    }

    // ------------------------------------------------------------------ mods tab
    private double mods(GuiGraphics g, int mx, int my, int x1, int y, int x2, int bottom) {
        int top = y;
        // filters
        int fx = x1 + 2;
        for (String f : FILTERS) {
            int w = Render.width(f) + 10;
            boolean sel = f.equals(filter);
            Render.roundRect(g, fx, y, fx + w, y + 12, 5, sel ? Render.withAlpha(nc.accent(), 0x80) : 0x28FFFFFF);
            Render.text(g, f, fx + 5, y + 2, sel ? Theme.TEXT : Theme.TEXT_DIM);
            if (visible(y, y + 12)) hits.add(new Hit(fx, y, fx + w, y + 12, () -> { filter = f; scrollTarget = 0; }, null));
            fx += w + 3;
        }
        String libLabel = showLibraries ? "☑ Libraries" : "☐ Libraries";
        Render.text(g, libLabel, x2 - Render.width(libLabel) - 4, y + 2, Theme.TEXT_DIM);
        if (visible(y, y + 12)) hits.add(new Hit(x2 - Render.width(libLabel) - 6, y, x2, y + 12, () -> showLibraries = !showLibraries, null));
        y += 16;

        // actions
        button(g, mx, my, x1 + 2, y, x1 + 96, y + 14, "Import .jar", this::importJar);
        button(g, mx, my, x1 + 100, y, x1 + 196, y + 14, "Open folder", () -> Util.getPlatform().openPath(mm.modsDir()));
        button(g, mx, my, x1 + 200, y, x1 + 330, y + 14, checking ? "Checking..." : "Check for updates", this::checkUpdates, !checking);
        button(g, mx, my, x1 + 334, y, x1 + 400, y + 14, "Refresh", () -> { mm.refresh(); selected = null; });
        if (mm.pendingCount() > 0) button(g, mx, my, x2 - 130, y, x2 - 2, y + 14, "Undo queued (" + mm.pendingCount() + ")", () -> { mm.clearPending(); status = "Queued changes cleared"; });
        y += 20;
        if (mm.restartRequired()) {
            Render.roundRect(g, x1 + 2, y, x2 - 2, y + 14, 4, Render.withAlpha(Theme.GOLD, 0x30));
            Render.text(g, "⚠ Restart required: queued changes are applied by the Nexus Launcher before the next start.", x1 + 8, y + 3, Theme.GOLD);
            y += 18;
        }

        String q = search.getValue().toLowerCase(Locale.ROOT).trim();
        List<ModEntry> list = new ArrayList<>();
        for (ModEntry e : mm.mods()) {
            if (!showLibraries && (e.nested() || e.builtin()) && !"All".equals(filter) && !"Library".equals(filter)) continue;
            if (!showLibraries && (e.nested() || e.builtin()) && "All".equals(filter)) continue;
            if (!q.isEmpty() && !(e.name().toLowerCase(Locale.ROOT).contains(q) || e.id().contains(q) || e.description().toLowerCase(Locale.ROOT).contains(q))) continue;
            boolean pass = switch (filter) {
                case "Enabled" -> e.enabled() && mm.pendingFor(e) == null;
                case "Disabled" -> !e.enabled();
                case "Problems" -> e.hasProblems();
                case "Pending" -> mm.pendingFor(e) != null;
                case "All" -> true;
                default -> filter.equals(e.category());
            };
            if (pass) list.add(e);
        }
        if (list.isEmpty()) { Render.textCentered(g, "No mods match.", (x1 + x2) / 2, y + 20, Theme.TEXT_MUTED); return y - top + 40; }

        int listX2 = selected != null ? x1 + (x2 - x1) * 55 / 100 : x2;
        int startY = y;
        for (ModEntry e : list) {
            int h = 26;
            if (y + h >= py1 + 30 && y <= bottom) {
                boolean hov = Render.hovered(mx, my, x1 + 2, y, listX2 - 2, y + h - 2) && visible(y, y + h);
                boolean sel = selected != null && e.id().equals(selected.id()) && java.util.Objects.equals(e.file(), selected.file());
                Render.card(g, x1 + 2, y, listX2 - 2, y + h - 2, 5, hov || sel);
                if (sel) g.fill(x1 + 2, y + 4, x1 + 4, y + h - 6, nc.accent());
                int nameColor = !e.enabled() ? Theme.TEXT_MUTED : e.hasProblems() ? Theme.GOLD : Theme.TEXT;
                Render.text(g, trim(e.name(), listX2 - x1 - 140), x1 + 9, y + 3, nameColor);
                Render.text(g, trim(e.version() + "  •  " + e.id(), listX2 - x1 - 120), x1 + 9, y + 13, Theme.TEXT_MUTED);
                ModManager.Op op = mm.pendingFor(e);
                String badge = op != null ? "→ " + op.name().toLowerCase(Locale.ROOT) + " on restart"
                        : !e.loaded() && e.enabled() && e.problems().isEmpty() ? "new, restart" : !e.enabled() ? "disabled" : e.hasProblems() ? "⚠ issue" : updates.containsKey(e.fileName()) ? "update" : e.category();
                int bc = op != null ? Theme.GOLD : updates.containsKey(e.fileName()) ? Theme.EVERGREEN : e.hasProblems() ? Theme.GOLD : Theme.TEXT_MUTED;
                Render.pill(g, badge, listX2 - 8 - Render.width(badge) - 8, y + 7, bc);
                if (visible(y, y + h)) hits.add(new Hit(x1 + 2, y, listX2 - 2, y + h - 2, () -> selected = e, null));
            }
            y += h;
        }
        if (selected != null) details(g, mx, my, listX2 + 4, startY, x2, bottom);
        return y - top;
    }

    private void details(GuiGraphics g, int mx, int my, int x1, int y, int x2, int bottom) {
        ModEntry e = selected;
        int top = Math.max(y, py1 + 34 + (int) 0);
        int dy = (int) (top + scroll); // keep the detail panel fixed while the list scrolls
        dy = Math.max(py1 + 34, Math.min(dy, bottom - 150));
        Render.card(g, x1, dy, x2 - 2, Math.min(bottom, dy + 260), 6, false);
        int ty = dy + 6;
        Render.text(g, trim(e.name(), x2 - x1 - 12), x1 + 6, ty, nc.accent()); ty += 11;
        Render.text(g, trim(e.version() + "  •  " + e.environment() + "  •  " + e.category(), x2 - x1 - 12), x1 + 6, ty, Theme.TEXT_DIM); ty += 11;
        if (!e.authors().isEmpty()) { Render.text(g, trim("by " + String.join(", ", e.authors()), x2 - x1 - 12), x1 + 6, ty, Theme.TEXT_MUTED); ty += 11; }
        if (e.fileName() != null) { Render.text(g, trim(e.fileName(), x2 - x1 - 12), x1 + 6, ty, Theme.TEXT_MUTED); ty += 11; }
        ty += 3;
        for (String line : wrap(e.description(), x2 - x1 - 14, 4)) { Render.text(g, line, x1 + 6, ty, Theme.TEXT); ty += 10; }
        ty += 4;
        if (!e.dependencies().isEmpty()) { Render.text(g, trim("Requires: " + String.join(", ", e.dependencies()), x2 - x1 - 12), x1 + 6, ty, Theme.TEXT_DIM); ty += 11; }
        for (String p : e.problems()) { for (String line : wrap("⚠ " + p, x2 - x1 - 14, 2)) { Render.text(g, line, x1 + 6, ty, Theme.GOLD); ty += 10; } }
        ModUpdates.Update u = updates.get(e.fileName());
        if (u != null) { Render.text(g, trim("Update: " + u.currentVersion() + " → " + u.newVersion(), x2 - x1 - 12), x1 + 6, ty, Theme.EVERGREEN); ty += 11; }
        ty += 4;
        if (e.fileName() == null) {
            Render.text(g, e.nested() ? "Bundled inside another mod." : "Built in; can't be changed.", x1 + 6, ty, Theme.TEXT_MUTED);
            return;
        }
        int bx = x1 + 6;
        boolean isNexus = "nexus".equals(e.id());
        if (e.enabled()) { if (!isNexus) { button(g, mx, my, bx, ty, bx + 60, ty + 14, "Disable", () -> act(e, ModManager.Op.DISABLE)); bx += 64; } }
        else { button(g, mx, my, bx, ty, bx + 60, ty + 14, "Enable", () -> act(e, ModManager.Op.ENABLE)); bx += 64; }
        if (!isNexus) { button(g, mx, my, bx, ty, bx + 60, ty + 14, "Remove", () -> act(e, ModManager.Op.REMOVE)); bx += 64; }
        if (u != null) button(g, mx, my, bx, ty, bx + 60, ty + 14, "Update", () -> update(e, u));
    }

    private void act(ModEntry e, ModManager.Op op) {
        try { mm.queue(e, op); status = mm.pendingFor(e) == null ? "Change undone" : e.name() + " will be " + op.name().toLowerCase(Locale.ROOT) + "d on restart"; }
        catch (IllegalArgumentException ex) { status = ex.getMessage(); }
    }

    private void update(ModEntry e, ModUpdates.Update u) {
        status = "Downloading " + u.newFileName() + "...";
        ModUpdates.install(mm, e, u).whenComplete((name, err) -> minecraft.execute(() -> {
            if (err != null) { status = "Update failed: " + rootMessage(err); return; }
            mm.queueFile(name + ".disabled", ModManager.Op.ENABLE);
            mm.queueFile(e.fileName(), ModManager.Op.REMOVE);
            updates.remove(e.fileName());
            selected = null;
            status = "Downloaded " + name + ". It replaces the old version on restart.";
        }));
    }

    private void checkUpdates() {
        checking = true;
        status = "Asking Modrinth (only file hashes are sent)...";
        ModUpdates.check(mm.mods(), ModManager.minecraftVersion()).whenComplete((list, err) -> minecraft.execute(() -> {
            checking = false;
            if (err != null) { status = "Update check failed: " + rootMessage(err); return; }
            updates.clear();
            for (ModUpdates.Update u : list) updates.put(u.file(), u);
            status = list.isEmpty() ? "Everything is up to date (for mods published on Modrinth)" : list.size() + " update(s) available";
        }));
    }

    private void importJar() {
        String picked;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            filters.put(stack.UTF8("*.jar")).flip();
            picked = TinyFileDialogs.tinyfd_openFileDialog("Import Fabric mod", "", filters, "Fabric mod (*.jar)", false);
        } catch (Throwable t) {
            status = "File picker unavailable: put jars in the mods folder instead";
            return;
        }
        if (picked == null) return;
        try { status = "Imported " + mm.importJar(Path.of(picked)) + ". Restart to load it."; }
        catch (Exception ex) { status = "Import failed: " + ex.getMessage(); }
    }

    // ------------------------------------------------------------------ profiles tab
    private double profiles(GuiGraphics g, int mx, int my, int x1, int y, int x2) {
        int top = y;
        Render.text(g, "A mod profile remembers which jars are enabled. Applying one queues the changes for the next start.", x1 + 4, y, Theme.TEXT_DIM);
        y += 14;
        button(g, mx, my, x1 + 156, py1 + 32, x1 + 240, py1 + 48, "Save current", () -> {
            try { mm.saveProfile(profileName.getValue().trim()); status = "Saved mod profile " + profileName.getValue().trim(); }
            catch (Exception ex) { status = ex.getMessage(); }
        });
        List<String> ps = mm.profiles();
        if (ps.isEmpty()) Render.text(g, "No mod profiles yet. Type a name above and press Save current.", x1 + 4, y + 6, Theme.TEXT_MUTED);
        for (String p : ps) {
            Render.card(g, x1 + 2, y, x2 - 2, y + 20, 5, false);
            Render.text(g, p, x1 + 10, y + 6, Theme.TEXT);
            button(g, mx, my, x2 - 70, y + 3, x2 - 6, y + 17, "Apply", () -> {
                try { int n = mm.applyProfile(p); mm.refresh(); status = n == 0 ? "Already matches " + p : n + " change(s) queued for restart"; }
                catch (Exception ex) { status = ex.getMessage(); }
            });
            y += 24;
        }
        return y - top + 10;
    }

    // ------------------------------------------------------------------ backups tab
    private double backupsTab(GuiGraphics g, int mx, int my, int x1, int y, int x2) {
        int top = y;
        Render.text(g, "Backups contain config/ and your Nexus profiles. Restores apply at the next start, before mods load.", x1 + 4, y, Theme.TEXT_DIM);
        y += 14;
        button(g, mx, my, x1 + 2, y, x1 + 110, y + 14, "Back up now", () -> {
            try { status = "Created " + backups.create("manual").getFileName(); } catch (Exception ex) { status = "Backup failed: " + ex.getMessage(); }
        });
        button(g, mx, my, x1 + 114, y, x1 + 210, y + 14, "Open folder", () -> { try { java.nio.file.Files.createDirectories(backups.dir()); } catch (Exception ignored) {} Util.getPlatform().openPath(backups.dir()); });
        String pend = backups.pendingRestore();
        if (pend != null) button(g, mx, my, x2 - 150, y, x2 - 2, y + 14, "Cancel queued restore", () -> { try { backups.cancelRestore(); status = "Restore cancelled"; } catch (Exception ignored) {} });
        y += 20;
        if (pend != null) { Render.text(g, "⚠ " + pend + " will be restored on the next start.", x1 + 4, y, Theme.GOLD); y += 14; }
        List<Path> list = backups.list();
        if (list.isEmpty()) Render.text(g, "No backups yet. Nexus also makes one automatically each day you play.", x1 + 4, y + 4, Theme.TEXT_MUTED);
        for (Path p : list) {
            Render.card(g, x1 + 2, y, x2 - 2, y + 20, 5, false);
            String size = (p.toFile().length() / 1024) + " KB";
            Render.text(g, p.getFileName().toString(), x1 + 10, y + 6, Theme.TEXT);
            Render.text(g, size, x2 - 90 - Render.width(size), y + 6, Theme.TEXT_MUTED);
            button(g, mx, my, x2 - 80, y + 3, x2 - 6, y + 17, "Restore", () -> {
                try { backups.queueRestore(p); status = "Restore queued. Restart Minecraft to apply it."; } catch (Exception ex) { status = ex.getMessage(); }
            });
            y += 24;
        }
        return y - top + 10;
    }

    private static String rootMessage(Throwable t) {
        while (t.getCause() != null) t = t.getCause();
        return t.getMessage();
    }

    private static List<String> wrap(String s, int w, int maxLines) {
        List<String> out = new ArrayList<>();
        if (s == null || s.isBlank()) return out;
        StringBuilder line = new StringBuilder();
        for (String word : s.replace('\n', ' ').split(" ")) {
            if (Render.width(line + " " + word) > w && line.length() > 0) {
                out.add(line.toString());
                line.setLength(0);
                if (out.size() == maxLines) { out.set(maxLines - 1, trim(out.get(maxLines - 1) + "...", w)); return out; }
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }
}
