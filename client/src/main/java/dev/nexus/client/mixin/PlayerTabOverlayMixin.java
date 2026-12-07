package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.modules.normal.BetterTabList;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
    @Inject(method = "renderPingIcon", at = @At("HEAD"), cancellable = true)
    private void nexus$numericPing(GuiGraphics g, int width, int x, int y, PlayerInfo info, CallbackInfo ci) {
        if (!NexusClient.ready()) return;
        BetterTabList t = NexusClient.get().modules().get(BetterTabList.class);
        if (t.isEnabled() && t.drawPing(g, width, x, y, info)) ci.cancel();
    }
}
