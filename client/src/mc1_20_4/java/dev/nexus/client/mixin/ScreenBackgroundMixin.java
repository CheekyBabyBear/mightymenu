package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.gui.Snowfall;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.20.4 and older: menus outside a world draw a dirt background (no panorama or blur behind
 * them yet); the Nexus winter sky replaces it. Toggle: "Winter menu backgrounds".
 * Scrolling lists keep their own vanilla background on these versions.
 */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {
    @Inject(method = "renderDirtBackground", at = @At("HEAD"), cancellable = true)
    private void nexus$dirt(GuiGraphics g, CallbackInfo ci) {
        if (!NexusClient.ready() || !NexusClient.get().settings().winterBackgrounds.get()) return;
        Screen self = (Screen) (Object) this;
        Snowfall.winterBackground(g, self.width, self.height);
        ci.cancel();
    }
}
