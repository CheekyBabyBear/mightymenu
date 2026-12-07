package dev.nexus.client.modules.normal;

import dev.nexus.client.module.setting.BoolSetting;

public final class CoordinatesHud extends TextHud {
    private final BoolSetting direction = add(new BoolSetting("Direction", "Show facing direction", true));
    private final BoolSetting nether = add(new BoolSetting("Nether coords", "Show converted Overworld/Nether coordinates", false));

    public CoordinatesHud() { super("Coordinates", "Shows your position", 0.005, 0.08); }

    @Override protected String text(boolean editor) {
        if (mc.player == null) return "XYZ 0 64 0";
        var p = mc.player;
        String s = String.format("XYZ %d %d %d", p.getBlockX(), p.getBlockY(), p.getBlockZ());
        if (direction.get()) s += " " + p.getDirection().getName().toUpperCase(java.util.Locale.ROOT).charAt(0);
        if (nether.get() && mc.level != null) {
            boolean inNether = mc.level.dimension() == net.minecraft.world.level.Level.NETHER;
            double f = inNether ? 8 : 0.125;
            s += String.format(" (%d %d)", (int) Math.floor(p.getX() * f), (int) Math.floor(p.getZ() * f));
        }
        return s;
    }
}
