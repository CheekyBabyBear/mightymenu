package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.nexus.movement.NoSlow;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 1.21.10 and older have no isSlowDueToUsingItem: the item-use slowdown and the sprint checks read
 * isUsingItem() directly, so No Slow makes those reads return false.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @ModifyExpressionValue(method = {"modifyInput", "aiStep", "canStartSprinting"}, require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean nexus$noSlow(boolean using) {
        if (using && NexusClient.ready() && NexusClient.get().modules().get(NoSlow.class).isEnabled()) return false;
        return using;
    }
}
