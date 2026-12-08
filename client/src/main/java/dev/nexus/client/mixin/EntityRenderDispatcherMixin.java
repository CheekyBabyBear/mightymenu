package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.EntityCulling;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    // Only the entity argument is taken (@Local): shouldRender gained a partialTicks parameter in 26.3.
    private void nexus$cull(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) Entity entity) {
        if (!NexusClient.ready()) return;
        EntityCulling c = NexusClient.get().modules().get(EntityCulling.class);
        if (c.isEnabled() && c.cull(entity)) cir.setReturnValue(false);
    }
}
