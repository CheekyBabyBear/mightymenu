package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.nexus.render.Freecam;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.1 and older: movement keys are boolean fields on Input. While Freecam is on the player stands still. */
@Mixin(KeyboardInput.class)
public abstract class FreecamInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void nexus$freecam(CallbackInfo ci) {
        if (NexusClient.ready() && NexusClient.get().modules().get(Freecam.class).active()) {
            this.up = this.down = this.left = this.right = this.jumping = this.shiftKeyDown = false;
            this.leftImpulse = 0; this.forwardImpulse = 0;
        }
    }
}
