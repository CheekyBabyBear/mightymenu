package com.example.client.modules;

import com.example.client.Module;
import com.example.client.Module.Category;
import com.example.client.Setting;
import net.minecraft.client.option.CloudRenderMode;

/** Turns down heavy video settings to get more FPS, and puts them back when you turn it off. */
public class FPSBooster extends Module {
    private final Setting.Num view        = add(new Setting.Num("Render distance", 8, 2, 16, 1));
    private final Setting.Num sim         = add(new Setting.Num("Simulation distance", 6, 5, 12, 1));
    private final Setting.Bool clouds     = add(new Setting.Bool("Clouds off", true));
    private final Setting.Bool shadows    = add(new Setting.Bool("Entity shadows off", true));
    private final Setting.Bool lowDetail  = add(new Setting.Bool("Less detail far away", true));

    private int oldView, oldSim, oldBlend;
    private double oldEntityDist;
    private boolean oldShadows;
    private CloudRenderMode oldClouds;
    private int timer = 0;

    public FPSBooster() { super("FPSBooster", Category.CLIENT); }

    @Override public void onEnable() {
        oldView = mc.options.getViewDistance().getValue();
        oldSim = mc.options.getSimulationDistance().getValue();
        oldBlend = mc.options.getBiomeBlendRadius().getValue();
        oldEntityDist = mc.options.getEntityDistanceScaling().getValue();
        oldShadows = mc.options.getEntityShadows().getValue();
        oldClouds = mc.options.getCloudRenderMode().getValue();
        apply();
    }

    @Override public void onTick() {
        if (timer-- <= 0) { timer = 20; apply(); } // picks up slider changes
    }

    private void apply() {
        mc.options.getViewDistance().setValue((int) view.value);
        mc.options.getSimulationDistance().setValue((int) sim.value);
        if (clouds.value) mc.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        mc.options.getEntityShadows().setValue(!shadows.value);
        if (lowDetail.value) {
            mc.options.getBiomeBlendRadius().setValue(0);
            mc.options.getEntityDistanceScaling().setValue(0.5);
        }
    }

    @Override public void onDisable() {
        mc.options.getViewDistance().setValue(oldView);
        mc.options.getSimulationDistance().setValue(oldSim);
        mc.options.getBiomeBlendRadius().setValue(oldBlend);
        mc.options.getEntityDistanceScaling().setValue(oldEntityDist);
        mc.options.getEntityShadows().setValue(oldShadows);
        mc.options.getCloudRenderMode().setValue(oldClouds);
    }
}
