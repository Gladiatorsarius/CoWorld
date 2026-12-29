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
}
