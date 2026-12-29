package gladiatorsarius.coworld.server.config;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.config.OffloadLevel;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

public record CoWorldConfig(boolean offloadEnabled, boolean requireCoworld, int maxSubServers, int maxPing,
							int maxOwnershipRadius, long syncSpeedLimit,
							int helloTimeoutTicks, int pingProbeTimeoutTicks, int highPingTicks, String logLevel,
							int vanillaPlayerHandoverReleaseDistance, int redstoneTakeoverMaxChunks,
							int handoverOfferTimeoutTicks, int disconnectGraceTicks,
							int resendHistoryTicks, long resendHistoryBytes, int disconnectTimeoutTicks,
							int minSubserverTps, int subserverTpsWindowTicks,
							int playerHandoverPredictionTicks, int handoverVerificationTicks,
							int redstoneClaimRadiusChunks, boolean forwardPlayerInput,
							java.util.List<String> subserverPropertyCarry,
							boolean playerFreezeEnabled, double playerPositionCorrectionThreshold,
							OffloadLevel offloadLevel) {
	public CoWorldConfig {
		if (maxSubServers < 0 || maxPing < 0 || maxOwnershipRadius < 0
			|| syncSpeedLimit < 0 || helloTimeoutTicks < 0 || pingProbeTimeoutTicks < 0
			|| highPingTicks <= 0
			|| !isLogLevel(logLevel)
			|| vanillaPlayerHandoverReleaseDistance <= 0 || redstoneTakeoverMaxChunks <= 0
			|| handoverOfferTimeoutTicks <= 0 || disconnectGraceTicks <= 0
			|| resendHistoryTicks <= 0 || resendHistoryBytes <= 0 || disconnectTimeoutTicks <= 0
			|| minSubserverTps <= 0 || subserverTpsWindowTicks <= 0
			|| playerHandoverPredictionTicks <= 0 || handoverVerificationTicks < 0
			|| redstoneClaimRadiusChunks <= 0
			|| !Double.isFinite(playerPositionCorrectionThreshold) || playerPositionCorrectionThreshold <= 0.0
			|| offloadLevel == null) {
			throw new IllegalArgumentException("invalid CoWorld server configuration");
		}
		if (subserverPropertyCarry == null) {
			throw new IllegalArgumentException("invalid CoWorld server configuration");
		}
	}

	public static CoWorldConfig defaults() {
		return new CoWorldConfig(true, false, 20, CoWorldDefaults.MAX_PING,
			CoWorldDefaults.MAX_OWNERSHIP_RADIUS, CoWorldDefaults.SYNC_SPEED_LIMIT,
			CoWorldDefaults.HANDSHAKE_HELLO_TIMEOUT_TICKS, CoWorldDefaults.PING_PROBE_TIMEOUT_TICKS,
			CoWorldDefaults.HIGH_PING_TICKS, CoWorldDefaults.LOG_LEVEL,
			CoWorldDefaults.VANILLA_PLAYER_HANDOVER_RELEASE_DISTANCE, CoWorldDefaults.REDSTONE_TAKEOVER_MAX_CHUNKS,
			CoWorldDefaults.HANDOVER_OFFER_TIMEOUT_TICKS, CoWorldDefaults.DISCONNECT_GRACE_TICKS,
			CoWorldDefaults.RESEND_HISTORY_TICKS, CoWorldDefaults.RESEND_HISTORY_BYTES, CoWorldDefaults.DISCONNECT_TIMEOUT_TICKS,
			CoWorldDefaults.MIN_SUBSERVER_TPS, CoWorldDefaults.SUBSERVER_TPS_WINDOW_TICKS,
			CoWorldDefaults.PLAYER_HANDOVER_PREDICTION_TICKS, CoWorldDefaults.HANDOVER_VERIFICATION_TICKS,
			CoWorldDefaults.REDSTONE_CLAIM_RADIUS_CHUNKS, CoWorldDefaults.FORWARD_PLAYER_INPUT, List.of(),
			CoWorldDefaults.PLAYER_FREEZE_ENABLED, CoWorldDefaults.POSITION_CORRECTION_THRESHOLD,
			CoWorldDefaults.OFFLOAD_LEVEL);
	}

	public static CoWorldConfig load() {
		return load(FabricLoader.getInstance().getConfigDir());
	}

	static CoWorldConfig load(Path configDirectory) {
		CoWorldConfig defaults = defaults();
		Path file = configDirectory.resolve("coworld-server.properties");
		if (!Files.isRegularFile(file)) {
			writeDefaults(file, defaults);
			return defaults;
		}
		Properties properties = new Properties();
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			properties.load(reader);
		} catch (IOException | IllegalArgumentException exception) {
			CoWorldLog.error("[config] invalid CoWorld server config {}: {}", file, exception.getMessage());
			throw new IllegalStateException("Could not read CoWorld server configuration " + file, exception);
		}
		try {
			boolean offloadEnabled = booleanProperty(properties, "offload_enabled", defaults.offloadEnabled());
			boolean requireCoworld = booleanProperty(properties, "require_coworld", defaults.requireCoworld());
			int maxSubServers = intProperty(properties, "max_sub_servers", defaults.maxSubServers(), 0, 10_000);
			int maxPing = intProperty(properties, "max_ping", defaults.maxPing(), 0, 60_000);
			int maxOwnershipRadius = intProperty(properties, "max_ownership_radius", defaults.maxOwnershipRadius(), 0, 512);
			long syncSpeedLimit = longProperty(properties, "sync_speed_limit", defaults.syncSpeedLimit(), 0, 1_000_000_000_000L);
			int helloTimeout = intProperty(properties, "handshake_hello_timeout_ticks", defaults.helloTimeoutTicks(), 0, 1_000_000);
			int pingTimeout = intProperty(properties, "ping_probe_timeout_ticks", defaults.pingProbeTimeoutTicks(), 0, 1_000_000);
			int highPingTicks = intProperty(properties, "high_ping_ticks", defaults.highPingTicks(), 1, 1_000_000);
			String logLevel = stringProperty(properties, "log_level", defaults.logLevel());
			return new CoWorldConfig(offloadEnabled, requireCoworld, maxSubServers, maxPing,
				maxOwnershipRadius, syncSpeedLimit, helloTimeout, pingTimeout, highPingTicks, logLevel,
				intProperty(properties, "vanilla_player_handover_release_distance",
					defaults.vanillaPlayerHandoverReleaseDistance(), 1, Integer.MAX_VALUE),
				intProperty(properties, "redstone_takeover_max_chunks", defaults.redstoneTakeoverMaxChunks(), 1, Integer.MAX_VALUE),
				intProperty(properties, "handover_offer_timeout_ticks", defaults.handoverOfferTimeoutTicks(), 1, Integer.MAX_VALUE),
				intProperty(properties, "disconnect_grace_ticks", defaults.disconnectGraceTicks(), 1, Integer.MAX_VALUE),
				intProperty(properties, "resend_history_ticks", defaults.resendHistoryTicks(), 1, Integer.MAX_VALUE),
				longProperty(properties, "resend_history_bytes", defaults.resendHistoryBytes(), 1, Long.MAX_VALUE),
				intProperty(properties, "disconnect_timeout_ticks", defaults.disconnectTimeoutTicks(), 1, Integer.MAX_VALUE),
				intProperty(properties, "min_subserver_tps", defaults.minSubserverTps(), 1, Integer.MAX_VALUE),
				intProperty(properties, "subserver_tps_window_ticks", defaults.subserverTpsWindowTicks(), 1, Integer.MAX_VALUE),
				intProperty(properties, "player_handover_prediction_ticks",
					defaults.playerHandoverPredictionTicks(), 1, Integer.MAX_VALUE),
				intProperty(properties, "handover_verification_ticks", defaults.handoverVerificationTicks(), 0, Integer.MAX_VALUE),
				intProperty(properties, "redstone_claim_radius_chunks", defaults.redstoneClaimRadiusChunks(),
					1, Integer.MAX_VALUE),
				booleanProperty(properties, "forward_player_input", defaults.forwardPlayerInput()),
				listProperty(properties, "subserver_property_carry", defaults.subserverPropertyCarry()),
				booleanProperty(properties, "player_freeze_enabled", defaults.playerFreezeEnabled()),
				doubleProperty(properties, "player_position_correction_threshold",
					defaults.playerPositionCorrectionThreshold(), 0.001, 1000.0),
				offloadLevelProperty(properties, "offload_level", defaults.offloadLevel()));
		} catch (IllegalArgumentException exception) {
			CoWorldLog.error("[config] invalid CoWorld server config {}: {}", file, exception.getMessage());
			throw new IllegalStateException("Invalid CoWorld server configuration " + file, exception);
		}
	}

	private static OffloadLevel offloadLevelProperty(Properties properties, String key, OffloadLevel defaultValue) {
		String value = properties.getProperty(key);
		if (value == null) return defaultValue;
		try {
			return OffloadLevel.parse(value.trim());
		} catch (IllegalArgumentException exception) {
			throw new IllegalArgumentException("Invalid offload level CoWorld server setting: " + key, exception);
		}
	}

	private static boolean isLogLevel(String level) {
		return "normal".equals(level) || "debug".equals(level);
	}

	private static void writeDefaults(Path file, CoWorldConfig defaults) {
		try {
			Files.createDirectories(file.getParent());
			String text = String.format(Locale.ROOT, """
				offload_enabled=%s
				require_coworld=%s
				max_sub_servers=%d
				max_ping=%d
				max_ownership_radius=%d
				sync_speed_limit=%d
				handshake_hello_timeout_ticks=%d
				ping_probe_timeout_ticks=%d
				high_ping_ticks=%d
				log_level=%s
				vanilla_player_handover_release_distance=%d
				redstone_takeover_max_chunks=%d
				handover_offer_timeout_ticks=%d
				disconnect_grace_ticks=%d
				resend_history_ticks=%d
				resend_history_bytes=%d
				disconnect_timeout_ticks=%d
				min_subserver_tps=%d
				subserver_tps_window_ticks=%d
				player_handover_prediction_ticks=%d
				handover_verification_ticks=%d
				redstone_claim_radius_chunks=%d
				forward_player_input=%s
				subserver_property_carry=%s
				player_freeze_enabled=%s
				player_position_correction_threshold=%.3f
				offload_level=%s
				""", defaults.offloadEnabled(), defaults.requireCoworld(), defaults.maxSubServers(), defaults.maxPing(),
				defaults.maxOwnershipRadius(), defaults.syncSpeedLimit(),
				defaults.helloTimeoutTicks(), defaults.pingProbeTimeoutTicks(), defaults.highPingTicks(),
				defaults.logLevel(),
				defaults.vanillaPlayerHandoverReleaseDistance(), defaults.redstoneTakeoverMaxChunks(),
				defaults.handoverOfferTimeoutTicks(), defaults.disconnectGraceTicks(),
				defaults.resendHistoryTicks(), defaults.resendHistoryBytes(), defaults.disconnectTimeoutTicks(),
				defaults.minSubserverTps(), defaults.subserverTpsWindowTicks(),
				defaults.playerHandoverPredictionTicks(), defaults.handoverVerificationTicks(),
				defaults.redstoneClaimRadiusChunks(), defaults.forwardPlayerInput(),
				String.join(",", defaults.subserverPropertyCarry()), defaults.playerFreezeEnabled(),
				defaults.playerPositionCorrectionThreshold(), defaults.offloadLevel().configName());
			Files.writeString(file, text, StandardCharsets.UTF_8);
		} catch (IOException exception) {
			CoWorldLog.error("[config] could not write CoWorld server config {}", file, exception);
		}
	}

	private static List<String> listProperty(Properties properties, String key, List<String> defaultValue) {
		String value = properties.getProperty(key);
		if (value == null || value.isBlank()) return defaultValue;
		return List.of(value.split(",")).stream().map(String::trim).filter(entry -> !entry.isEmpty()).toList();
	}

	private static boolean booleanProperty(Properties properties, String key, boolean defaultValue) {
		String value = properties.getProperty(key);
		if (value == null) return defaultValue;
		if (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false")) {
			return Boolean.parseBoolean(value);
		}
		throw new IllegalArgumentException("Invalid boolean CoWorld server setting: " + key);
	}

	private static int intProperty(Properties properties, String key, int defaultValue, int minimum, int maximum) {
		String value = properties.getProperty(key);
		if (value == null) return defaultValue;
		try {
			int parsed = Integer.parseInt(value.trim());
			if (parsed < minimum || parsed > maximum) throw new IllegalArgumentException("out of range");
			return parsed;
		} catch (NumberFormatException exception) {
			throw new IllegalArgumentException("Invalid integer CoWorld server setting: " + key, exception);
		}
	}

	private static long longProperty(Properties properties, String key, long defaultValue, long minimum, long maximum) {
		String value = properties.getProperty(key);
		if (value == null) return defaultValue;
		try {
			long parsed = Long.parseLong(value.trim());
			if (parsed < minimum || parsed > maximum) throw new IllegalArgumentException("out of range");
			return parsed;
		} catch (NumberFormatException exception) {
			throw new IllegalArgumentException("Invalid integer CoWorld server setting: " + key, exception);
		}
	}

	private static double doubleProperty(Properties properties, String key, double defaultValue, double minimum,
										double maximum) {
		String value = properties.getProperty(key);
		if (value == null) return defaultValue;
		try {
			double parsed = Double.parseDouble(value.trim());
			if (!Double.isFinite(parsed) || parsed < minimum || parsed > maximum) {
				throw new IllegalArgumentException("out of range");
			}
			return parsed;
		} catch (NumberFormatException exception) {
			throw new IllegalArgumentException("Invalid decimal CoWorld server setting: " + key, exception);
		}
	}

	private static String stringProperty(Properties properties, String key, String defaultValue) {
		String value = properties.getProperty(key);
		if (value == null) return defaultValue;
		String trimmed = value.trim();
		if (!isLogLevel(trimmed)) throw new IllegalArgumentException("Invalid string CoWorld server setting: " + key);
		return trimmed;
	}
}
