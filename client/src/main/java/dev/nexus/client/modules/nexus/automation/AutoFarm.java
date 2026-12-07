package dev.nexus.client.modules.nexus.automation;

import dev.nexus.client.module.setting.NumberSetting;

/** Automatic harvesting and replanting through Baritone's farm process. */
public final class AutoFarm extends BaritoneModule {
    private final NumberSetting range = add(new NumberSetting("Range", "Farm radius around you", 32, 8, 128, 4));

    public AutoFarm() { super("Auto Farm", "Baritone harvests and replants nearby crops"); }

    @Override protected String command() { return "farm " + range.getInt(); }
}
