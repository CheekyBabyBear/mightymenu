package dev.nexus.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * Inventory helpers working on the player's own inventory menu (container 0).
 * Inventory index: 0-8 hotbar, 9-35 main, 36-39 armor, 40 offhand.
 * Menu slot: hotbar i -> 36+i, main i -> i, armor 36..39 -> 8..5, offhand -> 45.
 */
public final class Inventories {
    private Inventories() {}

    private static Minecraft mc() { return Minecraft.getInstance(); }

    public static int toMenuSlot(int invIndex) {
        if (invIndex < 9) return 36 + invIndex;
        if (invIndex < 36) return invIndex;
        if (invIndex < 40) return 8 - (invIndex - 36);
        return 45;
    }

    public static String id(ItemStack s) { return s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }
    public static String id(Item i) { return BuiltInRegistries.ITEM.getKey(i).toString(); }

    /** First inventory index (0-35) whose stack matches, searching hotbar last if preferHotbar is false. */
    public static int find(Predicate<ItemStack> p, int from, int to) {
        var inv = mc().player.getInventory();
        for (int i = from; i < to; i++) if (p.test(inv.getItem(i))) return i;
        return -1;
    }

    public static int count(Predicate<ItemStack> p) {
        var inv = mc().player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) { ItemStack s = inv.getItem(i); if (p.test(s)) n += s.getCount(); }
        return n;
    }

    /** Swaps an inventory slot with a hotbar slot using the vanilla number-key swap click. */
    public static void swapWithHotbar(int invIndex, int hotbar) {
        var p = mc().player;
        mc().gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, toMenuSlot(invIndex), hotbar, ClickType.SWAP, p);
    }

    /** Swaps an inventory slot with the offhand (button 40 = offhand swap key). */
    public static void swapWithOffhand(int invIndex) {
        var p = mc().player;
        mc().gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, toMenuSlot(invIndex), 40, ClickType.SWAP, p);
    }

    /** Swaps any two inventory slots with three pickup clicks. */
    public static void swap(int a, int b) {
        var p = mc().player;
        int id = p.inventoryMenu.containerId;
        mc().gameMode.handleInventoryMouseClick(id, toMenuSlot(a), 0, ClickType.PICKUP, p);
        mc().gameMode.handleInventoryMouseClick(id, toMenuSlot(b), 0, ClickType.PICKUP, p);
        mc().gameMode.handleInventoryMouseClick(id, toMenuSlot(a), 0, ClickType.PICKUP, p);
    }

    /** Shift-click (quick move) a slot of the currently open container menu. */
    public static void quickMove(int containerId, int menuSlot) {
        var p = mc().player;
        mc().gameMode.handleInventoryMouseClick(containerId, menuSlot, 0, ClickType.QUICK_MOVE, p);
    }

    /** Drops a whole stack from an inventory slot. */
    public static void dropAll(int invIndex) {
        var p = mc().player;
        mc().gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, toMenuSlot(invIndex), 1, ClickType.THROW, p);
    }
}
