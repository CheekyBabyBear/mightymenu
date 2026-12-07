package dev.nexus.client.modules.nexus.automation;

import dev.nexus.client.NexusClient;
import dev.nexus.client.baritone.BaritoneBridge;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;

/**
 * Base for modules that drive Baritone: enabling starts a Baritone command, disabling cancels it.
 * They are restricted (automation changes gameplay), so they only run in singleplayer or on servers
 * you have allowed with /nexus server allow.
 */
public abstract class BaritoneModule extends Module {
    protected BaritoneModule(String name, String description) {
        super(name, description, Category.AUTOMATION, true);
        note("Requires Baritone (not bundled). Install the Fabric build for your Minecraft version.");
    }

    protected abstract String command();

    @Override protected void onEnable() {
        if (!BaritoneBridge.available()) {
            NexusClient.get().notifications().push(name, "Baritone is not installed", 0xFFE63946);
            mc.execute(() -> setEnabled(false, false));
            return;
        }
        if (!BaritoneBridge.execute(command())) {
            NexusClient.get().notifications().push(name, "Baritone rejected: " + command(), 0xFFE63946);
            mc.execute(() -> setEnabled(false, false));
        }
    }

    @Override protected void onDisable() {
        if (BaritoneBridge.available()) BaritoneBridge.cancel();
    }

    @Override public String info() {
        String p = BaritoneBridge.activeProcess();
        return p == null ? null : p;
    }
}
