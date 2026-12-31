package gladiatorsarius.coworld.server.config;

import gladiatorsarius.coworld.common.config.OffloadLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoWorldConfigTest {
	@TempDir Path configDirectory;

	private record Setting(String key, long defaultValue, long override, ToLongFunction<CoWorldConfig> read) {
		@Override
		public String toString() {
			return key;
		}
	}

	private static Stream<Setting> settings() {
		return Stream.of(
			new Setting("high_ping_ticks", 100, 200, CoWorldConfig::highPingTicks),
			new Setting("vanilla_player_handover_release_distance", 12, 16, CoWorldConfig::vanillaPlayerHandoverReleaseDistance),
			new Setting("redstone_takeover_max_chunks", 64, 128, CoWorldConfig::redstoneTakeoverMaxChunks),
			new Setting("handover_offer_timeout_ticks", 100, 120, CoWorldConfig::handoverOfferTimeoutTicks),
			new Setting("disconnect_grace_ticks", 20, 40, CoWorldConfig::disconnectGraceTicks),
			new Setting("resend_history_ticks", 200, 300, CoWorldConfig::resendHistoryTicks),
			new Setting("resend_history_bytes", 64_000_000L, 3_000_000_000L, CoWorldConfig::resendHistoryBytes),
			new Setting("disconnect_timeout_ticks", 600, 900, CoWorldConfig::disconnectTimeoutTicks),
			new Setting("min_subserver_tps", 20, 17, CoWorldConfig::minSubserverTps),
			new Setting("subserver_tps_window_ticks", 100, 60, CoWorldConfig::subserverTpsWindowTicks),
			new Setting("player_handover_prediction_ticks", 40, 24, CoWorldConfig::playerHandoverPredictionTicks),
			new Setting("handover_verification_ticks", 0, 10, CoWorldConfig::handoverVerificationTicks),
			new Setting("redstone_claim_radius_chunks", 8, 12, CoWorldConfig::redstoneClaimRadiusChunks));
	}

	private static Stream<Arguments> invalidValues() {
		return settings().flatMap(setting -> Stream.of("-1", "1.5", "9223372036854775808")
			.map(value -> Arguments.of(setting.key(), value)));
	}

	private static Stream<Setting> positiveSettings() {
		return settings().filter(setting -> setting.defaultValue() > 0);
	}

	/**
	 * The settings that accept zero and name a cap above it, with that cap from {@code docs/configs.md}. One value
	 * above a cap has to reject startup just as a malformed number does. {@code handover_verification_ticks} also
	 * accepts zero, but its only bound is the integer range, so {@link #invalidValues()} covers it instead.
	 */
	private record Limit(String key, long maximum, ToLongFunction<CoWorldConfig> read) {
		@Override
		public String toString() {
			return key;
		}
	}

	private static Stream<Limit> cappedSettings() {
		return Stream.of(
			new Limit("max_sub_servers", 10_000L, CoWorldConfig::maxSubServers),
			new Limit("max_ping", 60_000L, CoWorldConfig::maxPing),
			new Limit("max_ownership_radius", 512L, CoWorldConfig::maxOwnershipRadius),
			new Limit("sync_speed_limit", 1_000_000_000_000L, CoWorldConfig::syncSpeedLimit),
			new Limit("handshake_hello_timeout_ticks", 1_000_000L, CoWorldConfig::helloTimeoutTicks),
			new Limit("ping_probe_timeout_ticks", 1_000_000L, CoWorldConfig::pingProbeTimeoutTicks));
	}

	@ParameterizedTest
	@MethodSource("cappedSettings")
	void acceptsTheDocumentedMaximumOfASettingThatAllowsZero(Limit limit) throws Exception {
		Files.writeString(configFile(), limit.key() + "=" + limit.maximum());

		CoWorldConfig config = CoWorldConfig.load(configDirectory);

		assertEquals(limit.maximum(), limit.read().applyAsLong(config));
	}

	@ParameterizedTest
	@MethodSource("cappedSettings")
	void rejectsOneAboveTheDocumentedMaximum(Limit limit) throws Exception {
		Files.writeString(configFile(), limit.key() + "=" + (limit.maximum() + 1));

		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}

	@ParameterizedTest
	@MethodSource("cappedSettings")
	void rejectsANegativeSettingThatAllowsZero(Limit limit) throws Exception {
		Files.writeString(configFile(), limit.key() + "=-1");

		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}

	@Test
	void rejectsAHighPingTicksAboveTheDocumentedMaximum() throws Exception {
		// high_ping_ticks requires a positive value, so it is not in cappedSettings(); its 1,000,000 cap is here.
		Files.writeString(configFile(), "high_ping_ticks=" + 1_000_001);

		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}

	@Test
	void acceptsAHighPingTicksAtTheDocumentedMaximum() throws Exception {
		Files.writeString(configFile(), "high_ping_ticks=" + 1_000_000);

		assertEquals(1_000_000, CoWorldConfig.load(configDirectory).highPingTicks());
	}

	@Test
	void rejectsALogLevelTheDocumentedTwoDoNotName() throws Exception {
		Files.writeString(configFile(), "log_level=verbose");

		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}

	@Test
	void createsItsConfigDirectorySoTheModOwnsTheConfigRoot() throws Exception {
		// The execution roots are checked at server start, and config/ is one of them. This load runs first, so a
		// fresh server has config/ before anything asks whether it exists.
		var missing = configDirectory.resolve("config");

		CoWorldConfig.load(missing);

		assertTrue(Files.isDirectory(missing), "the mod creates config/ rather than expecting the operator to");
		assertTrue(Files.isRegularFile(missing.resolve("coworld-server.properties")));
	}

	@ParameterizedTest
	@MethodSource("settings")
	void writesDocumentedDefaultsOnFirstLoad(Setting setting) throws Exception {
		CoWorldConfig.load(configDirectory);

		assertEquals(Long.toString(setting.defaultValue()), readProperties().getProperty(setting.key()));
	}

	@ParameterizedTest
	@MethodSource("settings")
	void defaultsSettingsOmittedByExistingFiles(Setting setting) throws Exception {
		Files.writeString(configFile(), "max_ping=64\n");

		CoWorldConfig config = CoWorldConfig.load(configDirectory);

		assertEquals(setting.defaultValue(), setting.read().applyAsLong(config));
	}

	@ParameterizedTest
	@MethodSource("settings")
	void loadsConfiguredOverride(Setting setting) throws Exception {
		Files.writeString(configFile(), setting.key() + "=" + setting.override());

		CoWorldConfig config = CoWorldConfig.load(configDirectory);

		assertEquals(setting.override(), setting.read().applyAsLong(config));
	}

	@ParameterizedTest
	@MethodSource("invalidValues")
	void rejectsInvalidNumbers(String key, String value) throws Exception {
		Files.writeString(configFile(), key + "=" + value);

		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}

	@ParameterizedTest
	@MethodSource("positiveSettings")
	void rejectsZeroWhenTheSettingRequiresPositiveValues(Setting setting) throws Exception {
		Files.writeString(configFile(), setting.key() + "=0");

		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}

	@Test
	void forwardsPlayerInputOnlyWhenItIsTurnedOn() throws Exception {
		assertFalse(CoWorldConfig.defaults().forwardPlayerInput(),
			"a player action never leaves the real server unless the server is told to forward it");

		Files.writeString(configFile(), "forward_player_input=true");

		assertTrue(CoWorldConfig.load(configDirectory).forwardPlayerInput());
	}

	@Test
	void acceptsExplicitlyDisabledVerification() throws Exception {
		Files.writeString(configFile(), "handover_verification_ticks=0");

		CoWorldConfig config = CoWorldConfig.load(configDirectory);

		assertEquals(0, config.handoverVerificationTicks());
	}

	@Test
	void writesRequireCoworldOffByDefault() throws Exception {
		CoWorldConfig.load(configDirectory);

		assertEquals("false", readProperties().getProperty("require_coworld"));
	}

	@Test
	void defaultsRequireCoworldToOffWhenOmitted() throws Exception {
		Files.writeString(configFile(), "max_ping=64\n");

		assertFalse(CoWorldConfig.load(configDirectory).requireCoworld());
	}

	@Test
	void loadsConfiguredRequireCoworld() throws Exception {
		Files.writeString(configFile(), "require_coworld=true");

		assertTrue(CoWorldConfig.load(configDirectory).requireCoworld());
	}

	@Test
	void rejectsNonBooleanRequireCoworld() throws Exception {
		Files.writeString(configFile(), "require_coworld=yes");

		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}

	@Test
	void rejectsMalformedHighPingTicks() throws Exception {
		Files.writeString(configFile(), "high_ping_ticks=not-a-number");

		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}

	private Path configFile() {
		return configDirectory.resolve("coworld-server.properties");
	}

	private Properties readProperties() throws Exception {
		Properties properties = new Properties();
		try (var reader = Files.newBufferedReader(configFile())) {
			properties.load(reader);
		}
		return properties;
	}

	/**
	 * configs.md states that a file absent on first startup is written with the documented defaults. That holds only
	 * if the written file names every documented key with the value the doc documents, so this table is the doc's list
	 * and not {@link CoWorldConfig#defaults()}: a key the code adds to the file without the doc, or a default that
	 * drifts from the doc, fails here.
	 */
	private static Stream<Arguments> documentedDefaults() {
		return Stream.of(
			Arguments.of("offload_enabled", "true"),
			Arguments.of("require_coworld", "false"),
			Arguments.of("max_sub_servers", "20"),
			Arguments.of("max_ping", "70"),
			Arguments.of("max_ownership_radius", "8"),
			Arguments.of("sync_speed_limit", "10000000"),
			Arguments.of("handshake_hello_timeout_ticks", "100"),
			Arguments.of("ping_probe_timeout_ticks", "100"),
			Arguments.of("high_ping_ticks", "100"),
			Arguments.of("log_level", "normal"),
			Arguments.of("offload_level", "default"),
			Arguments.of("vanilla_player_handover_release_distance", "12"),
			Arguments.of("redstone_takeover_max_chunks", "64"),
			Arguments.of("redstone_claim_radius_chunks", "8"),
			Arguments.of("forward_player_input", "false"),
			Arguments.of("subserver_property_carry", ""),
			Arguments.of("handover_offer_timeout_ticks", "100"),
			Arguments.of("disconnect_grace_ticks", "20"),
			Arguments.of("resend_history_ticks", "200"),
			Arguments.of("resend_history_bytes", "64000000"),
			Arguments.of("disconnect_timeout_ticks", "600"),
			Arguments.of("min_subserver_tps", "20"),
			Arguments.of("subserver_tps_window_ticks", "100"),
			Arguments.of("player_handover_prediction_ticks", "40"),
			Arguments.of("handover_verification_ticks", "0"));
	}

	@ParameterizedTest
	@MethodSource("documentedDefaults")
	void writesEveryDocumentedKeyWithItsDocumentedDefault(String key, String documented) throws Exception {
		CoWorldConfig.load(configDirectory);

		assertEquals(documented, readProperties().getProperty(key));
	}

	@Test
	void reloadsTheFileItWroteToTheDocumentedDefaults() throws Exception {
		CoWorldConfig.load(configDirectory);

		assertEquals(CoWorldConfig.defaults(), CoWorldConfig.load(configDirectory),
			"the file the mod writes has to load back as the defaults it documented, not as a different config");
	}

	/**
	 * {@code offload_enabled} is the master switch configs.md names: on by default, and off means the server declines
	 * offloading rather than failing. The handshake reads the loaded value, so the load is what this proves.
	 */
	@Test
	void writesTheMasterSwitchOnByDefaultAndLoadsItOff() throws Exception {
		CoWorldConfig.load(configDirectory);

		assertEquals("true", readProperties().getProperty("offload_enabled"));

		Files.writeString(configFile(), "offload_enabled=false");

		assertFalse(CoWorldConfig.load(configDirectory).offloadEnabled());
	}

	@Test
	void rejectsAMasterSwitchThatIsNeitherTrueNorFalse() throws Exception {
		Files.writeString(configFile(), "offload_enabled=off");

		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}

	@Test
	void defaultsToTheDocumentedOffloadLevelAndWritesIt() throws Exception {
		assertEquals(OffloadLevel.DEFAULT, CoWorldConfig.defaults().offloadLevel());

		CoWorldConfig.load(configDirectory);

		assertEquals("default", readProperties().getProperty("offload_level"));
	}

	@Test
	void loadsTheMaximumOffloadLevel() throws Exception {
		Files.writeString(configFile(), "offload_level=maximum");

		assertEquals(OffloadLevel.MAXIMUM, CoWorldConfig.load(configDirectory).offloadLevel());
	}

	@Test
	void rejectsAnOffloadLevelTheDocumentationDoesNotName() throws Exception {
		Files.writeString(configFile(), "offload_level=everywhere");

		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}

	/**
	 * configs.md documents the freeze as off by default, because the round trip it depends on is not complete yet. The
	 * flag is read from the file, so the written default and the loaded override are what this proves.
	 */
	@Test
	void writesTheDocumentedPlayerFreezeFlagOff() throws Exception {
		CoWorldConfig.load(configDirectory);

		assertEquals("false", readProperties().getProperty("player_freeze_enabled"));
		assertFalse(CoWorldConfig.defaults().playerFreezeEnabled());
	}

	@Test
	void loadsThePlayerFreezeFlag() throws Exception {
		Files.writeString(configFile(), "player_freeze_enabled=true");

		assertTrue(CoWorldConfig.load(configDirectory).playerFreezeEnabled());
	}

	@Test
	void writesTheDocumentedPositionCorrectionThreshold() throws Exception {
		CoWorldConfig.load(configDirectory);

		assertEquals("0.500", readProperties().getProperty("player_position_correction_threshold"));
		assertEquals(0.5, CoWorldConfig.defaults().playerPositionCorrectionThreshold(), 1e-12);
	}

	@Test
	void acceptsTheDocumentedPositionCorrectionThresholdBounds() throws Exception {
		Files.writeString(configFile(), "player_position_correction_threshold=0.001");
		assertEquals(0.001, CoWorldConfig.load(configDirectory).playerPositionCorrectionThreshold(), 1e-12);

		Files.writeString(configFile(), "player_position_correction_threshold=1000");
		assertEquals(1000.0, CoWorldConfig.load(configDirectory).playerPositionCorrectionThreshold(), 1e-12);
	}

	@Test
	void rejectsAPositionCorrectionThresholdOutsideTheDocumentedBounds() throws Exception {
		Files.writeString(configFile(), "player_position_correction_threshold=0.0009");
		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));

		Files.writeString(configFile(), "player_position_correction_threshold=1000.1");
		assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));
	}
}
