package dev.nexus.client.compat;

import com.mojang.blaze3d.platform.GlUtil;

/** 1.21.4 and older: no GpuDevice; the OpenGL strings come from GlUtil. */
public final class Gpu {
    private Gpu() {}

    public static String[] info() {
        String renderer = GlUtil.getRenderer();
        if (renderer == null) return null;
        return new String[] {renderer, GlUtil.getVendor(), "OpenGL " + GlUtil.getOpenGLVersion()};
    }
}
