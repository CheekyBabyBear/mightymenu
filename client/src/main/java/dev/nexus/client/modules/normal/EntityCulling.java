package dev.nexus.client.modules.normal;


import dev.nexus.client.compat.Client;
import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Distance-based render culling (inspired by Entity Culling / More Culling): entities and block
 * entities beyond a per-type distance are not rendered at all. Players, bosses, your vehicle and
 * glowing entities are never culled. Only affects drawing, never the simulation.
 * Distances are scaled by {@link AdaptiveQuality} when that module is active.
 */
public final class EntityCulling extends Module {
    private final NumberSetting items = add(new NumberSetting("Dropped items", "Max distance for dropped items and XP orbs", 32, 8, 128, 4));
    private final NumberSetting decorations = add(new NumberSetting("Decorations", "Armor stands, item frames and paintings", 40, 8, 128, 4));
    private final NumberSetting mobs = add(new NumberSetting("Mobs", "Other living entities", 96, 16, 256, 8));
    private final NumberSetting blockEntities = add(new NumberSetting("Block entities", "Chests, signs, banners, heads...", 48, 8, 128, 4));
    private final BoolSetting keepNamed = add(new BoolSetting("Keep named", "Never cull entities with a custom name", true));

    private long culled, culledBe;
    private long lastReset;
    private long shownCulled, shownCulledBe;

    public EntityCulling() { super("Entity Culling", "Skip drawing far-away entities and block entities", Category.PERFORMANCE); }

    private double scale() {
        AdaptiveQuality aq = NexusClient.get().modules().get(AdaptiveQuality.class);
        return aq.isEnabled() ? aq.cullScale() : 1.0;
    }

    /** True when the entity should NOT be rendered. */
    public boolean cull(Entity e) {
        if (e == mc.getCameraEntity() || e instanceof Player || e instanceof EnderDragon || e instanceof WitherBoss || e.isCurrentlyGlowing()) return false;
        if (mc.player != null && (e == mc.player.getVehicle() || e.hasPassenger(mc.player))) return false;
        if (keepNamed.get() && e.hasCustomName()) return false;
        double max;
        if (e instanceof ItemEntity || e instanceof ExperienceOrb) max = items.get();
        else if (e instanceof ArmorStand || e instanceof HangingEntity) max = decorations.get();
        else max = mobs.get();
        max *= scale();
        var cam = Client.camera().position();
        boolean c = e.distanceToSqr(cam) > max * max;
        if (c) culled++;
        return c;
    }

    public boolean cull(BlockEntity be) {
        var cam = Client.camera().position();
        double max = blockEntities.get() * scale();
        boolean c = be.getBlockPos().getCenter().distanceToSqr(cam) > max * max;
        if (c) culledBe++;
        return c;
    }

    @Override public void onTick() {
        long now = System.currentTimeMillis();
        if (now - lastReset >= 1000) {
            // per-frame counts summed over a second -> show average per frame
            int fps = Math.max(1, mc.getFps());
            shownCulled = culled / fps; shownCulledBe = culledBe / fps;
            culled = culledBe = 0; lastReset = now;
        }
    }

    @Override public String info() { return shownCulled + shownCulledBe + " culled"; }
    public long culledEntities() { return shownCulled; }
    public long culledBlockEntities() { return shownCulledBe; }
}
