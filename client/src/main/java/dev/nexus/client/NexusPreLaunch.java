package dev.nexus.client;

import dev.nexus.client.config.BackupManager;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

/**
 * Runs before Minecraft and other mods initialise: applies a configuration backup restore
 * queued from the Mod Manager, so mods read the restored files instead of overwriting them.
 * Nothing else happens here and no Minecraft classes are touched.
 */
public final class NexusPreLaunch implements PreLaunchEntrypoint {
    @Override
    public void onPreLaunch() {
        try {
            new BackupManager(FabricLoader.getInstance().getGameDir()).applyPendingRestore();
        } catch (Throwable t) {
            org.slf4j.LoggerFactory.getLogger("Nexus").error("Pre-launch restore failed", t);
        }
    }
}
