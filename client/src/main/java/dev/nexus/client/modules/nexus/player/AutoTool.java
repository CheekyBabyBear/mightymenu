package dev.nexus.client.modules.nexus.player;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Selects the fastest hotbar tool for the block you are mining. */
public final class AutoTool extends Module {
    private final BoolSetting switchBack = add(new BoolSetting("Switch back", "Return to your previous slot when you stop mining", true));
    private final BoolSetting protect = add(new BoolSetting("Protect tools", "Skip tools with less than 5% durability", true));
    private int previous = -1;

    public AutoTool() { super("Auto Tool", "Picks the best tool while mining", Category.PLAYER, true); }

    @Override public void onTick() {
        if (!inWorld() || mc.gameMode == null) return;
        var inv = mc.player.getInventory();
        boolean mining = mc.options.keyAttack.isDown() && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        if (!mining) {
            if (previous >= 0 && switchBack.get()) inv.setSelectedSlot(previous);
            previous = -1;
            return;
        }
        var state = mc.level.getBlockState(((BlockHitResult) mc.hitResult).getBlockPos());
        int best = inv.getSelectedSlot();
        float bestSpeed = inv.getItem(best).getDestroySpeed(state);
        for (int i = 0; i < 9; i++) {
            var st = inv.getItem(i);
            if (protect.get() && st.isDamageableItem() && st.getMaxDamage() - st.getDamageValue() < st.getMaxDamage() * 0.05) continue;
            float s = st.getDestroySpeed(state);
            if (s > bestSpeed + 0.01f) { bestSpeed = s; best = i; }
        }
        if (best != inv.getSelectedSlot()) {
            if (previous < 0) previous = inv.getSelectedSlot();
            inv.setSelectedSlot(best);
        }
    }
}
