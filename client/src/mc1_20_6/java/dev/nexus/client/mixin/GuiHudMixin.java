package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.nexus.client.compat.Hud;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;

/** 1.20.6 and older: the vanilla crosshair and scoreboard take the partial tick as a float. */
@Mixin(Gui.class)
public abstract class GuiHudMixin {
    @WrapMethod(method = "renderCrosshair")
    private void nexus$crosshair(GuiGraphics g, float partialTick, Operation<Void> original) {
        Hud.crosshair.render(g, partialTick, () -> original.call(g, partialTick));
    }

    @WrapMethod(method = "renderScoreboardSidebar")
    private void nexus$scoreboard(GuiGraphics g, float partialTick, Operation<Void> original) {
        Hud.scoreboard.render(g, partialTick, () -> original.call(g, partialTick));
    }
}
