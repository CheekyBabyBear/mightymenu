package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 26.2: GameRenderer#getFov moved to Camera#calculateFov (the class name is kept for the mixin list). */
@Mixin(Camera.class)
public abstract class GameRendererMixin {
    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float nexus$zoom(float fov, float partialTicks) {
        if (!NexusClient.ready()) return fov;
        return NexusClient.get().modules().get(Zoom.class).modifyFov(fov);
    }
}
