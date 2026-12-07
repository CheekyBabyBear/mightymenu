package dev.nexus.client.modules.nexus.automation;

import dev.nexus.client.module.setting.TextSetting;

/** Automatic mining through Baritone's mine process. */
public final class AutoMine extends BaritoneModule {
    private final TextSetting blocks = add(new TextSetting("Blocks", "Block ids separated by spaces", "diamond_ore deepslate_diamond_ore", 200));

    public AutoMine() { super("Auto Mine", "Baritone mines the listed blocks for you"); }

    @Override protected String command() { return "mine " + blocks.get().trim(); }
}
