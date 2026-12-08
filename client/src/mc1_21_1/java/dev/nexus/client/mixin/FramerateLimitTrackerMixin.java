package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.Optimizer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 1.21.1 and older: no FramerateLimitTracker; Minecraft#getFramerateLimit picks the limit. */
@Mixin(Minecraft.class)
public abstract class FramerateLimitTrackerMixin {
    @ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"))
    private int nexus$throttle(int limit) {
        if (!NexusClient.ready()) return limit;
        Optimizer o = NexusClient.get().modules().get(Optimizer.class);
        return o.shouldThrottle() ? Math.min(limit, o.throttleFps()) : limit;
    }
}
