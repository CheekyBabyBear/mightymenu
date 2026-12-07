package dev.nexus.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Accessor("rightClickDelay") int nexus$getRightClickDelay();
    @Accessor("rightClickDelay") void nexus$setRightClickDelay(int v);
}
