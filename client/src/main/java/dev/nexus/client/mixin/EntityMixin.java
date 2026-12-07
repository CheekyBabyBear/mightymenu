package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.nexus.PlayerEsp;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @ModifyReturnValue(method = "getTeamColor", at = @At("RETURN"))
    private int nexus$espColor(int original) {
        if (!NexusClient.ready()) return original;
        PlayerEsp esp = NexusClient.get().modules().get(PlayerEsp.class);
        Entity self = (Entity) (Object) this;
        if (esp.isEnabled() && esp.shouldGlow(self) && !self.isCurrentlyGlowing()) return esp.colorFor(self) & 0xFFFFFF;
        return original;
    }
}
