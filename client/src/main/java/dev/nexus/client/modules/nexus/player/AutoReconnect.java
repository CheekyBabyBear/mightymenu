package dev.nexus.client.modules.nexus.player;


import dev.nexus.client.compat.Client;
import dev.nexus.client.module.Category;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.setting.NumberSetting;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** Rejoins the last server a few seconds after you are disconnected. Shows a countdown. */
public final class AutoReconnect extends Module {
    private final NumberSetting delay = add(new NumberSetting("Delay", "Seconds before reconnecting", 5, 1, 60, 1));
    private final NumberSetting attempts = add(new NumberSetting("Attempts", "Give up after this many tries", 5, 1, 50, 1));
    private ServerData last;
    private int countdown = -1, tries;

    public AutoReconnect() { super("Auto Reconnect", "Reconnects after a disconnect", Category.PLAYER, false); }

    @Override public void onTick() {
        if (mc.getCurrentServer() != null && mc.level != null) { last = mc.getCurrentServer(); tries = 0; }
    }

    /** Called every client tick (also when no world is loaded) by NexusClient. */
    public void screenTick() {
        if (!isEnabled() || last == null) return;
        if (Client.screen() instanceof DisconnectedScreen) {
            if (countdown < 0) countdown = delay.getInt() * 20;
            if (tries >= attempts.getInt()) return;
            if (--countdown <= 0) {
                countdown = -1;
                tries++;
                ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(last.ip), last, false, null);
            }
        } else countdown = -1;
    }

    public String countdownText() {
        if (!isEnabled() || last == null || countdown < 0) return null;
        if (tries >= attempts.getInt()) return "Auto Reconnect gave up after " + tries + " tries";
        return "Reconnecting to " + last.ip + " in " + (countdown / 20 + 1) + "s (try " + (tries + 1) + "/" + attempts.getInt() + ")";
    }
}
