package dev.nexus.client.compat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * What this build of the client supports on its Minecraft version. Read from nexus-support.json,
 * which the Gradle build writes from client/versions/&lt;mc&gt;.support.json for each target.
 * A module listed there does not load or toggle and the Click GUI shows "Not available on &lt;mc&gt;".
 * Mixins listed there are left out of the mixin config at build time.
 */
public final class VersionSupport {
    private static final String MC;
    private static final Map<String, String> UNSUPPORTED_MODULES;

    static {
        String mc = "?";
        Map<String, String> modules = new HashMap<>();
        try (InputStream in = VersionSupport.class.getResourceAsStream("/nexus-support.json")) {
            if (in != null) {
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("mc")) mc = o.get("mc").getAsString();
                if (o.has("unsupportedModules")) {
                    JsonObject m = o.getAsJsonObject("unsupportedModules");
                    for (String k : m.keySet()) modules.put(k, m.get(k).getAsString());
                }
            }
        } catch (Exception ignored) {
        }
        MC = mc;
        UNSUPPORTED_MODULES = Collections.unmodifiableMap(modules);
    }

    private VersionSupport() {}

    /** The Minecraft version this jar was built for, e.g. "1.21.11". */
    public static String minecraftVersion() { return MC; }

    /** Why the module cannot run on this version, or null when it can. */
    public static String unsupportedReason(String moduleName) { return UNSUPPORTED_MODULES.get(moduleName); }

    public static Map<String, String> unsupportedModules() { return UNSUPPORTED_MODULES; }
}
