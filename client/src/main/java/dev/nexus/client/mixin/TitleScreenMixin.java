package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.gui.TitleOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void nexus$background(GuiGraphics g, int mx, int my, float delta, CallbackInfo ci) {
        if (NexusClient.ready() && NexusClient.get().settings().customMenu.get()) {
            TitleOverlay.background(g, ((TitleScreen) (Object) this).width, ((TitleScreen) (Object) this).height);
            ci.cancel();
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void nexus$overlay(GuiGraphics g, int mx, int my, float delta, CallbackInfo ci) {
        if (NexusClient.ready()) TitleOverlay.badge(g, ((TitleScreen) (Object) this).width);
    }
}
