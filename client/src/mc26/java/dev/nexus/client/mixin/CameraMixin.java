package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.Freelook;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nexus.client.modules.nexus.render.Freecam;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** 26.2: Camera#setup was split; the entity alignment now happens in alignWithEntity(float). */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(Vec3 pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    /** Freecam: replace the camera position and angles after vanilla set them up. */
    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void nexus$freecam(float partial, CallbackInfo ci) {
        if (!NexusClient.ready()) return;
        Freecam f = NexusClient.get().modules().get(Freecam.class);
        if (!f.active()) return;
        this.detached = true;
        setRotation(f.yaw(), f.pitch());
        setPosition(f.position(partial));
    }

    /**
     * Freelook: Camera#alignWithEntity (26.2) reads the entity's view angles; substitute the free-look angles so
     * the camera (and the third-person orbit computed from it) turns while the player does not.
     */
    @ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
    private float nexus$freelookYaw(float original) {
        Freelook f = freelook();
        return f != null ? f.yaw() : original;
    }

    @ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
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
