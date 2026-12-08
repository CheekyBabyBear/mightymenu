package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.EntityCulling;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
    /** Returning null is what vanilla does for block entities without a renderer, so callers skip it. */
    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    // Only the block entity is taken (@Local): the parameter list differs between versions.
    private void nexus$cull(CallbackInfoReturnable<Object> cir, @Local(argsOnly = true) BlockEntity be) {
        if (!NexusClient.ready()) return;
        EntityCulling c = NexusClient.get().modules().get(EntityCulling.class);
        if (c.isEnabled() && c.cull(be)) cir.setReturnValue(null);
    }
}
