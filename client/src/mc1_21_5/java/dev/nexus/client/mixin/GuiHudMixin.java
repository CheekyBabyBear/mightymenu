package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.nexus.client.compat.Hud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;

/** 1.21.5 and older: wraps the vanilla crosshair and scoreboard so Custom Crosshair/Scoreboard can replace them. */
@Mixin(Gui.class)
public abstract class GuiHudMixin {
    @WrapMethod(method = "renderCrosshair")
    private void nexus$crosshair(GuiGraphics g, DeltaTracker delta, Operation<Void> original) {
        Hud.crosshair.render(g, delta.getGameTimeDeltaPartialTick(true), () -> original.call(g, delta));
    }

    @WrapMethod(method = "renderScoreboardSidebar")
    private void nexus$scoreboard(GuiGraphics g, DeltaTracker delta, Operation<Void> original) {
        Hud.scoreboard.render(g, delta.getGameTimeDeltaPartialTick(true), () -> original.call(g, delta));
    }
}
