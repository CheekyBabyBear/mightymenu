package dev.nexus.client.baritone;

import dev.nexus.client.NexusClient;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Adapter to Baritone's public API, resolved by reflection so Nexus Client compiles and runs
 * without Baritone and works with any Baritone build that ships the standard API
 * ({@code baritone.api.BaritoneAPI}). Baritone is not bundled: install the Baritone build for your
 * Minecraft version (Fabric) and Nexus detects it at runtime.
 *
 * <p>Everything goes through Baritone's own command manager (the same commands as its
 * {@code #} chat prefix), so behaviour, settings and safety checks stay Baritone's.</p>
 */
public final class BaritoneBridge {
    private static Boolean present;
    private static String error;

    private BaritoneBridge() {}

    /** True if Baritone's API classes are on the classpath. */
    public static boolean available() {
        if (present == null) {
            try {
                Class.forName("baritone.api.BaritoneAPI");
                present = true;
            } catch (Throwable t) {
                present = false;
            }
        }
        return present;
    }

    public static String lastError() { return error; }

    private static Object primary() throws Exception {
        Class<?> api = Class.forName("baritone.api.BaritoneAPI");
        Object provider = api.getMethod("getProvider").invoke(null);
        return provider.getClass().getMethod("getPrimaryBaritone").invoke(provider);
    }

    private static Object call(Object target, String method) throws Exception {
        Method m = findMethod(target.getClass(), method);
        m.setAccessible(true);
        return m.invoke(target);
    }

    private static Method findMethod(Class<?> c, String name) throws NoSuchMethodException {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            for (Class<?> i : k.getInterfaces()) for (Method m : i.getMethods()) if (m.getName().equals(name) && m.getParameterCount() == 0) return m;
            for (Method m : k.getMethods()) if (m.getName().equals(name) && m.getParameterCount() == 0) return m;
        }
        throw new NoSuchMethodException(name);
    }

    /**
     * Runs a Baritone command (without the prefix), e.g. {@code "goto 100 64 -20"}, {@code "mine diamond_ore"}.
     * Returns false if Baritone is missing or rejected the command.
     */
    public static boolean execute(String command) {
        if (!available()) { error = "Baritone is not installed"; return false; }
        try {
            Object b = primary();
            Object cm = call(b, "getCommandManager");
            Method exec = null;
            for (Method m : cm.getClass().getMethods()) if (m.getName().equals("execute") && m.getParameterCount() == 1 && m.getParameterTypes()[0] == String.class) exec = m;
            if (exec == null) throw new NoSuchMethodException("ICommandManager.execute(String)");
            Object r = exec.invoke(cm, command);
            error = null;
            return !(r instanceof Boolean bool) || bool;
        } catch (Throwable t) {
            error = t.getClass().getSimpleName() + ": " + t.getMessage();
            NexusClient.LOG.warn("Baritone command '{}' failed", command, t);
            return false;
        }
    }

    public static boolean isPathing() {
        if (!available()) return false;
        try { return (Boolean) call(call(primary(), "getPathingBehavior"), "isPathing"); } catch (Throwable t) { return false; }
    }

    /** Human-readable goal, or null. */
    public static String goal() {
        if (!available()) return null;
        try {
            Object g = call(call(primary(), "getPathingBehavior"), "getGoal");
            return g == null ? null : g.toString();
        } catch (Throwable t) { return null; }
    }

    /** Estimated ticks to goal if Baritone knows it. */
    public static Optional<Double> etaTicks() {
        if (!available()) return Optional.empty();
        try {
            Object o = call(call(primary(), "getPathingBehavior"), "estimatedTicksToGoal");
            if (o instanceof Optional<?> opt && opt.isPresent() && opt.get() instanceof Double d) return Optional.of(d);
        } catch (Throwable ignored) {}
        return Optional.empty();
    }

    /** Active Baritone process name (mine, farm, follow, build...) or null. */
    public static String activeProcess() {
        if (!available()) return null;
        try {
            Object control = call(primary(), "getPathingControlManager");
            Object opt = call(control, "mostRecentInControl");
            if (opt instanceof Optional<?> o && o.isPresent()) {
                Object proc = o.get();
                try { return String.valueOf(call(proc, "displayName")); } catch (Throwable t) { return proc.getClass().getSimpleName(); }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** Current path as world positions {x,y,z} (for Nexus' own path visualisation), possibly empty. */
    public static List<int[]> path() {
        List<int[]> out = new ArrayList<>();
        if (!available()) return out;
        try {
            Object opt = call(call(primary(), "getPathingBehavior"), "getPath");
            if (opt instanceof Optional<?> o && o.isPresent()) {
                Object positions = call(o.get(), "positions");
                if (positions instanceof List<?> list) {
                    for (Object p : list) {
                        if (p instanceof net.minecraft.core.BlockPos bp) out.add(new int[]{bp.getX(), bp.getY(), bp.getZ()});
                    }
                }
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static boolean pause() { return execute("pause"); }
    public static boolean resume() { return execute("resume"); }
    public static boolean cancel() { return execute("cancel"); }
}
