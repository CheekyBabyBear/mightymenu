package dev.nexus.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nexus.client.NexusClient;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 1.20.1: buttons are a nine-sliced blit from the widgets texture (no button sprites yet).
 * 1.21.1 and older (the sprite blit has no pipeline/colour arguments).
 * 1.21.10 and older: there is no renderDefaultSprite; renderWidget blits the button sprite itself,
 * so that blit is wrapped. Toggle: "Nexus buttons".
 */
@Mixin(AbstractButton.class)
public abstract class ButtonStyleMixin {
    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitNineSliced(Lnet/minecraft/resources/ResourceLocation;IIIIIIIIII)V"))
    private void nexus$sprite(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h, int border, int edge, int texW, int texH, int u, int v, Operation<Void> original) {
        if (!NexusClient.ready() || !NexusClient.get().settings().nexusButtons.get()) { original.call(g, texture, x, y, w, h, border, edge, texW, texH, u, v); return; }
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
    }
}
