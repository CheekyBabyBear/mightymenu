package dev.nexus.client.modules.normal;


import dev.nexus.client.compat.Client;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;
import dev.nexus.client.util.Render;

/**
 * Hold-to-zoom. The module being enabled means "zoom is available"; the zoom key
 * (default C, set in Controls) does the zooming. Scroll while zooming to adjust.
 */
public final class Zoom extends Module {
    public final NumberSetting factor = add(new NumberSetting("Factor", "How far to zoom", 4, 1.5, 50, 0.5));
    public final BoolSetting smooth = add(new BoolSetting("Smooth", "Animate zooming", true));
    public final BoolSetting cinematic = add(new BoolSetting("Cinematic camera", "Smooth mouse while zoomed", true));
    private float current = 1f;
    private double scrollFactor = 1;
    private boolean wasZooming, savedCinematic;

    public Zoom() { super("Zoom", "Hold the zoom key to zoom in", Category.VISUAL); }

    public boolean zooming() { return isEnabled() && dev.nexus.client.NexusClient.get().zoomKey().isDown() && Client.screen() == null; }

    public void onScroll(double amount) {
        scrollFactor = Math.max(0.2, Math.min(5, scrollFactor * (amount > 0 ? 1.15 : 1 / 1.15)));
    }

    /** Called from GameRendererMixin with the vanilla FOV. */
    public float modifyFov(float fov) {
        boolean z = zooming();
        if (z != wasZooming) {
            if (z) { savedCinematic = mc.options.smoothCamera; if (cinematic.get()) mc.options.smoothCamera = true; scrollFactor = 1; }
            else mc.options.smoothCamera = savedCinematic;
            wasZooming = z;
        }
        float target = z ? (float) (factor.get() * scrollFactor) : 1f;
        current = smooth.get() ? Render.approach(current, target, 0.2f) : target;
        if (Math.abs(current - 1f) < 0.01f) current = 1f;
        return fov / current;
    }

    @Override protected void onDisable() { if (wasZooming) { mc.options.smoothCamera = savedCinematic; wasZooming = false; } current = 1f; }
}
