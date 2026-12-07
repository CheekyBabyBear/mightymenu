package dev.nexus.client.module;

import dev.nexus.client.NexusClient;
import dev.nexus.client.core.Edition;
import dev.nexus.client.core.ServerPolicy;
import dev.nexus.client.module.hud.HudModule;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Central registry for every module of both editions.
 *
 * <p>Per-frame and per-tick dispatch only walks the cached list of <em>enabled</em> modules of the
 * current edition, so having 100+ registered modules costs nothing while they are off.
 * The cache is rebuilt only when a module is toggled or the edition changes.</p>
 */
public final class ModuleManager {
    private static final int RECENT_MAX = 8;

    private final List<Module> all = new ArrayList<>();
    private final Deque<Module> recent = new ArrayDeque<>();
    private Edition edition;
    private List<Module> editionCache;
    private List<Module> activeCache;

    public ModuleManager(Edition edition) { this.edition = edition; }

    public void register(Module m) {
        if (find(m.name).isPresent()) throw new IllegalStateException("Duplicate module " + m.name);
        all.add(m);
        invalidate();
    }

    private void invalidate() { editionCache = null; activeCache = null; }

    /** Called by {@link Module#setEnabled(boolean, boolean)}. */
    void onToggled(Module m, boolean byUser) {
        activeCache = null;
        if (byUser) {
            recent.remove(m);
            recent.addFirst(m);
            while (recent.size() > RECENT_MAX) recent.removeLast();
        }
    }

    public void setEdition(Edition e) {
        for (Module m : all) if (!m.availableIn(e) && m.isEnabled()) m.setEnabled(false, false);
        edition = e;
        recent.clear();
        invalidate();
    }

    public Edition edition() { return edition; }

    /** All modules usable in the current edition (cached, unmodifiable). */
    public List<Module> modules() {
        List<Module> c = editionCache;
        if (c == null) {
            List<Module> out = new ArrayList<>();
            for (Module m : all) if (m.availableIn(edition)) out.add(m);
            editionCache = c = List.copyOf(out);
        }
        return c;
    }

    /** Enabled modules of the current edition (cached, unmodifiable). */
    public List<Module> active() {
        List<Module> c = activeCache;
        if (c == null) {
            List<Module> out = new ArrayList<>();
            for (Module m : modules()) if (m.isEnabled()) out.add(m);
            activeCache = c = List.copyOf(out);
        }
        return c;
    }

    /** Recently toggled modules of this session, newest first. */
    public List<Module> recent() {
        List<Module> out = new ArrayList<>();
        for (Module m : recent) if (m.availableIn(edition)) out.add(m);
        return out;
    }

    public List<Module> registeredForAllEditions() { return List.copyOf(all); }

    public List<Module> byCategory(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : modules()) if (m.category == c) out.add(m);
        out.sort(Comparator.comparing(m -> m.name));
        return out;
    }

    public List<Module> search(String q) {
        String s = q.toLowerCase(Locale.ROOT).trim();
        List<Module> out = new ArrayList<>();
        for (Module m : modules()) {
            if (m.name.toLowerCase(Locale.ROOT).contains(s) || m.description.toLowerCase(Locale.ROOT).contains(s)
                    || m.category.display.toLowerCase(Locale.ROOT).contains(s)) out.add(m);
        }
        out.sort(Comparator.comparing(m -> m.name));
        return out;
    }

    public List<Category> categories() {
        List<Category> out = new ArrayList<>();
        for (Category c : Category.values()) if (c.editions.contains(edition)) out.add(c);
        return out;
    }

    public Optional<Module> find(String name) {
        for (Module m : all) if (m.name.equalsIgnoreCase(name) || m.name.replace(" ", "").equalsIgnoreCase(name)) return Optional.of(m);
        return Optional.empty();
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T get(Class<T> type) {
        for (Module m : all) if (type.isInstance(m)) return (T) m;
        throw new IllegalArgumentException("No module " + type.getSimpleName());
    }

    public List<HudModule> hudModules() {
        List<HudModule> out = new ArrayList<>();
        for (Module m : modules()) if (m instanceof HudModule h) out.add(h);
        return out;
    }

    public void tick() {
        boolean allowed = ServerPolicy.restrictedAllowedHere();
        for (Module m : active()) {
            if (m.restricted && !allowed) { m.setEnabled(false, true); continue; }
            long t0 = System.nanoTime();
            try { m.onTick(); } catch (Throwable t) { NexusClient.LOG.error("Tick failed in {}", m.name, t); }
            ModuleProfiler.record(m, System.nanoTime() - t0);
        }
    }

    public void renderHud(GuiGraphics g, float delta) {
        for (Module m : active()) {
            long t0 = System.nanoTime();
            try { m.onHud(g, delta); } catch (Throwable t) { NexusClient.LOG.error("HUD failed in {}", m.name, t); }
            ModuleProfiler.record(m, System.nanoTime() - t0);
        }
    }

    public void renderWorld(WorldRenderContext ctx) {
        for (Module m : active()) {
            long t0 = System.nanoTime();
            try { m.onWorldRender(ctx); } catch (Throwable t) { NexusClient.LOG.error("World render failed in {}", m.name, t); }
            ModuleProfiler.record(m, System.nanoTime() - t0);
        }
    }

    /** Panic: turns off every module at once. */
    public void disableAll() {
        for (Module m : all) if (m.isEnabled()) m.setEnabled(false, false);
    }

    public void onKey(int key) {
        for (Module m : modules()) if (m.keybind.get() == key) m.toggle();
    }
}
