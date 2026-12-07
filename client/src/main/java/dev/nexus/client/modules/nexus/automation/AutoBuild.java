package dev.nexus.client.modules.nexus.automation;

import dev.nexus.client.module.setting.TextSetting;

/**
 * Schematic building / construction assistance through Baritone's builder. Put .schem/.schematic/
 * .litematic files (formats depend on your Baritone build) in the "schematics" folder.
 */
public final class AutoBuild extends BaritoneModule {
    private final TextSetting file = add(new TextSetting("Schematic", "File name in the schematics folder", "house.schem", 100));

    public AutoBuild() { super("Auto Build", "Baritone builds a schematic at your position"); }

    @Override protected String command() { return "build " + file.get().trim(); }
}
