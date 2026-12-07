package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private float nexus$zoom(float fov, Camera camera, float partialTick, boolean useFovSetting) {
        if (!NexusClient.ready()) return fov;
        return NexusClient.get().modules().get(Zoom.class).modifyFov(fov);
    }
}
