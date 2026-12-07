package dev.nexus.client.modules.normal;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.KeySetting;
import dev.nexus.client.module.setting.ModeSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.util.Inventories;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;

/**
 * Inventory layouts (inspired by Inventory Profiles Next): save where each item type lives in
 * your inventory, then restore that layout with one key while your inventory is open. Uses normal
 * inventory clicks at a human pace (one swap every few ticks). Three layout slots per mode.
 */
public final class InventoryProfiles extends Module {
    private final ModeSetting slot = add(new ModeSetting("Layout", "Which layout slot the keys use", "1", "1", "2", "3"));
    private final KeySetting saveKey = add(new KeySetting("Save key", "Save the current layout (inventory open)", GLFW.GLFW_KEY_K));
    private final KeySetting restoreKey = add(new KeySetting("Restore key", "Restore the layout (inventory open)", GLFW.GLFW_KEY_L));
    private final NumberSetting delay = add(new NumberSetting("Delay (ticks)", "Ticks between swaps", 2, 1, 10, 1));

    private final String[][] layouts = new String[3][36];
    private boolean saveWas, restoreWas;
    private int restoring = -1, wait;

    public InventoryProfiles() {
        super("Inventory Profiles", "Save and restore your inventory layout", Category.UTILITY);
        note("Sends normal inventory clicks at a human pace; allowed on most servers.");
        for (String[] l : layouts) Arrays.fill(l, "");
    }

    private int idx() { return Integer.parseInt(slot.get()) - 1; }

    private boolean keyDown(int key) {
        return key >= 0 && com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow(), key);
    }

    @Override public void onTick() {
        if (mc.player == null) return;
        boolean inInv = mc.screen instanceof InventoryScreen;
        boolean s = inInv && keyDown(saveKey.get()), r = inInv && keyDown(restoreKey.get());
        if (s && !saveWas) saveLayout();
        if (r && !restoreWas) { restoring = 0; wait = 0; }
        saveWas = s; restoreWas = r;
        if (restoring >= 0) step(inInv);
    }

    private void saveLayout() {
        var inv = mc.player.getInventory();
        for (int i = 0; i < 36; i++) layouts[idx()][i] = Inventories.id(inv.getItem(i));
        NexusClient.get().notifications().push("Inventory Profiles", "Saved layout " + slot.get(), NexusClient.get().accent());
    }

    private void step(boolean inInv) {
        if (!inInv) { restoring = -1; return; }
        if (wait-- > 0) return;
        var inv = mc.player.getInventory();
        String[] l = layouts[idx()];
        while (restoring < 36) {
            int i = restoring;
            String want = l[i];
            if (!want.isEmpty() && !want.equals(Inventories.id(inv.getItem(i)))) {
                int from = -1;
                for (int j = 0; j < 36; j++) {
                    if (j == i) continue;
                    // take it from a slot that is not already correct
                    if (want.equals(Inventories.id(inv.getItem(j))) && !want.equals(l[j])) { from = j; break; }
                }
                if (from >= 0) {
                    if (i < 9) Inventories.swapWithHotbar(from, i);
                    else if (from < 9) Inventories.swapWithHotbar(i, from);
                    else Inventories.swap(from, i);
                    restoring++;
                    wait = delay.getInt();
                    return;
                }
            }
            restoring++;
        }
        restoring = -1;
        NexusClient.get().notifications().push("Inventory Profiles", "Restored layout " + slot.get(), NexusClient.get().accent());
    }

    @Override public JsonObject save() {
        JsonObject o = super.save();
        JsonArray all = new JsonArray();
        for (String[] l : layouts) { JsonArray a = new JsonArray(); for (String s : l) a.add(s); all.add(a); }
        o.add("layouts", all);
        return o;
    }

    @Override public void load(JsonObject o) {
        if (o != null && o.has("layouts")) {
            JsonArray all = o.getAsJsonArray("layouts");
            for (int k = 0; k < Math.min(3, all.size()); k++) {
                JsonArray a = all.get(k).getAsJsonArray();
                for (int i = 0; i < Math.min(36, a.size()); i++) layouts[k][i] = a.get(i).getAsString();
            }
        }
        super.load(o);
    }
}
