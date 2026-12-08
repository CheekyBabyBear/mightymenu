package dev.nexus.client.modules.nexus.player;


import dev.nexus.client.compat.Client;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ShulkerBoxMenu;

/** Shift-clicks every item out of an opened chest, barrel or shulker box, with a delay. */
public final class ChestStealer extends Module {
    private final NumberSetting delay = add(new NumberSetting("Delay", "Ticks between items", 2, 0, 10, 1));
    private final BoolSetting close = add(new BoolSetting("Auto close", "Close the container when empty", true));
    private int wait;

    public ChestStealer() { super("Chest Stealer", "Takes everything out of containers you open", Category.PLAYER, true); }

    @Override public void onTick() {
        if (!inWorld() || !(Client.screen() instanceof AbstractContainerScreen<?> scr)) return;
        var menu = scr.getMenu();
        int size;
        if (menu instanceof ChestMenu cm) size = cm.getRowCount() * 9;
        else if (menu instanceof ShulkerBoxMenu) size = 27;
        else return;
        if (wait-- > 0) return;
        for (int i = 0; i < size; i++) {
            if (!menu.getSlot(i).getItem().isEmpty()) {
                mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0, ClickType.QUICK_MOVE, mc.player);
                wait = delay.getInt();
                return;
            }
        }
        if (close.get()) mc.player.closeContainer();
    }
}
