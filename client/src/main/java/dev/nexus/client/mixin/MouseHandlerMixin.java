package dev.nexus.client.mixin;


import dev.nexus.client.compat.Client;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.Zoom;
import dev.nexus.client.util.ClickTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void nexus$countClicks(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        dev.nexus.client.performance.InputActivity.touch();
        if (action == 1 && Client.screen() == null) ClickTracker.click(info.button());
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void nexus$zoomScroll(long window, double h, double v, CallbackInfo ci) {
        if (!NexusClient.ready()) return;
        Zoom zoom = NexusClient.get().modules().get(Zoom.class);
        if (zoom.zooming() && v != 0) {
            zoom.onScroll(v);
            ci.cancel();
        }
    }

    @Inject(method = "onMove", at = @At("HEAD"))
    private void nexus$activity(CallbackInfo ci) { // no parameters: onMove gained two in 26.3
        dev.nexus.client.performance.InputActivity.touch();
    }
}
