package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.nexus.PlayerEsp;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
    private boolean nexus$esp(boolean original, Entity entity) {
        if (original || !NexusClient.ready()) return original;
        PlayerEsp esp = NexusClient.get().modules().get(PlayerEsp.class);
        return esp.isEnabled() && esp.shouldGlow(entity);
    }
}
