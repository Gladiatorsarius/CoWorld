package gladiatorsarius.coworld.server.sync;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import gladiatorsarius.coworld.server.sync.ModStateClassifier.Policy;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The curated compatibility table: which mod file may be simulated by a child, and which of its behaviors
 * follows which policy.
 *
 * <p>An entry is either pinned to the exact bytes of one file ({@code sha256}) or, for this mod's own jar only,
 * to a file-name prefix, because our own jar's hash changes with every build and a checked-in pin could never
 * match it. Every other file must match its pin exactly; a file the table does not know is unknown behavior and
 * is declined, which vetoes the launch.
 *
 * <p>The table is the authority for both halves of the classification, the behavior inventory and the declared
 * policy. That is deliberate: a table entry means a person read the mod and wrote down what it does, and a mod
 * with no entry is refused rather than assumed harmless.
 */
public final class ModStateTable {
    /**
     * One curated entry. Exactly one of {@code sha256} and {@code filePrefix} is set, and an entry either declares
     * behaviors or declares that the file has no simulation behavior of its own, which is what a library is.
     */
    public record Entry(String sha256, String filePrefix, Map<String, Policy> behaviors, boolean noSimulationState) {
        public Entry {
            if ((sha256 == null) == (filePrefix == null)) {
                throw new IllegalArgumentException("an entry needs exactly one of sha256 and file_prefix");
            }
            if (sha256 != null && !sha256.matches("[0-9a-f]{64}")) {
                throw new IllegalArgumentException("sha256 must be 64 lowercase hex characters");
            }
            if (filePrefix != null && filePrefix.isBlank()) {
                throw new IllegalArgumentException("file_prefix must not be blank");
            }
            behaviors = Map.copyOf(Objects.requireNonNull(behaviors));
            if (behaviors.isEmpty() == !noSimulationState) {
                // Either the file has behaviors or it is declared to have none; an entry that says neither, or both,
                // is a mistake, and an empty inventory alone means unknown behavior.
                throw new IllegalArgumentException("an entry must declare behaviors or simulation_state none");
            }
        }

        /**
         * Whether this entry names the file. Only a prefix entry is asked: {@link #find} answers an exact pin from the
         * digest map before it ever looks at a prefix, so an entry that carries a sha256 is never one of these.
         */
        boolean matches(String file) {
            return file.startsWith(filePrefix);
        }
    }

    private final Map<String, Entry> bySha;
    private final Map<String, Entry> byPrefix;

    private ModStateTable(Map<String, Entry> bySha, Map<String, Entry> byPrefix) {
        this.bySha = Map.copyOf(bySha);
        this.byPrefix = Map.copyOf(byPrefix);
    }

    /** A table with no entries: every mod file is unknown and therefore declined. */
    public static ModStateTable empty() {
        return new ModStateTable(Map.of(), Map.of());
    }

    /** Parses {@code {"mods": [{"sha256": "...", "behaviors": {"name": "POLICY"}}]}}. */
    public static ModStateTable parse(String json) {
        Objects.requireNonNull(json, "json");
        JsonElement root;
        try {
            root = JsonParser.parseString(json);
        } catch (JsonParseException exception) {
            throw new IllegalArgumentException("mod-state table is not JSON: " + exception.getMessage(), exception);
        }
        if (!root.isJsonObject() || !root.getAsJsonObject().has("mods")
                || !root.getAsJsonObject().get("mods").isJsonArray()) {
            throw new IllegalArgumentException("mod-state table needs a mods array");
        }
        var bySha = new HashMap<String, Entry>();
        var byPrefix = new HashMap<String, Entry>();
        for (var element : root.getAsJsonObject().getAsJsonArray("mods")) {
            var entry = parseEntry(element);
            if (entry.sha256() != null) {
                if (bySha.put(entry.sha256(), entry) != null) {
                    throw new IllegalArgumentException("duplicate sha256 entry " + entry.sha256());
                }
            } else if (byPrefix.put(entry.filePrefix(), entry) != null) {
                throw new IllegalArgumentException("duplicate file_prefix entry " + entry.filePrefix());
            }
        }
        return new ModStateTable(bySha, byPrefix);
    }

    private static Entry parseEntry(JsonElement element) {
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("a mod-state entry must be an object");
        }
        JsonObject object = element.getAsJsonObject();
        var behaviors = new LinkedHashMap<String, Policy>();
        if (object.has("behaviors")) {
            if (!object.get("behaviors").isJsonObject()) {
                throw new IllegalArgumentException("behaviors must be an object");
            }
            for (var behavior : object.getAsJsonObject("behaviors").entrySet()) {
                if (behavior.getKey().isBlank() || !behavior.getValue().isJsonPrimitive()) {
                    throw new IllegalArgumentException("invalid behavior entry");
                }
                var name = behavior.getValue().getAsString().toUpperCase(Locale.ROOT);
                try {
                    behaviors.put(behavior.getKey(), Policy.valueOf(name));
                } catch (IllegalArgumentException unknown) {
                    throw new IllegalArgumentException("unknown policy " + behavior.getValue().getAsString());
                }
            }
        }
        var sha256 = object.has("sha256") ? object.get("sha256").getAsString() : null;
        var prefix = object.has("file_prefix") ? object.get("file_prefix").getAsString() : null;
        var none = object.has("simulation_state")
            && "none".equals(object.get("simulation_state").getAsString());
        if (object.has("simulation_state") && !none) {
            throw new IllegalArgumentException("simulation_state is either none or absent");
        }
        return new Entry(sha256, prefix, behaviors, none);
    }

    /** The entry for this mod file, exact pin first, then a prefix entry. */
    public Optional<Entry> find(String file, String sha256) {
        var exact = bySha.get(sha256);
        if (exact != null) {
            return Optional.of(exact);
        }
        for (var entry : byPrefix.values()) {
            if (entry.matches(file)) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    /** How many entries this table holds, for a startup line. */
    public int size() {
        return bySha.size() + byPrefix.size();
    }
}
