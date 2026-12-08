package dev.nexus.client.modules.nexus.player;


import dev.nexus.client.compat.Client;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.module.setting.TextSetting;
import dev.nexus.client.util.Inventories;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/** Drops junk items (configurable list of item ids) while your inventory is open. */
public final class InventoryCleaner extends Module {
    private final TextSetting junk = add(new TextSetting("Junk items", "Space separated item ids to drop",
            "rotten_flesh poisonous_potato spider_eye string bone arrow_tipped kelp", 512));
    private final NumberSetting delay = add(new NumberSetting("Delay", "Ticks between drops", 3, 0, 20, 1));
    private int wait;

    public InventoryCleaner() { super("Inventory Cleaner", "Drops junk while your inventory is open", Category.PLAYER, true); }

    @Override public void onTick() {
        if (!inWorld() || !(Client.screen() instanceof InventoryScreen) || wait-- > 0) return;
        Set<String> ids = Arrays.stream(junk.get().split("\\s+")).filter(s -> !s.isBlank())
                .map(s -> s.contains(":") ? s : "minecraft:" + s).collect(Collectors.toSet());
        var inv = mc.player.getInventory();
        for (int i = 9; i < 36; i++) {
            if (ids.contains(Inventories.id(inv.getItem(i)))) { Inventories.dropAll(i); wait = delay.getInt(); return; }
        }
        for (int i = 0; i < 9; i++) {
            if (ids.contains(Inventories.id(inv.getItem(i)))) { Inventories.dropAll(i); wait = delay.getInt(); return; }
        }
    }
}
