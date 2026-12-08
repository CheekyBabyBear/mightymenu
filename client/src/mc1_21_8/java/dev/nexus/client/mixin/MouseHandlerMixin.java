package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.compat.Client;
import dev.nexus.client.modules.normal.Zoom;
import dev.nexus.client.util.ClickTracker;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.8 and older: mouse buttons arrive in onPress(window, button, action, mods). */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onPress", at = @At("HEAD"))
    private void nexus$countClicks(long window, int button, int action, int mods, CallbackInfo ci) {
        dev.nexus.client.performance.InputActivity.touch();
        if (action == 1 && Client.screen() == null) ClickTracker.click(button);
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
    private void nexus$activity(CallbackInfo ci) {
        dev.nexus.client.performance.InputActivity.touch();
    }
}
