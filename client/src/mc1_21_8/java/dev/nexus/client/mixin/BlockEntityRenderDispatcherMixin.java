package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.EntityCulling;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.8 and older draw block entities directly in render(...); skipping it culls the block entity. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void nexus$cull(CallbackInfo ci, @Local(argsOnly = true) BlockEntity be) {
        if (!NexusClient.ready()) return;
        EntityCulling c = NexusClient.get().modules().get(EntityCulling.class);
        if (c.isEnabled() && c.cull(be)) ci.cancel();
    }
}
