package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.Freelook;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityTurnMixin {
    /** While Freelook is held, mouse movement turns the camera instead of the player. */
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void nexus$freelook(double dx, double dy, CallbackInfo ci) {
        if (!NexusClient.ready() || (Object) this != Minecraft.getInstance().player) return;
        var fc = NexusClient.get().modules().get(dev.nexus.client.modules.nexus.render.Freecam.class);
        if (fc.active()) { fc.turn(dx, dy); ci.cancel(); return; }
        Freelook f = NexusClient.get().modules().get(Freelook.class);
        if (f.active()) {
            f.turn(dx, dy);
            ci.cancel();
        }
    }
}
