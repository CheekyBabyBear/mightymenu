package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.gui.Snowfall;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla panorama and the dirt/list textures behind menus (Singleplayer,
 * Multiplayer, Options, ...) with the Nexus winter night sky. Toggle: "Winter menu backgrounds".
 */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {
    private static boolean nexus$on() {
        return NexusClient.ready() && NexusClient.get().settings().winterBackgrounds.get();
    }

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void nexus$panorama(GuiGraphics g, float delta, CallbackInfo ci) {
        if (!nexus$on()) return;
        Screen self = (Screen) (Object) this;
        Snowfall.winterBackground(g, self.width, self.height);
        ci.cancel();
    }

    @Inject(method = "renderBlurredBackground", at = @At("HEAD"), cancellable = true)
    private void nexus$blur(CallbackInfo ci) { // no parameters: renderBlurredBackground took a float before 1.21.2
        if (nexus$on() && net.minecraft.client.Minecraft.getInstance().level == null) ci.cancel();
    }

    @Inject(method = "renderMenuBackground(Lnet/minecraft/client/gui/GuiGraphics;IIII)V", at = @At("HEAD"), cancellable = true)
    private void nexus$listBackground(GuiGraphics g, int x, int y, int w, int h, CallbackInfo ci) {
        if (!nexus$on()) return;
        g.fillGradient(x, y, x + w, y + h, 0x70081220, 0x900A1626);
        ci.cancel();
    }
}
