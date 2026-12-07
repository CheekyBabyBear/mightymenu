package dev.nexus.client.modules.nexus.combat;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

/** Health, armor and distance of the entity you are looking at or last hit. */
public final class TargetHud extends HudModule {
    private final NumberSetting hold = add(new NumberSetting("Linger", "Seconds to keep showing the last target", 3, 0, 10, 0.5));
    private LivingEntity target;
    private long lastSeen;
    private float shownHealth;

    public TargetHud() {
        super("Target HUD", "Shows your current target's health, armor and distance", Category.COMBAT, false, 0.55, 0.55);
        visualAdvantage();
    }

    @Override public void onTick() {
        if (!inWorld()) { target = null; return; }
        if (mc.hitResult instanceof EntityHitResult eh && eh.getEntity() instanceof LivingEntity le) { target = le; lastSeen = System.currentTimeMillis(); }
        else if (mc.player.getLastHurtMob() != null && mc.player.tickCount - mc.player.getLastHurtMobTimestamp() < 20) { target = mc.player.getLastHurtMob(); lastSeen = System.currentTimeMillis(); }
        if (target != null && (!target.isAlive() || System.currentTimeMillis() - lastSeen > hold.get() * 1000)) target = null;
    }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        width = 130; height = 40;
        LivingEntity t = target;
        if (t == null && !editor) { width = 0; height = 0; return; }
        String name = t == null ? "Target" : t.getName().getString();
        float hp = t == null ? 14 : t.getHealth(), max = t == null ? 20 : t.getMaxHealth(), abs = t == null ? 0 : t.getAbsorptionAmount();
        shownHealth = Render.approach(shownHealth, hp, 0.25f);
        Render.text(g, Render.width(name) > 120 ? name.substring(0, 16) : name, 2, 2, 0xFFFFFFFF);
        String dist = t == null ? "3.0m" : String.format(java.util.Locale.ROOT, "%.1fm", mc.player.distanceTo(t));
        Render.text(g, dist, 128 - Render.width(dist), 2, 0xFFB0B0C0);
        float pct = Math.max(0, Math.min(1, shownHealth / max));
        Render.roundRect(g, 2, 14, 128, 20, 3, 0x40FFFFFF);
        int col = pct > 0.5f ? 0xFF2FBF71 : pct > 0.25f ? 0xFFFFD166 : 0xFFE63946;
        Render.roundRect(g, 2, 14, 2 + (int) (126 * pct), 20, 3, col);
        String hpText = String.format(java.util.Locale.ROOT, "%.1f / %.0f", hp, max) + (abs > 0 ? String.format(java.util.Locale.ROOT, " +%.0f", abs) : "");
        Render.text(g, hpText, 2, 24, 0xFFE0E0E0);
        if (t != null) {
            int x = 128 - 4 * 17;
            for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                var st = t.getItemBySlot(s);
                if (!st.isEmpty()) {
                    g.pose().pushMatrix(); g.pose().translate(x, 22); g.pose().scale(0.9f, 0.9f);
                    g.renderItem(st, 0, 0); g.pose().popMatrix();
                }
                x += 17;
            }
        }
    }
}
