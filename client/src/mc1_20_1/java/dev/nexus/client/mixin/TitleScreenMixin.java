package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nexus.client.NexusClient;
import dev.nexus.client.gui.TitleOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.20.1: the title screen draws its panorama inside render (there is no renderBackground override yet). */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    private static boolean nexus$custom() { return NexusClient.ready() && NexusClient.get().settings().customMenu.get(); }

    @Inject(method = "render", at = @At("HEAD"))
    private void nexus$background(GuiGraphics g, int mx, int my, float delta, CallbackInfo ci) {
        if (nexus$custom()) TitleOverlay.background(g, ((TitleScreen) (Object) this).width, ((TitleScreen) (Object) this).height);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/PanoramaRenderer;render(FF)V"))
    private void nexus$panorama(PanoramaRenderer panorama, float delta, float alpha, Operation<Void> original) {
        if (!nexus$custom()) original.call(panorama, delta, alpha);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void nexus$overlay(GuiGraphics g, int mx, int my, float delta, CallbackInfo ci) {
        if (NexusClient.ready()) TitleOverlay.badge(g, ((TitleScreen) (Object) this).width);
    }
}
