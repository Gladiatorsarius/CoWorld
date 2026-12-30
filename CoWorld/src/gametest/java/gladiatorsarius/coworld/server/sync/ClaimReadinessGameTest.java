package gladiatorsarius.coworld.server.sync;

import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.gametest.ClaimRoundGameTest;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.ownership.ClaimRounds;
import gladiatorsarius.coworld.server.ownership.LiveClaimFacts;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * In-game proof of the claim round's readiness seam, which is where the end-to-end chain stopped: the real server
 * ranked its rounds over a live topology and reserved nothing, because the sync coordinator answered "not caught up"
 * for a session whose execution files it had admitted from the client's verified cache.
 *
 * <p>The fixture is the claim round's own: a real band capture fills the topology from blocks placed in a loaded
 * level. What this test adds is the production composition of the facts - the player's session bound in
 * {@link OwnershipSessions}, the accepted radius in {@link SessionManager}, and the coordinator itself as
 * {@link gladiatorsarius.coworld.server.ownership.SessionReadiness} - so the round is asked the same question the
 * chain asks it.
 */
public final class ClaimReadinessGameTest {
	/** The radius the fixture's session is accepted with, inside the fixture's own tracked neighbourhood. */
	private static final int RADIUS = 8;

	@GameTest
	public void aCacheAdmittedSessionIsOfferedTheUnitItStandsIn(GameTestHelper helper) {
		var fixture = ClaimRoundGameTest.fixture(helper);
		var ledger = new OwnershipLedger(10);
		var rounds = new ClaimRounds(ledger,
			new ClaimArbiter(CoWorldDefaults.REDSTONE_TAKEOVER_MAX_CHUNKS, 12), fixture.topology());
		var component = fixture.topology().graph(fixture.dimension()).component(fixture.west());
		var centre = ClaimRoundGameTest.centre(component.chunks());

		// The session the handshake accepted: one id for the ownership spine, the session manager and the sync lane,
		// because the claim round asks all three about it.
		var accepted = new SessionManager(1);
		var sessionId = accepted.acceptSession(RADIUS, RADIUS);
		var playerId = UUID.randomUUID();
		var owned = new OwnershipSessions();
		owned.bind(playerId, sessionId);
		var coordinator = new ServerSyncCoordinator();
		var admission = ServerSyncCoordinator.detachedSession(sessionId, 4L << 20, 32_768);
		coordinator.bindSession(admission);

		var position = new ClaimArbiter.Position(fixture.dimensionId(), centre.x() * 16 + 8.0, centre.z() * 16 + 8.0);
		var facts = new LiveClaimFacts(List.of(standing(playerId, fixture.dimensionId(), position)), owned,
			coordinator, LiveClaimFacts.effective(accepted, RADIUS), livenessSession -> true);
		var seed = new ClaimRounds.Seed(fixture.dimensionId(),
			new ChunkPos(fixture.west().x(), fixture.west().z()));
		long tick = helper.getLevel().getServer().getTickCount();

		// The state the chain was stuck in: the session is accepted, bound and standing in the unit, but its
		// admission has not ended. The round must still be ranked, and must offer nothing.
		var before = rounds.round(tick, true, List.of(seed), facts);
		helper.assertTrue(before.isPresent(), "a round over a resolved component must be ranked, not refused");
		helper.assertTrue(before.get().isEmpty(),
			"a session whose admission has not ended must not be offered a unit, got " + before.get().size());

		// The client's declared cache ends the admission without a transfer. That session is caught up, so the same
		// round must reserve the unit it stands in.
		coordinator.admit(admission);
		var won = rounds.round(tick + 1, true, List.of(seed), facts).orElseThrow(
			() -> helper.assertionException("the round was refused after the admission ended"));
		helper.assertTrue(won.size() == 1,
			"the session the server admitted must be offered the unit it stands in, got " + won.size());
		var unit = won.getFirst().offer().unit();
		helper.assertTrue(unit.chunks().contains(new ChunkPos(fixture.west().x(), fixture.west().z())),
			"the offered unit must carry the fixture's own chunk, got " + unit.chunks());
		helper.succeed();
	}

	/** One standing player, as the live facts sample it: bound to a session, so it is a candidate and not an occupant. */
	private static LiveClaimFacts.Standing standing(UUID playerId, Identifier dimension, ClaimArbiter.Position position) {
		return new LiveClaimFacts.Standing() {
			@Override
			public UUID playerId() {
				return playerId;
			}

			@Override
			public Identifier dimension() {
				return dimension;
			}

			@Override
			public double x() {
				return position.x();
			}

			@Override
			public double z() {
				return position.z();
			}

			@Override
			public boolean modded() {
				return true;
			}
		};
	}
}
