package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.ownership.ClaimRounds;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Facts;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Seed;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.UUID;

/**
 * In-game proof of the claim round's completeness rule against the server's own capture path: a unit whose seam is
 * still queued for a band capture is held out of the round, and the same round offers it once that capture has
 * visited the seam.
 *
 * <p>This is the rule that replaced a whole-queue gate. The round used to be ranked only on a tick whose capture queue
 * had drained, and on a real world it never drained: a tracked area of a few hundred chunks holds thousands of
 * boundaries, the driver reads four a tick, and a moving player keeps marking more. The round then stopped for good
 * and no unit was ever offered, which is where the end-to-end chain sat with {@code offers=0}. Holding back only the
 * components that touch a queued seam keeps the same guarantee per unit without starving the round.
 */
public final class ClaimRoundPendingGameTest {
	/** Passes the fixture allows its own capture to drain, as the shared fixture does. */
	private static final int DRAIN_PASSES = 200;
	/** The radius the claimant stands inside the fixture's own tracked neighbourhood with. */
	private static final int RADIUS = 8;

	@GameTest
	public void aQueuedSeamHoldsItsUnitOutOfTheRound(GameTestHelper helper) {
		var fixture = ClaimRoundGameTest.fixture(helper);
		var rounds = rounds(fixture);
		var claimant = claimant(fixture);
		var seed = seed(fixture);
		long tick = helper.getLevel().getServer().getTickCount();

		// A change inside one of the unit's bands queues its seam. The driver has not read it since, so the join
		// across that seam is not known and the unit that touches it is not ranked on the graph beside it.
		fixture.driver().markDirty(fixture.dimension(), fixture.boundary());
		var held = rounds.round(tick, true, List.of(seed), new FixedFacts(claimant));

		helper.assertTrue(held.isEmpty(), "a unit whose seam is queued for capture must not be offered, got " + held);
		helper.assertTrue(rounds.measure().pending() == 1,
			"the round must name the held-back component, got " + rounds.measure());
		helper.succeed();
	}

	@GameTest
	public void theRoundOffersTheUnitOnceTheDriverVisitsItsQueuedSeam(GameTestHelper helper) {
		var fixture = ClaimRoundGameTest.fixture(helper);
		var rounds = rounds(fixture);
		var claimant = claimant(fixture);
		var seed = seed(fixture);
		MinecraftServer server = helper.getLevel().getServer();
		long tick = server.getTickCount();
		var facts = new FixedFacts(claimant);

		fixture.driver().markDirty(fixture.dimension(), fixture.boundary());
		var held = rounds.round(tick, true, List.of(seed), facts);
		helper.assertTrue(held.isEmpty(), "the queued seam must hold the unit back first, got " + held);

		// The driver's own tick is the only thing that visits the seam, exactly as the server's capture pass is in a
		// running game. Both bands are still current, so the visit reads nothing and the boundary keeps its verdict.
		for (int pass = 0; pass < DRAIN_PASSES && fixture.driver().queued() > 0; pass++) {
			fixture.driver().tick(server);
		}
		helper.assertTrue(fixture.driver().queued() == 0,
			"the driver left " + fixture.driver().queued() + " boundaries queued");
		var won = rounds.round(tick + 1, true, List.of(seed), facts)
			.orElseThrow(() -> helper.assertionException("the round was refused after the visit"));

		helper.assertTrue(won.size() == 1,
			"the unit must be offered once its seam has been visited, got " + won.size());
		helper.assertTrue(won.getFirst().offer().unit().chunks().contains(
				new ChunkPos(fixture.west().x(), fixture.west().z())),
			"the offered unit must carry the fixture's own chunk, got " + won.getFirst().offer().unit().chunks());
		helper.assertTrue(rounds.measure().pending() == 0,
			"nothing is held back after the visit, got " + rounds.measure());
		helper.succeed();
	}

	private static ClaimRounds rounds(ClaimRoundGameTest.Fixture fixture) {
		return new ClaimRounds(new OwnershipLedger(10),
			new ClaimArbiter(CoWorldDefaults.REDSTONE_TAKEOVER_MAX_CHUNKS, 12), fixture.topology());
	}

	/** A claimant standing in the middle of the unit the fixture's dust line joins, well inside its radius. */
	private static Claimant claimant(ClaimRoundGameTest.Fixture fixture) {
		var component = fixture.topology().graph(fixture.dimension()).component(fixture.west());
		var centre = ClaimRoundGameTest.centre(component.chunks());
		return new Claimant(UUID.randomUUID(), UUID.randomUUID(),
			new Position(fixture.dimensionId(), centre.x() * 16 + 8.0, centre.z() * 16 + 8.0), RADIUS, true, true);
	}

	private static Seed seed(ClaimRoundGameTest.Fixture fixture) {
		return new Seed(fixture.dimensionId(), new ChunkPos(fixture.west().x(), fixture.west().z()));
	}

	/** A round's facts held fixed, so the test checks the completeness rule rather than the sync lane. */
	private record FixedFacts(Claimant claimant) implements Facts {
		@Override
		public List<Claimant> candidates() {
			return List.of(claimant);
		}

		@Override
		public boolean caughtUp(UUID sessionId, TransferUnit unit) {
			return claimant.sessionId().equals(sessionId);
		}

		@Override
		public boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member) {
			return false;
		}

		@Override
		public Position ownerPosition(UUID sessionId) {
			return claimant.position();
		}
	}
}
