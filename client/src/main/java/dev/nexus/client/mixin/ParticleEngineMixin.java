package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.ParticleLimiter;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void nexus$limit(Particle particle, CallbackInfo ci) {
        if (!NexusClient.ready()) return;
        ParticleLimiter p = NexusClient.get().modules().get(ParticleLimiter.class);
        if (p.isEnabled() && p.drop()) ci.cancel();
    }
}
