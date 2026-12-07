package dev.nexus.client.mixin;

import dev.nexus.client.performance.PerfMonitor;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftFrameMixin {
    /** runTick(boolean) renders exactly one frame per call. */
    @Inject(method = "runTick", at = @At("TAIL"))
    private void nexus$frame(boolean advanceGameTime, CallbackInfo ci) {
        PerfMonitor.onFrame();
    }
}
