package dev.nexus.client.module;

import dev.nexus.client.core.Edition;
import dev.nexus.client.core.ServerPolicy;
import dev.nexus.client.module.hud.HudModule;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/** Central registry for every module of both editions. */
public final class ModuleManager {
    private final List<Module> all = new ArrayList<>();
    private Edition edition;

    public ModuleManager(Edition edition) { this.edition = edition; }

    public void register(Module m) {
        if (find(m.name).isPresent()) throw new IllegalStateException("Duplicate module " + m.name);
        all.add(m);
    }

    public void setEdition(Edition e) {
        for (Module m : all) if (!m.availableIn(e) && m.isEnabled()) m.setEnabled(false, false);
        edition = e;
    }

    public Edition edition() { return edition; }

    /** All modules usable in the current edition. */
    public List<Module> modules() {
        return all.stream().filter(m -> m.availableIn(edition)).collect(Collectors.toList());
    }

    public List<Module> registeredForAllEditions() { return List.copyOf(all); }

    public List<Module> byCategory(Category c) {
        return modules().stream().filter(m -> m.category == c).sorted(Comparator.comparing(m -> m.name)).collect(Collectors.toList());
    }

    public List<Module> search(String q) {
        String s = q.toLowerCase(Locale.ROOT).trim();
        return modules().stream()
                .filter(m -> m.name.toLowerCase(Locale.ROOT).contains(s) || m.description.toLowerCase(Locale.ROOT).contains(s))
                .sorted(Comparator.comparing(m -> m.name)).collect(Collectors.toList());
    }

    public List<Category> categories() {
        List<Category> out = new ArrayList<>();
        for (Category c : Category.values()) if (c.editions.contains(edition)) out.add(c);
        return out;
    }

    public Optional<Module> find(String name) {
        return all.stream().filter(m -> m.name.equalsIgnoreCase(name) || m.name.replace(" ", "").equalsIgnoreCase(name)).findFirst();
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T get(Class<T> type) {
        for (Module m : all) if (type.isInstance(m)) return (T) m;
        throw new IllegalArgumentException("No module " + type.getSimpleName());
    }

    public List<HudModule> hudModules() {
        return modules().stream().filter(m -> m instanceof HudModule).map(m -> (HudModule) m).collect(Collectors.toList());
    }

    public void tick() {
        boolean allowed = ServerPolicy.restrictedAllowedHere();
        for (Module m : modules()) {
            if (!m.isEnabled()) continue;
            if (m.restricted && !allowed) { m.setEnabled(false, true); continue; }
            try { m.onTick(); } catch (Throwable t) { dev.nexus.client.NexusClient.LOG.error("Tick failed in {}", m.name, t); }
        }
    }

    public void renderHud(GuiGraphics g, float delta) {
        for (Module m : modules()) {
            if (!m.isEnabled()) continue;
            try { m.onHud(g, delta); } catch (Throwable t) { dev.nexus.client.NexusClient.LOG.error("HUD failed in {}", m.name, t); }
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
