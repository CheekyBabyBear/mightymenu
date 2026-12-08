package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.Zoom;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 1.21.1 and older: GameRenderer#getFov returns a double. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double nexus$zoom(double fov) {
        if (!NexusClient.ready()) return fov;
        return NexusClient.get().modules().get(Zoom.class).modifyFov((float) fov);
    }
}
