package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * The real server's settings a child has to inherit to simulate the same world it offloads from.
 *
 * <p>Two sources feed it: the dedicated server's own settings that change what a tick does - its difficulty (a
 * dedicated server forces every level's difficulty from the properties file at startup), whether the world is
 * hardcore, the neighbor-update chain cap and the watchdog's tick limit - and whatever extra {@code server.properties}
 * keys the server's own config lists. The rules are closed at both ends, so a payload cannot smuggle anything past
 * them:
 *
 * <ul>
 * <li>A secret or a network/login setting never travels, even when a config lists it: {@link #DENIED} names those keys
 * and their prefixes.</li>
 * <li>The settings the child has to differ on never travel either: it derives its own listener settings and it accepts
 * no player, so {@link #PINNED} refuses them and the scaffold's own lines always win.</li>
 * <li>Keys and values are shape-checked and bounded, and the count is bounded, so a payload stays small.</li>
 * </ul>
 */
public final class CarriedServerSettings {
	public static final String DIFFICULTY = "difficulty";
	public static final String HARDCORE = "hardcore";
	public static final String MAX_CHAINED_NEIGHBOR_UPDATES = "max-chained-neighbor-updates";
	public static final String MAX_TICK_TIME = "max-tick-time";

	/** The settings that change what a tick does, carried whether or not a config lists them. */
	public static final List<String> GAMEPLAY_KEYS =
		List.of(DIFFICULTY, HARDCORE, MAX_CHAINED_NEIGHBOR_UPDATES, MAX_TICK_TIME);

	/** Secrets and network/login settings: never carried, whatever the config lists. */
	public static final List<String> DENIED = List.of(
		"server-ip", "server-port", "online-mode", "prevent-proxy-connections", "enforce-secure-profile",
		"enable-rcon", "rcon.port", "rcon.password", "broadcast-rcon-to-ops", "broadcast-console-to-ops",
		"enable-query", "query.port", "enable-status", "hide-online-players", "motd",
		"network-compression-threshold", "rate-limit", "accepts-transfers", "white-list", "enforce-whitelist",
		"log-ips", "player-idle-timeout", "max-players", "enable-jmx-monitoring",
		"management-server-enabled", "management-server-host", "management-server-port", "management-server-secret",
		"management-server-tls-enabled", "management-server-tls-keystore",
		"management-server-tls-keystore-password", "management-server-allowed-origins",
		"resource-pack", "resource-pack-hash", "resource-pack-id", "resource-pack-sha1", "resource-pack-prompt",
		"require-resource-pack", "server-resource-pack", "server-resource-pack-hash", "server-resource-pack-id",
		"text-filtering-config", "text-filtering-version");

	/** Prefixes of the same secrets and listener families, so a new member of one is denied without a new entry. */
	public static final List<String> DENIED_PREFIXES =
		List.of("rcon.", "query.", "management-server", "resource-pack", "server-resource-pack");

	/** The settings the child derives itself: a carried value must never replace one of them. */
	public static final List<String> PINNED = List.of(
		"server-ip", "server-port", "online-mode", "level-name", "pause-when-empty-seconds");

	public static final int MAX_ENTRIES = 32;
	public static final int MAX_KEY_CHARS = 64;
	public static final int MAX_VALUE_CHARS = 256;

	private CarriedServerSettings() {
	}

	/** Whether this key may travel at all: shape-checked, not a secret, not a listener setting, not pinned. */
	public static boolean carries(String key) {
		return key != null && key.length() <= MAX_KEY_CHARS && key.matches("[a-z][a-z0-9.-]*")
			&& !DENIED.contains(key) && !PINNED.contains(key)
			&& DENIED_PREFIXES.stream().noneMatch(key::startsWith);
	}

	/** The carried settings, checked and copied in one canonical order so both ends agree byte for byte. */
	public static Map<String, String> of(Map<String, String> settings) {
		Objects.requireNonNull(settings, "settings");
		if (settings.size() > MAX_ENTRIES) {
			throw new IllegalArgumentException("too many carried settings");
		}
		var ordered = new LinkedHashMap<String, String>();
		for (var entry : new TreeMap<>(settings).entrySet()) {
			String key = entry.getKey();
			String value = entry.getValue();
			if (!carries(key)) {
				throw new IllegalArgumentException("setting outside the carried allowlist: " + key);
			}
			if (value == null || value.isEmpty() || value.length() > MAX_VALUE_CHARS) {
				throw new IllegalArgumentException("invalid carried setting value");
			}
			ordered.put(key, value);
		}
		return Collections.unmodifiableMap(ordered);
	}

	static void write(FriendlyByteBuf buf, Map<String, String> settings) {
		var carried = of(settings);
		buf.writeByte(carried.size());
		for (var entry : carried.entrySet()) {
			buf.writeUtf(entry.getKey(), MAX_KEY_CHARS);
			buf.writeUtf(entry.getValue(), MAX_VALUE_CHARS);
		}
	}

	static Map<String, String> read(FriendlyByteBuf buf) {
		int count = buf.readUnsignedByte();
		if (count > MAX_ENTRIES) {
			throw new IllegalArgumentException("too many carried settings");
		}
		var read = new LinkedHashMap<String, String>();
		for (int index = 0; index < count; index++) {
			String key = buf.readUtf(MAX_KEY_CHARS);
			String value = buf.readUtf(MAX_VALUE_CHARS);
			if (!carries(key)) {
				throw new IllegalArgumentException("setting outside the carried allowlist: " + key);
			}
			if (value.isEmpty() || value.length() > MAX_VALUE_CHARS) {
				throw new IllegalArgumentException("invalid carried setting value");
			}
			if (read.put(key, value) != null) {
				throw new IllegalArgumentException("carried setting twice");
			}
		}
		return of(read);
	}
}
