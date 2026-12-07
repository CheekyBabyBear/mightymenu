package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.nexus.render.Freecam;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class FreecamInputMixin extends ClientInput {
    /** While Freecam is on, movement keys fly the camera and the player stands still. */
    @Inject(method = "tick", at = @At("TAIL"))
    private void nexus$freecam(CallbackInfo ci) {
        if (NexusClient.ready() && NexusClient.get().modules().get(Freecam.class).active()) {
            this.keyPresses = Input.EMPTY;
            this.moveVector = Vec2.ZERO;
        }
    }
}
