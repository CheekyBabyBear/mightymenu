package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 1.21.5 and older: Screen#render draws the background itself, so a Nexus screen that calls
 * super.render after drawing would paint the background over its own content. Nexus screens draw
 * their background first instead (see versions/1.21.5.renames), so the call in Screen#render is
 * skipped for them.
 */
@Mixin(Screen.class)
public abstract class ScreenRenderOrderMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private void nexus$background(Screen self, GuiGraphics g, int mx, int my, float delta, Operation<Void> original) {
        if (self.getClass().getName().startsWith("dev.nexus.client.gui.")) return;
        original.call(self, g, mx, my, delta);
    }
}
