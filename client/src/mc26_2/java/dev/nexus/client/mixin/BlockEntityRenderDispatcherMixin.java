package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.EntityCulling;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 26.2: tryExtractRenderState gained an isGloballyRendered flag. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
    /** Returning null is what vanilla does for block entities without a renderer, so callers skip it. */
    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private void nexus$cull(BlockEntity be, float partialTick, ModelFeatureRenderer.CrumblingOverlay overlay, boolean globallyRendered, CallbackInfoReturnable<Object> cir) {
        if (!NexusClient.ready()) return;
        EntityCulling c = NexusClient.get().modules().get(EntityCulling.class);
        if (c.isEnabled() && c.cull(be)) cir.setReturnValue(null);
    }
}
