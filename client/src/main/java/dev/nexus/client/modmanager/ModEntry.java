package dev.nexus.client.modmanager;

import java.nio.file.Path;
import java.util.List;

/**
 * One row of the Mod Manager: either a mod Fabric loaded this session, or a jar in the mods
 * folder that is disabled or failed to load.
 *
 * @param file     jar in the mods folder, or null for built-ins and nested libraries
 * @param loaded   Fabric loaded it this session
 * @param enabled  the jar is enabled on disk (no .disabled suffix)
 * @param nested   bundled inside another mod (jar-in-jar library)
 * @param problems human-readable compatibility problems (missing deps, wrong MC version, conflicts)
 */
public record ModEntry(String id, String name, String version, String description, List<String> authors, Path file,
                       boolean loaded, boolean enabled, boolean nested, String category, List<String> dependencies,
                       List<String> problems, String environment) {

    public String fileName() { return file == null ? null : file.getFileName().toString(); }

    public boolean builtin() { return file == null && !nested; }

    public boolean hasProblems() { return !problems.isEmpty(); }
}
