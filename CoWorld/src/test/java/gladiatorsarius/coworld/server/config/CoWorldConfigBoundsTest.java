package gladiatorsarius.coworld.server.config;

import gladiatorsarius.coworld.common.config.OffloadLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.function.ObjLongConsumer;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The bounds the record itself enforces, at the value on each side of them.
 *
 * <p>{@link CoWorldConfig#load} rejects most of these values before the constructor sees them, so the property
 * tests cannot reach the constructor's own checks: a setting that has to be positive is already refused by the
 * property reader, and the record's guard is only the second line of defence. These tests build the record
 * directly, which is the only way to observe that guard.
 */
class CoWorldConfigBoundsTest {
	/** One mutable copy of every component, so a test can change one and build the record from the rest. */
	private static final class Fields {
		boolean offloadEnabled = true;
		boolean requireCoworld = false;
		int maxSubServers = 20;
		int maxPing = 5_000;
		int maxOwnershipRadius = 128;
		long syncSpeedLimit = 1_000_000L;
		int helloTimeoutTicks = 200;
		int pingProbeTimeoutTicks = 100;
		int highPingTicks = 100;
		String logLevel = "normal";
		int vanillaPlayerHandoverReleaseDistance = 12;
		int redstoneTakeoverMaxChunks = 64;
		int handoverOfferTimeoutTicks = 100;
		int disconnectGraceTicks = 20;
		int resendHistoryTicks = 200;
		long resendHistoryBytes = 64_000_000L;
		int disconnectTimeoutTicks = 600;
		int minSubserverTps = 20;
		int subserverTpsWindowTicks = 100;
		int playerHandoverPredictionTicks = 40;
		int handoverVerificationTicks = 0;
		int redstoneClaimRadiusChunks = 8;
		boolean forwardPlayerInput = true;
		List<String> subserverPropertyCarry = List.of();
		boolean playerFreezeEnabled = true;
		double playerPositionCorrectionThreshold = 0.25;
		OffloadLevel offloadLevel = OffloadLevel.DEFAULT;

		CoWorldConfig build() {
			return new CoWorldConfig(offloadEnabled, requireCoworld, maxSubServers, maxPing, maxOwnershipRadius,
				syncSpeedLimit, helloTimeoutTicks, pingProbeTimeoutTicks, highPingTicks, logLevel,
				vanillaPlayerHandoverReleaseDistance, redstoneTakeoverMaxChunks, handoverOfferTimeoutTicks,
				disconnectGraceTicks, resendHistoryTicks, resendHistoryBytes, disconnectTimeoutTicks,
				minSubserverTps, subserverTpsWindowTicks, playerHandoverPredictionTicks, handoverVerificationTicks,
				redstoneClaimRadiusChunks, forwardPlayerInput, subserverPropertyCarry, playerFreezeEnabled,
				playerPositionCorrectionThreshold, offloadLevel);
		}
	}

	private record Bound(String name, ObjLongConsumer<Fields> set, ToLongFunction<CoWorldConfig> read) {
		@Override
		public String toString() {
			return name;
		}
	}

	/** Settings whose guard is {@code value < 0}: zero is the last value the record accepts. */
	private static Stream<Bound> zeroAllowed() {
		return Stream.of(
			new Bound("max_sub_servers", (fields, value) -> fields.maxSubServers = (int) value, CoWorldConfig::maxSubServers),
			new Bound("max_ping", (fields, value) -> fields.maxPing = (int) value, CoWorldConfig::maxPing),
			new Bound("max_ownership_radius", (fields, value) -> fields.maxOwnershipRadius = (int) value,
				CoWorldConfig::maxOwnershipRadius),
			new Bound("sync_speed_limit", (fields, value) -> fields.syncSpeedLimit = value, CoWorldConfig::syncSpeedLimit),
			new Bound("handshake_hello_timeout_ticks", (fields, value) -> fields.helloTimeoutTicks = (int) value,
				CoWorldConfig::helloTimeoutTicks),
			new Bound("ping_probe_timeout_ticks", (fields, value) -> fields.pingProbeTimeoutTicks = (int) value,
				CoWorldConfig::pingProbeTimeoutTicks),
			new Bound("handover_verification_ticks", (fields, value) -> fields.handoverVerificationTicks = (int) value,
				CoWorldConfig::handoverVerificationTicks));
	}

	/** Settings whose guard is {@code value <= 0}: one is the last value the record accepts. */
	private static Stream<Bound> positiveOnly() {
		return Stream.of(
			new Bound("high_ping_ticks", (fields, value) -> fields.highPingTicks = (int) value, CoWorldConfig::highPingTicks),
			new Bound("vanilla_player_handover_release_distance",
				(fields, value) -> fields.vanillaPlayerHandoverReleaseDistance = (int) value,
				CoWorldConfig::vanillaPlayerHandoverReleaseDistance),
			new Bound("redstone_takeover_max_chunks", (fields, value) -> fields.redstoneTakeoverMaxChunks = (int) value,
				CoWorldConfig::redstoneTakeoverMaxChunks),
			new Bound("handover_offer_timeout_ticks", (fields, value) -> fields.handoverOfferTimeoutTicks = (int) value,
				CoWorldConfig::handoverOfferTimeoutTicks),
			new Bound("disconnect_grace_ticks", (fields, value) -> fields.disconnectGraceTicks = (int) value,
				CoWorldConfig::disconnectGraceTicks),
			new Bound("resend_history_ticks", (fields, value) -> fields.resendHistoryTicks = (int) value,
				CoWorldConfig::resendHistoryTicks),
			new Bound("resend_history_bytes", (fields, value) -> fields.resendHistoryBytes = value,
				CoWorldConfig::resendHistoryBytes),
			new Bound("disconnect_timeout_ticks", (fields, value) -> fields.disconnectTimeoutTicks = (int) value,
				CoWorldConfig::disconnectTimeoutTicks),
			new Bound("min_subserver_tps", (fields, value) -> fields.minSubserverTps = (int) value,
				CoWorldConfig::minSubserverTps),
			new Bound("subserver_tps_window_ticks", (fields, value) -> fields.subserverTpsWindowTicks = (int) value,
				CoWorldConfig::subserverTpsWindowTicks),
			new Bound("player_handover_prediction_ticks",
				(fields, value) -> fields.playerHandoverPredictionTicks = (int) value,
				CoWorldConfig::playerHandoverPredictionTicks),
			new Bound("redstone_claim_radius_chunks", (fields, value) -> fields.redstoneClaimRadiusChunks = (int) value,
				CoWorldConfig::redstoneClaimRadiusChunks));
	}

	@ParameterizedTest
	@MethodSource("zeroAllowed")
	void acceptsTheLowestValueOfASettingThatAllowsZero(Bound bound) {
		Fields fields = new Fields();
		bound.set().accept(fields, 0);

		assertEquals(0, bound.read().applyAsLong(fields.build()));
	}

	@ParameterizedTest
	@MethodSource("zeroAllowed")
	void rejectsOneBelowTheLowestValueOfASettingThatAllowsZero(Bound bound) {
		Fields fields = new Fields();
		bound.set().accept(fields, -1);

		assertThrows(IllegalArgumentException.class, fields::build);
	}

	@ParameterizedTest
	@MethodSource("positiveOnly")
	void acceptsTheLowestValueOfASettingThatHasToBePositive(Bound bound) {
		Fields fields = new Fields();
		bound.set().accept(fields, 1);

		assertEquals(1, bound.read().applyAsLong(fields.build()));
	}

	@ParameterizedTest
	@MethodSource("positiveOnly")
	void rejectsZeroOfASettingThatHasToBePositive(Bound bound) {
		Fields fields = new Fields();
		bound.set().accept(fields, 0);

		assertThrows(IllegalArgumentException.class, fields::build);
	}

	@Test
	void rejectsAZeroPositionCorrectionThreshold() {
		Fields fields = new Fields();
		fields.playerPositionCorrectionThreshold = 0.0;

		assertThrows(IllegalArgumentException.class, fields::build);
	}

	@Test
	void acceptsTheSmallestPositionCorrectionThreshold() {
		Fields fields = new Fields();
		fields.playerPositionCorrectionThreshold = Double.MIN_VALUE;

		assertEquals(Double.MIN_VALUE, fields.build().playerPositionCorrectionThreshold());
	}

	@Test
	void rejectsANonFinitePositionCorrectionThreshold() {
		Fields fields = new Fields();
		fields.playerPositionCorrectionThreshold = Double.NaN;

		assertThrows(IllegalArgumentException.class, fields::build);
	}

	@Test
	void rejectsALogLevelTheRecordDoesNotKnow() {
		Fields fields = new Fields();
		fields.logLevel = "verbose";

		assertThrows(IllegalArgumentException.class, fields::build);
	}

	@Test
	void rejectsANullOffloadLevel() {
		Fields fields = new Fields();
		fields.offloadLevel = null;

		assertThrows(IllegalArgumentException.class, fields::build);
	}

	@Test
	void rejectsANullSubserverPropertyCarryList() {
		Fields fields = new Fields();
		fields.subserverPropertyCarry = null;

		assertThrows(IllegalArgumentException.class, fields::build);
	}
}
