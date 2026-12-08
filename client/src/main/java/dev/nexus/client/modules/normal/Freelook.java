package dev.nexus.client.modules.normal;


import dev.nexus.client.compat.Input;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.KeySetting;
import dev.nexus.client.module.setting.ModeSetting;
import dev.nexus.client.util.Keys;
import net.minecraft.client.CameraType;
import net.minecraft.util.Mth;

/**
 * Hold the look key to rotate the camera around your player without changing where you face
 * or walk. Mouse movement goes to the camera (EntityMixin cancels the player turn, CameraMixin
 * applies the free angles). On release the camera snaps back.
 */
public final class Freelook extends Module {
    public final KeySetting lookKey = add(new KeySetting("Look key", "Hold to look around", Input.KEY_LEFT_ALT));
    private final ModeSetting perspective = add(new ModeSetting("Perspective", "Camera while free-looking", "Third person", "Third person", "First person"));
    private final BoolSetting invertPitch = add(new BoolSetting("Invert pitch", "Invert vertical mouse while free-looking", false));

    private boolean active;
    private float yaw, pitch;
    private CameraType savedType;

    public Freelook() { super("Freelook", "Hold a key to look around without turning", Category.VISUAL); }

    public boolean active() { return isEnabled() && active; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }

    /** Mouse delta while active (called from EntityMixin instead of Entity#turn). */
    public void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = Mth.clamp(pitch + (float) (invertPitch.get() ? -dy : dy) * 0.15f, -90f, 90f);
    }

    @Override public void onTick() {
        boolean want = Keys.held(lookKey.get()) && mc.player != null;
        if (want && !active) {
            yaw = mc.player.getYRot();
            pitch = mc.player.getXRot();
            savedType = mc.options.getCameraType();
            if (perspective.is("Third person") && savedType == CameraType.FIRST_PERSON) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            active = true;
        } else if (!want && active) {
            stop();
        }
    }

    private void stop() {
        active = false;
        if (savedType != null) mc.options.setCameraType(savedType);
        savedType = null;
    }

    @Override protected void onDisable() { if (active) stop(); }
}
