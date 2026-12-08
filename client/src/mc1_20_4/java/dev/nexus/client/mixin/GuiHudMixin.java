package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.nexus.client.compat.Hud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;

/** 1.20.4 and older: renderCrosshair has no tick argument and the sidebar is displayScoreboardSidebar. */
@Mixin(Gui.class)
public abstract class GuiHudMixin {
    @WrapMethod(method = "renderCrosshair")
    private void nexus$crosshair(GuiGraphics g, Operation<Void> original) {
        Hud.crosshair.render(g, Minecraft.getInstance().getFrameTime(), () -> original.call(g));
    }

    @WrapMethod(method = "displayScoreboardSidebar")
    private void nexus$scoreboard(GuiGraphics g, Objective objective, Operation<Void> original) {
        Hud.scoreboard.render(g, Minecraft.getInstance().getFrameTime(), () -> original.call(g, objective));
    }
}
