package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.Fullbright;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 26.2: LightTexture became Lightmap; the gamma option is read in LightmapRenderStateExtractor#extract. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightTextureMixin {
    /** The second OptionInstance#get in extract reads the gamma option (the first is hideLightningFlash). */
    @ModifyExpressionValue(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;", ordinal = 1))
    private Object nexus$fullbright(Object gamma) {
        if (NexusClient.ready() && NexusClient.get().modules().get(Fullbright.class).gammaActive()) return 16.0D;
        return gamma;
    }
}
