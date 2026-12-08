package dev.nexus.client.modules.nexus.player;


import dev.nexus.client.compat.Gameplay;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.BoolSetting;
import dev.nexus.client.module.setting.NumberSetting;

/** Jumps and turns a little every so often so you are not kicked for idling. */
public final class AntiAfk extends Module {
    private final NumberSetting interval = add(new NumberSetting("Interval", "Seconds between actions", 30, 5, 300, 5));
    private final BoolSetting jump = add(new BoolSetting("Jump", "Jump", true));
    private final BoolSetting turn = add(new BoolSetting("Turn", "Turn slightly", true));
    private final BoolSetting swing = add(new BoolSetting("Swing", "Swing your arm", false));
    private int timer;

    public AntiAfk() { super("Anti AFK", "Avoids idle kicks", Category.PLAYER, true); }

    @Override public void onTick() {
        if (!inWorld() || ++timer < interval.get() * 20) return;
        timer = 0;
        var p = mc.player;
        if (jump.get() && p.onGround()) p.jumpFromGround();
        if (turn.get()) p.setYRot(p.getYRot() + (p.getRandom().nextBoolean() ? 15 : -15));
        if (swing.get()) Gameplay.swingMainHand(p);
    }
}
