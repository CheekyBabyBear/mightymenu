package dev.nexus.client.modules.normal;

import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ArmorHud extends HudModule {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private final BoolSetting durability = add(new BoolSetting("Durability %", "Show remaining durability", true));
    private final BoolSetting hands = add(new BoolSetting("Held items", "Include main hand and offhand", true));

    public ArmorHud() { super("Armor HUD", "Shows equipped armor and durability", 0.85, 0.75); }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        int y = 0, w = 18;
        for (EquipmentSlot slot : SLOTS) {
            if (!hands.get() && (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND)) continue;
            ItemStack st = mc.player == null ? ItemStack.EMPTY : mc.player.getItemBySlot(slot);
            if (st.isEmpty() && editor) st = new ItemStack(slot == EquipmentSlot.HEAD ? Items.DIAMOND_HELMET : slot == EquipmentSlot.CHEST ? Items.DIAMOND_CHESTPLATE : slot == EquipmentSlot.LEGS ? Items.DIAMOND_LEGGINGS : slot == EquipmentSlot.FEET ? Items.DIAMOND_BOOTS : Items.AIR);
            if (st.isEmpty()) continue;
            g.renderItem(st, 0, y);
            g.renderItemDecorations(mc.font, st, 0, y);
            if (durability.get() && st.isDamageableItem()) {
                int pct = Math.round(100f * (st.getMaxDamage() - st.getDamageValue()) / st.getMaxDamage());
                int c = pct > 50 ? 0xFF4CFFB0 : pct > 20 ? 0xFFFFD166 : 0xFFFF5470;
                String t = pct + "%";
                Render.text(g, t, 19, y + 4, c);
                w = Math.max(w, 19 + Render.width(t));
            }
            y += 17;
        }
        width = w;
        height = Math.max(16, y);
    }
}
