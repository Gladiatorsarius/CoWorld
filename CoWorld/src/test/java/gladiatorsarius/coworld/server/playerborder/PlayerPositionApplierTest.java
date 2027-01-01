package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerPosition;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerPositionApplierTest {
	private static final UUID PLAYER = new UUID(0, 601);
	private static final UUID SESSION = new UUID(0, 602);

	private final StubTarget target = new StubTarget();

	@Test
	void aSmallDriftMovesThePlayerWithoutCorrectingTheClient() {
		target.x = 0.0;
		var applier = new PlayerPositionApplier(target);

		var result = applier.accept(position(0.2));

		assertEquals(PlayerPositionApplier.Result.MOVED, result, "a client that had not drifted was corrected");
		assertTrue(target.corrections.isEmpty(), "a correction went out for a drift inside the threshold");
		assertEquals(1, target.moves.size());
		assertEquals(0.2, target.moves.get(0)[0]);
	}

	@Test
	void aLargeDriftCorrectsTheClient() {
		target.x = 0.0;
		var applier = new PlayerPositionApplier(target);

		var result = applier.accept(position(5.0));

		assertEquals(PlayerPositionApplier.Result.MOVED_AND_CORRECTED, result, "a drifted client was left uncorrected");
		assertEquals(1, target.corrections.size(), "the client was corrected more than once for one position");
		assertTrue(target.moves.isEmpty(), "the player was moved twice: once silently and once by the correction");
	}

	@Test
	void theThresholdIsTheBoundary() {
		target.x = 0.0;
		var applier = new PlayerPositionApplier(target, 2.0);

		assertEquals(PlayerPositionApplier.Result.MOVED, applier.accept(position(2.0)),
			"a drift exactly at the threshold was corrected");
		// The client has not moved since: what it predicted is still where it was, so the next position is measured
		// from there rather than from the last one applied.
		target.x = 0.0;
		assertEquals(PlayerPositionApplier.Result.MOVED_AND_CORRECTED, applier.accept(position(2.01)),
			"a drift past the threshold was not corrected");
	}

	@Test
	void aZeroThresholdIsAcceptedAndANegativeOneIsNot() {
		assertNotNull(new PlayerPositionApplier(target, 0.0));
		assertThrows(IllegalArgumentException.class, () -> new PlayerPositionApplier(target, -0.1));
	}

	@Test
	void aDriftIsMeasuredOnEveryAxis() {
		target.x = 10.0;
		target.y = 20.0;
		target.z = 30.0;
		var applier = new PlayerPositionApplier(target, 5.0);

		assertEquals(PlayerPositionApplier.Result.MOVED, applier.accept(position(8.0, 18.0, 28.0)),
			"a drift of twelve blocks, three on each axis, was corrected against a threshold of five");
	}

	@Test
	void aDriftIsTheSumOfAllThreeAxes() {
		target.x = 10.0;
		target.y = 20.0;
		target.z = 30.0;
		var applier = new PlayerPositionApplier(target, 2.0);

		assertEquals(PlayerPositionApplier.Result.MOVED_AND_CORRECTED, applier.accept(position(12.0, 22.0, 30.0)),
			"eight squared blocks on two axes were not past a threshold of four");
		target.x = 10.0;
		target.y = 20.0;
		target.z = 30.0;
		assertEquals(PlayerPositionApplier.Result.MOVED_AND_CORRECTED, applier.accept(position(10.0, 22.0, 32.0)),
			"eight squared blocks on the other two axes were not past a threshold of four");
	}

	private static PlayerPosition position(double x) {
		return position(x, 0.0, 0.0);
	}

	private static PlayerPosition position(double x, double y, double z) {
		return new PlayerPosition(SESSION, PLAYER, 1L, x, y, z, 0.0f, 0.0f);
	}

	/** A target that records what was done to it. */
	private static final class StubTarget implements PlayerPositionApplier.Target {
		private double x;
		private double y;
		private double z;
		private final List<double[]> moves = new ArrayList<>();
		private final List<PlayerPosition> corrections = new ArrayList<>();

		@Override
		public double x() {
			return x;
		}

		@Override
		public double y() {
			return y;
		}

		@Override
		public double z() {
			return z;
		}

		@Override
		public void moveTo(double x, double y, double z, float yaw, float pitch) {
			this.x = x;
			moves.add(new double[] {x, y, z});
		}

		@Override
		public void correct(PlayerPosition position) {
			corrections.add(position);
		}
	}
}
