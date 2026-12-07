package dev.nexus.client.mixin;

import dev.nexus.client.NexusClient;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws vanilla buttons as rounded frosted pills in the edition's accent. Toggle: "Nexus buttons". */
@Mixin(AbstractButton.class)
public abstract class ButtonStyleMixin {
    @Inject(method = "renderDefaultSprite", at = @At("HEAD"), cancellable = true)
    private void nexus$sprite(GuiGraphics g, CallbackInfo ci) {
        if (!NexusClient.ready() || !NexusClient.get().settings().nexusButtons.get()) return;
        AbstractButton b = (AbstractButton) (Object) this;
        int x1 = b.getX(), y1 = b.getY(), x2 = x1 + b.getWidth(), y2 = y1 + b.getHeight();
        int accent = NexusClient.get().accent();
        int r = Math.min(6, b.getHeight() / 2);
        if (!b.active) {
            Render.roundRect(g, x1, y1, x2, y2, r, 0x50202630);
        } else if (b.isHoveredOrFocused()) {
            Render.roundRect(g, x1 - 1, y1 - 1, x2 + 1, y2 + 1, r + 1, Render.withAlpha(accent, 0x70));
            Render.roundRect(g, x1, y1, x2, y2, r, Render.lerpColor(0xE0142030, accent, 0.55f));
        } else {
            Render.roundRect(g, x1, y1, x2, y2, r, 0xC0101A2A);
            g.fill(x1 + r, y1, x2 - r, y1 + 1, 0x40FFFFFF); // frosted top edge
        }
        ci.cancel();
    }
}
