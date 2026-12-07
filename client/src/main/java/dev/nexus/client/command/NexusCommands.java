package dev.nexus.client.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.nexus.client.NexusClient;
import dev.nexus.client.core.Edition;
import dev.nexus.client.core.ServerPolicy;
import dev.nexus.client.core.Waypoints;
import dev.nexus.client.module.Module;
import dev.nexus.client.util.Worlds;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** Client-side commands. Nothing here runs imported or user-supplied code. */
public final class NexusCommands {
    private NexusCommands() {}

    private static NexusClient nc() { return NexusClient.get(); }

    private static int say(CommandContext<FabricClientCommandSource> ctx, String msg) {
        ctx.getSource().sendFeedback(Component.literal("§d[Nexus] §f" + msg));
        return 1;
    }

    private static final SuggestionProvider<FabricClientCommandSource> MODULES = (c, b) ->
            SharedSuggestionProvider.suggest(nc().modules().modules().stream().map(m -> m.name.replace(" ", "")), b);
    private static final SuggestionProvider<FabricClientCommandSource> PROFILES = (c, b) ->
            SharedSuggestionProvider.suggest(nc().config().profiles(nc().edition()), b);

    public static void register(CommandDispatcher<FabricClientCommandSource> d) {
        d.register(literal("nexus")
                .executes(c -> say(c, "Edition " + nc().edition().display + ". Subcommands: toggle, list, edition, profile, server, panic"))
                .then(literal("toggle").then(argument("module", StringArgumentType.word()).suggests(MODULES).executes(c -> {
                    String n = StringArgumentType.getString(c, "module");
                    var m = nc().modules().find(n).filter(x -> x.availableIn(nc().edition()));
                    if (m.isEmpty()) return say(c, "No module '" + n + "' in this edition");
                    m.get().toggle();
                    return say(c, m.get().name + (m.get().isEnabled() ? " §aon" : " §coff"));
                })))
                .then(literal("list").executes(c -> {
                    StringBuilder sb = new StringBuilder();
                    for (Module m : nc().modules().modules()) sb.append(m.isEnabled() ? "§a" : "§7").append(m.name).append("§f, ");
                    return say(c, sb.toString());
                }))
                .then(literal("edition")
                        .then(literal("normal").executes(c -> { nc().switchEdition(Edition.NORMAL); return say(c, "Normal edition"); }))
                        .then(literal("nexus").executes(c -> { nc().switchEdition(Edition.NEXUS); return say(c, "Nexus edition"); })))
                .then(literal("panic").executes(c -> { nc().modules().disableAll(); return say(c, "All modules disabled"); }))
                .then(literal("profile")
                        .then(literal("list").executes(c -> say(c, "Profiles: " + nc().config().profiles(nc().edition()) + " (active: " + nc().config().activeProfile() + ")")))
                        .then(literal("save").then(argument("name", StringArgumentType.word()).executes(c -> {
                            try { nc().config().saveProfile(nc().edition(), StringArgumentType.getString(c, "name")); return say(c, "Saved"); }
                            catch (IllegalArgumentException e) { return say(c, e.getMessage()); }
                        })))
                        .then(literal("load").then(argument("name", StringArgumentType.word()).suggests(PROFILES).executes(c ->
                                say(c, nc().config().loadProfile(nc().edition(), StringArgumentType.getString(c, "name")) ? "Loaded" : "No such profile"))))
                        .then(literal("export").then(argument("name", StringArgumentType.word()).suggests(PROFILES).executes(c -> {
                            try { return say(c, "Exported to " + nc().config().exportProfile(nc().edition(), StringArgumentType.getString(c, "name"))); }
                            catch (Exception e) { return say(c, "Export failed: " + e.getMessage()); }
                        })))
                        .then(literal("import").then(argument("file", StringArgumentType.greedyString()).executes(c -> {
                            try { return say(c, "Imported as profile " + nc().config().importProfile(nc().edition(), StringArgumentType.getString(c, "file"))); }
                            catch (Exception e) { return say(c, "Import failed: " + e.getMessage()); }
                        }))))
                .then(literal("server")
                        .then(literal("allow").executes(c -> setServer(c, true)))
                        .then(literal("deny").executes(c -> setServer(c, false)))
                        .then(literal("status").executes(c -> say(c, "Gameplay modules " + (ServerPolicy.restrictedAllowedHere() ? "§aallowed" : "§cblocked") + "§f here")))));

        d.register(literal("friend")
                .then(literal("add").then(argument("name", StringArgumentType.word()).executes(c -> {
                    nc().friends().add(StringArgumentType.getString(c, "name")); nc().config().saveShared(); return say(c, "Added friend");
                })))
                .then(literal("remove").then(argument("name", StringArgumentType.word()).executes(c ->
                        say(c, nc().friends().remove(StringArgumentType.getString(c, "name")) ? "Removed" : "Not a friend"))))
                .then(literal("list").executes(c -> say(c, "Friends: " + nc().friends().all()))));

        d.register(literal("waypoint")
                .then(literal("add").then(argument("name", StringArgumentType.word()).executes(c -> {
                    var p = c.getSource().getPlayer();
                    int color = java.awt.Color.HSBtoRGB((float) Math.random(), 0.6f, 1f) & 0xFFFFFF;
                    nc().waypoints().add(new Waypoints.Waypoint(StringArgumentType.getString(c, "name"), Worlds.worldKey(), Worlds.dimensionKey(), p.getBlockX(), p.getBlockY(), p.getBlockZ(), color));
                    nc().config().saveShared();
                    return say(c, "Waypoint saved at " + p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ());
                })))
                .then(literal("remove").then(argument("name", StringArgumentType.word()).executes(c ->
                        say(c, nc().waypoints().remove(StringArgumentType.getString(c, "name"), Worlds.worldKey()) ? "Removed" : "No such waypoint"))))
                .then(literal("list").executes(c -> {
                    StringBuilder sb = new StringBuilder();
                    for (var w : nc().waypoints().forWorld(Worlds.worldKey(), Worlds.dimensionKey())) sb.append(w.name()).append(" (").append(w.x()).append(' ').append(w.y()).append(' ').append(w.z()).append("), ");
                    return say(c, sb.length() == 0 ? "No waypoints here" : sb.toString());
                })));
    }

    private static int setServer(CommandContext<FabricClientCommandSource> c, boolean allow) {
        String key = ServerPolicy.currentServerKey();
        if (key == null || "singleplayer".equals(key)) return say(c, "Only applies on multiplayer servers (single-player is always allowed)");
        nc().config().setServerAllowed(key, allow);
        return say(c, allow ? "Marked " + key + " as allowing gameplay modules. Only do this if its rules permit them." : "Gameplay modules blocked on " + key);
    }
}
