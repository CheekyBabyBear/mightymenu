package dev.nexus.client.modules.nexus.player;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;

/** Lowers the vanilla 4-tick right-click delay (MinecraftAccessor). */
public final class FastPlace extends Module {
    private final NumberSetting delay = add(new NumberSetting("Delay", "Ticks between placements (vanilla 4)", 0, 0, 3, 1));

    public FastPlace() { super("Fast Place", "Place blocks faster", Category.PLAYER, true); }

    @Override public void onTick() {
        var acc = (dev.nexus.client.mixin.MinecraftAccessor) mc;
        if (acc.nexus$getRightClickDelay() > delay.getInt()) acc.nexus$setRightClickDelay(delay.getInt());
    }
}
