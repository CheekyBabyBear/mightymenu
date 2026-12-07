package dev.nexus.client.modules.nexus;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.ColorSetting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Entity ESP using the vanilla glowing outline (visible through walls).
 * Colours come from EntityMixin#getTeamColor.
 */
public final class PlayerEsp extends Module {
    public final BoolSetting players = add(new BoolSetting("Players", "Outline players", true));
    public final BoolSetting hostiles = add(new BoolSetting("Mobs", "Outline monsters", false));
    public final BoolSetting animals = add(new BoolSetting("Animals", "Outline animals", false));
    public final BoolSetting items = add(new BoolSetting("Items", "Outline dropped items", false));
    public final ColorSetting playerColor = add(new ColorSetting("Player color", "Outline colour for players", 0xFFB45CFF));
    public final ColorSetting friendColor = add(new ColorSetting("Friend color", "Outline colour for friends", 0xFF4CFFB0));
    public final ColorSetting mobColor = add(new ColorSetting("Mob color", "Outline colour for mobs", 0xFFFF5470));
    public final ColorSetting animalColor = add(new ColorSetting("Animal color", "Outline colour for animals", 0xFF5EC8FF));
    public final ColorSetting itemColor = add(new ColorSetting("Item color", "Outline colour for items", 0xFFFFD166));

    public PlayerEsp() { super("ESP", "Outline entities through walls", Category.RENDER, true); }

    public boolean shouldGlow(Entity e) {
        if (!isEnabled() || e == mc.player) return false;
        if (e instanceof Player) return players.get();
        if (e instanceof Animal) return animals.get();
        if (e instanceof Mob) return hostiles.get();
        if (e instanceof ItemEntity) return items.get();
        return false;
    }

    public int colorFor(Entity e) {
        if (e instanceof Player p) return NexusClient.get().friends().isFriend(p.getGameProfile().name()) ? friendColor.get() : playerColor.get();
        if (e instanceof Animal) return animalColor.get();
        if (e instanceof Mob) return mobColor.get();
        return itemColor.get();
    }
}
