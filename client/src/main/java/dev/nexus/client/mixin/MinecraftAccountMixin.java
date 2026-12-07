package dev.nexus.client.mixin;

import com.mojang.authlib.GameProfile;
import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies an offline account chosen in the in-game account switcher. */
@Mixin(Minecraft.class)
public abstract class MinecraftAccountMixin {
    @Inject(method = "getUser", at = @At("HEAD"), cancellable = true)
    private void nexus$user(CallbackInfoReturnable<User> cir) {
        if (NexusClient.ready() && NexusClient.get().accounts().overrideUser() != null) cir.setReturnValue(NexusClient.get().accounts().overrideUser());
    }

    @Inject(method = "getGameProfile", at = @At("HEAD"), cancellable = true)
    private void nexus$profile(CallbackInfoReturnable<GameProfile> cir) {
        if (NexusClient.ready() && NexusClient.get().accounts().overrideProfile() != null) cir.setReturnValue(NexusClient.get().accounts().overrideProfile());
    }
}
