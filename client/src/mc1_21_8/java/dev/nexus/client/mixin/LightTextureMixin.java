package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.Fullbright;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightTexture.class)
public abstract class LightTextureMixin {
    /** 1.21.8 and older: the second OptionInstance#get in updateLightTexture reads the gamma option. */
    @ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;", ordinal = 1))
    private Object nexus$fullbright(Object gamma) {
        if (NexusClient.ready() && NexusClient.get().modules().get(Fullbright.class).gammaActive()) return 16.0D;
        return gamma;
    }
}
