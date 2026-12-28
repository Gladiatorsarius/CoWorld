package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerPosition;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

	private static PlayerPosition position(double x) {
		return new PlayerPosition(SESSION, PLAYER, 1L, x, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0f, 0.0f, true);
	}

	/** A target that records what was done to it. */
	private static final class StubTarget implements PlayerPositionApplier.Target {
		private double x;
		private final List<double[]> moves = new ArrayList<>();
		private final List<PlayerPosition> corrections = new ArrayList<>();

		@Override
		public double x() {
			return x;
		}

		@Override
		public double y() {
			return 0.0;
		}

		@Override
		public double z() {
			return 0.0;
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
