package dev.nexus.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nexus.client.command.NexusCommands;
import dev.nexus.client.config.ConfigManager;
import dev.nexus.client.core.ClientSettings;
import dev.nexus.client.core.Edition;
import dev.nexus.client.core.EditionDetector;
import dev.nexus.client.core.Friends;
import dev.nexus.client.core.Notifications;
import dev.nexus.client.core.ServerPolicy;
import dev.nexus.client.core.Waypoints;
import dev.nexus.client.gui.ClickGuiScreen;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.ModuleManager;
import dev.nexus.client.modules.nexus.ActivityRadar;
import dev.nexus.client.modules.nexus.AutoClicker;
import dev.nexus.client.modules.nexus.AutoTotem;
import dev.nexus.client.modules.nexus.Fly;
import dev.nexus.client.modules.nexus.Panic;
import dev.nexus.client.modules.nexus.PlayerEsp;
import dev.nexus.client.modules.nexus.SpawnerNotifier;
import dev.nexus.client.modules.nexus.Speed;
import dev.nexus.client.modules.nexus.Spider;
import dev.nexus.client.modules.nexus.Step;
import dev.nexus.client.modules.nexus.StorageFinder;
import dev.nexus.client.modules.nexus.Triggerbot;
import dev.nexus.client.modules.normal.ArmorHud;
import dev.nexus.client.modules.normal.ClockHud;
import dev.nexus.client.modules.normal.CoordinatesHud;
import dev.nexus.client.modules.normal.CpsHud;
import dev.nexus.client.modules.normal.CustomCrosshair;
import dev.nexus.client.modules.normal.FpsHud;
import dev.nexus.client.modules.normal.Fullbright;
import dev.nexus.client.modules.normal.Keystrokes;
import dev.nexus.client.modules.normal.ModuleListHud;
import dev.nexus.client.modules.normal.Optimizer;
import dev.nexus.client.modules.normal.PingHud;
import dev.nexus.client.modules.normal.PotionHud;
import dev.nexus.client.modules.normal.ToggleSprint;
import dev.nexus.client.modules.normal.WaypointsHud;
import dev.nexus.client.modules.normal.Zoom;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class NexusClient implements ClientModInitializer {
    public static final String MOD_ID = "nexus";
    public static final Logger LOG = LoggerFactory.getLogger("Nexus");
    private static NexusClient instance;

    private Edition edition;
    private ModuleManager modules;
    private ConfigManager config;
    private final ClientSettings settings = new ClientSettings();
    private final Notifications notifications = new Notifications();
    private final Friends friends = new Friends();
    private final Waypoints waypoints = new Waypoints();
    private KeyMapping clickGuiKey, zoomKey;
    private final Map<Integer, Boolean> keyStates = new HashMap<>();
    private int autosave;
    private dev.nexus.client.modmanager.ModManager modManager;
    private dev.nexus.client.config.BackupManager backups;
    private dev.nexus.client.accounts.AccountManager accounts;

    public static NexusClient get() { return instance; }
    public static boolean ready() { return instance != null && instance.modules != null; }

    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath(MOD_ID, path); }

    @Override
    public void onInitializeClient() {
        instance = this;
        Minecraft mc = Minecraft.getInstance();
        edition = EditionDetector.detect(mc.gameDirectory.toPath());
        LOG.info("Nexus Client starting in {} edition", edition);

        config = new ConfigManager(mc.gameDirectory.toPath());
        modManager = new dev.nexus.client.modmanager.ModManager(mc.gameDirectory.toPath());
        backups = new dev.nexus.client.config.BackupManager(mc.gameDirectory.toPath());
        accounts = new dev.nexus.client.accounts.AccountManager(mc.gameDirectory.toPath());
        modules = new ModuleManager(edition);
        registerModules();

        KeyMapping.Category cat = KeyMapping.Category.register(id("nexus"));
        clickGuiKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.nexus.clickgui", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, cat));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.nexus.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, cat));

        config.loadShared();
        config.loadEditionState(edition);
        if (!config.loadProfile(edition, config.activeProfile())) config.loadProfile(edition, "default");
        if (config.profiles(edition).isEmpty()) applyFirstRunDefaults();

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudElementRegistry.addLast(id("hud"), (g, delta) -> {
            if (mc.options.hideGui) return;
            modules.renderHud(g, delta.getGameTimeDeltaPartialTick(true));
            notifications.render(g);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> {
            CustomCrosshair cc = modules.get(CustomCrosshair.class);
            if (cc.isEnabled()) cc.draw(g); else original.render(g, delta);
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(this::onJoin));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> saveAll());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> saveAll());
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> NexusCommands.register(dispatcher));
    }

    private void registerModules() {
        List<Module> list = List.of(
                // NORMAL edition (also available in NEXUS)
                new ModuleListHud(), new FpsHud(), new PingHud(), new CoordinatesHud(), new ClockHud(), new CpsHud(),
                new Keystrokes(), new ArmorHud(), new PotionHud(), new WaypointsHud(),
                new Zoom(), new Fullbright(), new CustomCrosshair(), new ToggleSprint(), new Optimizer(),
                // NEXUS edition only
                new Triggerbot(), new AutoClicker(), new AutoTotem(),
                new Fly(), new Speed(), new Spider(), new Step(),
                new PlayerEsp(),
                new StorageFinder(), new SpawnerNotifier(), new ActivityRadar(),
                new Panic());
        list.forEach(modules::register);
    }

    private void applyFirstRunDefaults() {
        for (Class<? extends Module> c : List.of(ModuleListHud.class, FpsHud.class, CoordinatesHud.class, Zoom.class, Optimizer.class)) {
            modules.get(c).setEnabled(true, false);
        }
        config.saveProfile(edition, "default");
    }

    private void tick(Minecraft mc) {
        while (clickGuiKey.consumeClick()) if (mc.screen == null) mc.setScreen(new ClickGuiScreen());
        if (mc.screen == null && mc.getWindow() != null) {
            for (Module m : modules.modules()) {
                int key = m.keybind.get();
                if (key < 0) continue;
                boolean down = InputConstants.isKeyDown(mc.getWindow(), key);
                boolean was = keyStates.getOrDefault(key, false);
                if (down && !was) m.toggle();
                keyStates.put(key, down);
            }
        } else keyStates.clear();
        if (mc.player != null) modules.tick();
        if (++autosave >= 20 * 60) { autosave = 0; saveAll(); }
    }

    private void onJoin() {
        String server = ServerPolicy.currentServerKey();
        if (server == null) return;
        String bound = config.profileForServer(server);
        if (bound != null && !bound.equals(config.activeProfile())) {
            config.saveActive(edition);
            if (config.loadProfile(edition, bound)) notifications.push("Profile", "Loaded " + bound + " for " + server, accent());
        }
        if (edition == Edition.NEXUS && !ServerPolicy.restrictedAllowedHere()) {
            notifications.push("Server rules", "Gameplay modules are off here. /nexus server allow if permitted.", 0xFFFFD166);
        }
    }

    public void switchEdition(Edition next) {
        if (next == edition) return;
        config.saveActive(edition);
        modules.setEdition(next);
        edition = next;
        config.loadEditionState(next);
        if (!config.loadProfile(next, config.activeProfile())) config.loadProfile(next, "default");
        if (config.profiles(next).isEmpty()) applyFirstRunDefaults();
        notifications.push("Edition", "Switched to " + next.display + " edition", next.accent);
    }

    public void saveAll() {
        try {
            config.saveActive(edition);
            config.saveShared();
        } catch (Exception e) {
            LOG.error("Saving config failed", e);
        }
    }

    public Edition edition() { return edition; }
    public dev.nexus.client.modmanager.ModManager modManager() { return modManager; }
    public dev.nexus.client.config.BackupManager backups() { return backups; }
    public dev.nexus.client.accounts.AccountManager accounts() { return accounts; }
    public ModuleManager modules() { return modules; }
    public ConfigManager config() { return config; }
    public ClientSettings settings() { return settings; }
    public Notifications notifications() { return notifications; }
    public Friends friends() { return friends; }
    public Waypoints waypoints() { return waypoints; }
    public KeyMapping clickGuiKey() { return clickGuiKey; }
    public KeyMapping zoomKey() { return zoomKey; }
    public int accent() { return settings.accent(edition); }
    public int accent2() { return settings.accent2(edition); }
}
