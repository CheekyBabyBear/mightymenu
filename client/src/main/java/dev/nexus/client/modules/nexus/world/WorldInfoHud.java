package dev.nexus.client.modules.nexus.world;

import dev.nexus.client.module.Category;
import dev.nexus.client.module.hud.HudModule;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.util.Render;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.LightLayer;

import java.util.ArrayList;
import java.util.List;

/** Biome, light, chunk, day and dimension at a glance (the useful bits of F3). */
public final class WorldInfoHud extends HudModule {
    private final BoolSetting biome = add(new BoolSetting("Biome", "Current biome", true));
    private final BoolSetting light = add(new BoolSetting("Light", "Block and sky light at your feet", true));
    private final BoolSetting chunk = add(new BoolSetting("Chunk", "Chunk and in-chunk position", true));
    private final BoolSetting day = add(new BoolSetting("Day", "World day and time", true));
    private final BoolSetting dimension = add(new BoolSetting("Dimension", "Dimension id", false));

    public WorldInfoHud() { super("World Info", "Biome, light level, chunk and day", Category.WORLD, false, 0.02, 0.62); }

    @Override
    protected void draw(GuiGraphics g, float tickDelta, boolean editor) {
        List<String> lines = new ArrayList<>();
        if (mc.player == null || mc.level == null) {
            lines.add("Biome: plains"); lines.add("Light: 15 (sky 15)"); lines.add("Chunk: 0, 0");
        } else {
            var pos = mc.player.blockPosition();
            if (biome.get()) lines.add("Biome: " + mc.level.getBiome(pos).unwrapKey().map(k -> k.identifier().getPath().replace('_', ' ')).orElse("?"));
            if (light.get()) lines.add("Light: " + mc.level.getBrightness(LightLayer.BLOCK, pos) + " (sky " + mc.level.getBrightness(LightLayer.SKY, pos) + ")");
            if (chunk.get()) lines.add("Chunk: " + (pos.getX() >> 4) + ", " + (pos.getZ() >> 4) + "  [" + (pos.getX() & 15) + " " + (pos.getZ() & 15) + "]");
            if (day.get()) {
                long t = mc.level.getDayTime();
                lines.add(String.format(java.util.Locale.ROOT, "Day %d  %02d:%02d", t / 24000, (int) ((t / 1000 + 6) % 24), (int) (t % 1000 * 60 / 1000)));
            }
            if (dimension.get()) lines.add("Dim: " + mc.level.dimension().identifier().getPath());
        }
        int w = 0, y = 0;
        for (String l : lines) { Render.text(g, l, 0, y, 0xFFE8ECF4); w = Math.max(w, Render.width(l)); y += 10; }
        width = Math.max(40, w); height = Math.max(10, y - 1);
    }
}
