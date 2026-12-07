package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.Freelook;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
public abstract class CameraMixin {
    /**
     * Freelook: Camera#setup reads the entity's view angles; substitute the free-look angles so
     * the camera (and the third-person orbit computed from it) turns while the player does not.
     */
    @ModifyExpressionValue(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
    private float nexus$freelookYaw(float original) {
        Freelook f = freelook();
        return f != null ? f.yaw() : original;
    }

    @ModifyExpressionValue(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
    private float nexus$freelookPitch(float original) {
        Freelook f = freelook();
        return f != null ? f.pitch() : original;
    }

    private static Freelook freelook() {
        if (!NexusClient.ready()) return null;
        Freelook f = NexusClient.get().modules().get(Freelook.class);
        return f.active() ? f : null;
    }
}
