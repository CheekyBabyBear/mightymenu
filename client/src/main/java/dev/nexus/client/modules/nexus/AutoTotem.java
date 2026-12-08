package dev.nexus.client.modules.nexus;


import dev.nexus.client.compat.Client;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;

/** Keeps a Totem of Undying in the offhand. */
public final class AutoTotem extends Module {
    private final NumberSetting delay = add(new NumberSetting("Delay", "Ticks between swaps", 2, 0, 20, 1));
    private int wait;

    public AutoTotem() { super("Auto Totem", "Moves totems into your offhand", Category.COMBAT, true); }

    @Override public void onTick() {
        if (!inWorld() || mc.gameMode == null) return;
        if (Client.screen() != null && !(Client.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)) return;
        if (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
        if (wait-- > 0) return;
        var inv = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) {
                int menuSlot = i < 9 ? 36 + i : i; // hotbar 0-8 -> menu 36-44
                mc.gameMode.handleInventoryMouseClick(mc.player.inventoryMenu.containerId, menuSlot, 40, ClickType.SWAP, mc.player);
                wait = delay.getInt();
                return;
            }
        }
    }

    @Override public String info() {
        if (mc.player == null) return null;
        int n = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) n += inv.getItem(i).getCount();
        return String.valueOf(n);
    }
}
