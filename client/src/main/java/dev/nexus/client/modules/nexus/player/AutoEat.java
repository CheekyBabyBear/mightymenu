package dev.nexus.client.modules.nexus.player;


import dev.nexus.client.compat.Client;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Eats food from your hotbar when hunger drops below a threshold, then switches back. */
public final class AutoEat extends Module {
    private final NumberSetting hunger = add(new NumberSetting("Hunger", "Eat at or below this food level", 14, 1, 19, 1));
    private int previousSlot = -1;
    private boolean eating;

    public AutoEat() { super("Auto Eat", "Eats automatically when hungry", Category.PLAYER, true); }

    private static boolean food(ItemStack s) {
        return s.has(DataComponents.FOOD) && !s.is(Items.ROTTEN_FLESH) && !s.is(Items.SPIDER_EYE) && !s.is(Items.POISONOUS_POTATO) && !s.is(Items.PUFFERFISH) && !s.is(Items.CHORUS_FRUIT);
    }

    @Override public void onTick() {
        if (!inWorld() || Client.screen() != null) { stop(); return; }
        var p = mc.player;
        var inv = p.getInventory();
        if (eating) {
            if (p.getFoodData().getFoodLevel() >= 20 || !food(p.getMainHandItem())) stop();
            else mc.options.keyUse.setDown(true);
            return;
        }
        if (p.getFoodData().getFoodLevel() > hunger.getInt() || p.isUsingItem()) return;
        for (int i = 0; i < 9; i++) {
            if (food(inv.getItem(i))) {
                previousSlot = inv.getSelectedSlot();
                inv.setSelectedSlot(i);
                eating = true;
                mc.options.keyUse.setDown(true);
                return;
            }
        }
    }

    private void stop() {
        if (!eating) return;
        eating = false;
        mc.options.keyUse.setDown(false);
        if (mc.player != null && previousSlot >= 0) mc.player.getInventory().setSelectedSlot(previousSlot);
        previousSlot = -1;
    }

    @Override protected void onDisable() { stop(); }
}
