package dev.nexus.client.modules.nexus;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;

/** Toggling Panic instantly disables every module (bind it to a key). */
public final class Panic extends Module {
    public Panic() { super("Panic", "Disables every module immediately", Category.MISC); }

    @Override protected void onEnable() {
        NexusClient.get().modules().disableAll();
        NexusClient.get().notifications().push("Panic", "All modules disabled", 0xFFFF5470);
    }
}
