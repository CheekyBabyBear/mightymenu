package dev.nexus.client.compat;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;

/** Adapter: GPU name, vendor and graphics API, or null while the device is not up yet. */
public final class Gpu {
    private Gpu() {}

    public static String[] info() {
        GpuDevice d = RenderSystem.tryGetDevice();
        if (d == null) return null;
        return new String[] {d.getRenderer(), d.getVendor(), d.getBackendName() + " " + d.getVersion()};
    }
}
