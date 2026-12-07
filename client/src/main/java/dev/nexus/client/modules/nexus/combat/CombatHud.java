package dev.nexus.client.modules.nexus.combat;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Combat readouts: reach of your last hit, critical-hit readiness, attack cooldown, totem count
 * and lowest armor durability. Information only; changes nothing about how you fight.
 */
public final class CombatHud extends HudModule {
    private final BoolSetting reach = add(new BoolSetting("Reach", "Distance of your last hit", true));
    private final BoolSetting crit = add(new BoolSetting("Crit indicator", "Shows when a hit would be a critical", true));
    private final BoolSetting cooldown = add(new BoolSetting("Cooldown", "Attack charge", true));
    private final BoolSetting totems = add(new BoolSetting("Totems", "Totems in inventory", true));
    private final BoolSetting armor = add(new BoolSetting("Armor", "Lowest armor durability", true));
    private double lastReach;
    private int lastHurt = -1;

    public CombatHud() { super("Combat HUD", "Reach, crit, cooldown, totem and armor readouts", Category.COMBAT, false, 0.02, 0.45); }

    @Override public void onTick() {
        if (!inWorld()) return;
        var p = mc.player;
        if (p.getLastHurtMob() != null && p.getLastHurtMobTimestamp() != lastHurt) {
            lastHurt = p.getLastHurtMobTimestamp();
            var box = p.getLastHurtMob().getBoundingBox();
            var eye = p.getEyePosition();
            double cx = Math.max(box.minX, Math.min(eye.x, box.maxX)), cy = Math.max(box.minY, Math.min(eye.y, box.maxY)), cz = Math.max(box.minZ, Math.min(eye.z, box.maxZ));
            lastReach = eye.distanceTo(new net.minecraft.world.phys.Vec3(cx, cy, cz));
        }
    }

    private boolean critReady() {
        var p = mc.player;
        return p.fallDistance > 0 && !p.onGround() && !p.onClimbable() && !p.isInWater() && !p.isPassenger() && !p.isSprinting() && p.getAttackStrengthScale(0.5f) > 0.9f;
    }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        List<String[]> rows = new ArrayList<>();
        boolean live = mc.player != null;
        if (reach.get()) rows.add(new String[]{"Reach", String.format(Locale.ROOT, "%.2f", live ? lastReach : 3.0)});
        if (crit.get()) rows.add(new String[]{"Crit", live && critReady() ? "§aREADY" : "§7—"});
        if (cooldown.get()) rows.add(new String[]{"Charge", (live ? Math.round(mc.player.getAttackStrengthScale(0) * 100) : 100) + "%"});
        if (totems.get()) {
            int n = 0;
            if (live) { var inv = mc.player.getInventory(); for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) n += inv.getItem(i).getCount(); }
            rows.add(new String[]{"Totems", String.valueOf(n)});
        }
        if (armor.get()) {
            int low = 100;
            if (live) for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                var st = mc.player.getItemBySlot(s);
                if (st.isDamageableItem()) low = Math.min(low, Math.round(100f * (st.getMaxDamage() - st.getDamageValue()) / st.getMaxDamage()));
            }
            rows.add(new String[]{"Armor", (low < 20 ? "§c" : low < 50 ? "§e" : "") + low + "%"});
        }
        int w = 0, y = 0;
        for (String[] r : rows) {
            Render.text(g, r[0], 0, y, 0xFF9AA4B8);
            Render.text(g, r[1], 48, y, 0xFFFFFFFF);
            w = Math.max(w, 48 + Render.width(r[1]));
            y += 10;
        }
        width = Math.max(60, w); height = Math.max(10, y - 1);
    }
}
