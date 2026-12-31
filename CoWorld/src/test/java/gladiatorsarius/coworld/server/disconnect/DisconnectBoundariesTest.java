package gladiatorsarius.coworld.server.disconnect;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The edges of the disconnect lane: the first tick, the first grace tick, and the last one.
 *
 * <p>Every guard in this lane is a comparison against a tick or a count, and each is off by one in a way that no
 * ordinary test notices: a session that starts its grace at tick 0, a re-read that lands on the same tick as the
 * last one, a grace of one tick. These drive those exact values.
 */
class DisconnectBoundariesTest {
	private static final OwnershipLedger.SubServer SESSION = new OwnershipLedger.SubServer(new UUID(0, 1));
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");

	@Test
	void aGraceOfOneTickIsEnough() {
		HandBackTracker tracker = new HandBackTracker(SESSION, 1);

		assertEquals(HandBackTracker.Phase.ACTIVE, tracker.phase(), "a one-tick grace is a valid configuration");
	}

	@Test
	void aGraceOfZeroTicksIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new HandBackTracker(SESSION, 0));
		assertThrows(IllegalArgumentException.class, () -> new OwnershipReclaimer(0));
	}

	@Test
	void aDisconnectAtTickZeroIsAccepted() {
		HandBackTracker tracker = new HandBackTracker(SESSION, 1);

		tracker.requestDisconnect(SESSION, 0);

		assertEquals(HandBackTracker.Phase.GRACE, tracker.phase());
		assertTrue(tracker.inputsCutOff());
	}

	@Test
	void aReReadOnTheSameTickAsTheLastOneIsStillRead() {
		HandBackTracker tracker = new HandBackTracker(SESSION, 1);
		tracker.requestDisconnect(SESSION, 0);
		tracker.observeCommittedUnits(SESSION, 5, Set.of(unit(1)));

		tracker.observeCommittedUnits(SESSION, 5, Set.of());

		assertEquals(HandBackTracker.Phase.COMPLETE, tracker.phase(),
			"a second read on the same tick is the newer answer, not an old one");
	}

	@Test
	void theFirstTickOfTheGraceDoesNotEndIt() {
		HandBackTracker tracker = new HandBackTracker(SESSION, 3);
		tracker.requestDisconnect(SESSION, 10);

		tracker.observeCommittedUnits(SESSION, 12, Set.of());

		assertEquals(HandBackTracker.Phase.GRACE, tracker.phase());
	}

	@Test
	void theLastTickOfTheGraceEndsIt() {
		HandBackTracker tracker = new HandBackTracker(SESSION, 3);
		tracker.requestDisconnect(SESSION, 10);

		tracker.observeCommittedUnits(SESSION, 13, Set.of());

		assertEquals(HandBackTracker.Phase.COMPLETE, tracker.phase());
	}

	@Test
	void theLaneReportsTheSessionItTracks() {
		OwnershipReclaimer reclaimer = new OwnershipReclaimer(3);
		reclaimer.begin(SESSION, 10);

		assertTrue(reclaimer.tracked(SESSION.sessionId()));
		assertFalse(reclaimer.tracked(new UUID(0, 9)));
		assertEquals(1, reclaimer.trackedSessions());
	}

	@Test
	void aSessionWhoseGraceIsOverIsAnsweredWithWhatItHolds() {
		OwnershipReclaimer reclaimer = new OwnershipReclaimer(3);
		reclaimer.begin(SESSION, 10);

		List<OwnershipReclaimer.Returned> due = reclaimer.tick(13, session -> Map.of(OVERWORLD, List.of(new ChunkPos(1, 1))));

		assertEquals(1, due.size());
		assertFalse(due.getFirst().ownsNothing());
		assertEquals(Set.of(new TransferUnit(OVERWORLD, Set.of(new ChunkPos(1, 1)))), due.getFirst().units());
	}

	private static TransferUnit unit(int chunkX) {
		return new TransferUnit(OVERWORLD, Set.of(new ChunkPos(chunkX, 0)));
	}
}
