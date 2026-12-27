package gladiatorsarius.coworld.server.disconnect;

import static gladiatorsarius.coworld.server.disconnect.HandBackTracker.Phase.ACTIVE;
import static gladiatorsarius.coworld.server.disconnect.HandBackTracker.Phase.COMPLETE;
import static gladiatorsarius.coworld.server.disconnect.HandBackTracker.Phase.GRACE;
import static gladiatorsarius.coworld.server.disconnect.HandBackTracker.Phase.RECOVERY;
import static gladiatorsarius.coworld.server.disconnect.HandBackTracker.Phase.RETURNING;
import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Boundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class HandBackTrackerTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(-1, 3);
	private static final TransferUnit FIRST = new TransferUnit(WORLD, Set.of(WEST));
	private static final TransferUnit SECOND = new TransferUnit(WORLD, Set.of(new ChunkPos(0, 3)));
	private static final SubServer SESSION = new SubServer(new UUID(0, 1));
	private static final SubServer REJOIN = new SubServer(new UUID(0, 2));
	private final HandBackTracker tracker = new HandBackTracker(SESSION, 20);

	@Test
	void cutsInputImmediatelyForTheAcceptedSession() {
		assertFalse(tracker.inputsCutOff());

		tracker.requestDisconnect(SESSION, 100);

		assertTrue(tracker.inputsCutOff());
		assertEquals(GRACE, tracker.phase());
	}

	@Test
	void graceEndsAtTheConfiguredTickWithoutRestartingOnDuplicateDisconnect() {
		var shortGrace = new HandBackTracker(SESSION, 3);
		shortGrace.requestDisconnect(SESSION, 100);
		shortGrace.requestDisconnect(SESSION, 102);
		shortGrace.observeCommittedUnits(SESSION, 102, Set.of(FIRST));
		assertEquals(GRACE, shortGrace.phase());

		shortGrace.observeCommittedUnits(SESSION, 103, Set.of(FIRST));

		assertEquals(RETURNING, shortGrace.phase());
		assertEquals(Set.of(FIRST), shortGrace.remainingUnits());
	}

	@Test
	void emptyOwnershipDoesNotConfirmBeforeGraceEnds() {
		tracker.requestDisconnect(SESSION, 100);
		tracker.observeCommittedUnits(SESSION, 119, Set.of());
		assertEquals(GRACE, tracker.phase());

		tracker.observeCommittedUnits(SESSION, 120, Set.of());

		assertEquals(COMPLETE, tracker.phase());
	}

	@Test
	void aUnitCommittedDuringGraceMustBeHandedBackToo() {
		tracker.requestDisconnect(SESSION, 100);
		tracker.observeCommittedUnits(SESSION, 110, Set.of(FIRST));

		tracker.observeCommittedUnits(SESSION, 120, Set.of(FIRST, SECOND));

		assertEquals(Set.of(FIRST, SECOND), tracker.remainingUnits());
	}

	@Test
	void completionRequiresLossOfEveryCommittedUnit() {
		tracker.requestDisconnect(SESSION, 100);
		tracker.observeCommittedUnits(SESSION, 120, Set.of(FIRST, SECOND));
		tracker.observeCommittedUnits(SESSION, 121, Set.of(SECOND));
		assertEquals(RETURNING, tracker.phase());
		assertEquals(Set.of(SECOND), tracker.remainingUnits());

		tracker.observeCommittedUnits(SESSION, 122, Set.of());

		assertEquals(COMPLETE, tracker.phase());
		assertTrue(tracker.remainingUnits().isEmpty());
	}

	@Test
	void expiredAttemptLeavesCommittedWorkOutstandingUntilRetryCommits() {
		var ledger = new OwnershipLedger(10);
		var inbound = ledger.offer(FIRST, INSTANCE, SESSION, 90).orElseThrow();
		commit(ledger, inbound, 91, 1);
		tracker.requestDisconnect(SESSION, 100);
		observeFirst(ledger, 120);
		var firstAttempt = ledger.offer(FIRST, SESSION, INSTANCE, 120).orElseThrow();
		stop(ledger, firstAttempt, 121, 2);
		observeFirst(ledger, 121);
		assertEquals(RETURNING, tracker.phase());

		assertEquals(firstAttempt, ledger.expire(130).getFirst().offer());
		observeFirst(ledger, 130);
		assertEquals(RETURNING, tracker.phase());
		assertEquals(Set.of(FIRST), tracker.remainingUnits());

		assertTrue(ledger.abortApplied(firstAttempt, SESSION));
		var retry = ledger.offer(FIRST, SESSION, INSTANCE, 131).orElseThrow();
		commit(ledger, retry, 132, 3);
		observeFirst(ledger, 132);

		assertEquals(COMPLETE, tracker.phase());
	}

	@Test
	void cleanHandBackHasNoOverallDeadline() {
		tracker.requestDisconnect(SESSION, 100);
		tracker.observeCommittedUnits(SESSION, 120, Set.of(FIRST));

		tracker.observeCommittedUnits(SESSION, Long.MAX_VALUE, Set.of(FIRST));

		assertEquals(RETURNING, tracker.phase());
		assertEquals(Set.of(FIRST), tracker.remainingUnits());
	}

	@Test
	void lostConnectionDuringGraceUsesRecovery() {
		tracker.requestDisconnect(SESSION, 100);

		tracker.connectionLost(SESSION);

		assertEquals(RECOVERY, tracker.phase());
	}

	@Test
	void lostConnectionDuringHandBackCannotLaterLookClean() {
		tracker.requestDisconnect(SESSION, 100);
		tracker.observeCommittedUnits(SESSION, 120, Set.of(FIRST));
		tracker.connectionLost(SESSION);

		tracker.observeCommittedUnits(SESSION, 121, Set.of());

		assertEquals(RECOVERY, tracker.phase());
		assertEquals(Set.of(FIRST), tracker.remainingUnits());
	}

	@Test
	void finalDisconnectDoesNotUndoConfirmedCompletion() {
		tracker.requestDisconnect(SESSION, 100);
		tracker.observeCommittedUnits(SESSION, 120, Set.of());

		tracker.connectionLost(SESSION);

		assertEquals(COMPLETE, tracker.phase());
	}

	@Test
	void anotherSessionCannotRequestDisconnect() {
		tracker.requestDisconnect(REJOIN, 100);

		assertEquals(ACTIVE, tracker.phase());
		assertFalse(tracker.inputsCutOff());
	}

	@Test
	void anotherSessionCannotConfirmOwnershipLoss() {
		tracker.requestDisconnect(SESSION, 100);
		tracker.observeCommittedUnits(SESSION, 120, Set.of(FIRST));

		tracker.observeCommittedUnits(REJOIN, 121, Set.of());

		assertEquals(RETURNING, tracker.phase());
		assertEquals(Set.of(FIRST), tracker.remainingUnits());
	}

	@Test
	void anotherSessionCannotTriggerRecovery() {
		tracker.requestDisconnect(SESSION, 100);

		tracker.connectionLost(REJOIN);

		assertEquals(GRACE, tracker.phase());
	}

	@Test
	void olderOwnershipObservationCannotConfirmOwnershipLoss() {
		tracker.requestDisconnect(SESSION, 100);
		tracker.observeCommittedUnits(SESSION, 130, Set.of(FIRST));

		tracker.observeCommittedUnits(SESSION, 129, Set.of());

		assertEquals(RETURNING, tracker.phase());
		assertEquals(Set.of(FIRST), tracker.remainingUnits());
	}

	@Test
	void callerCannotMutateOutstandingWork() {
		tracker.requestDisconnect(SESSION, 100);
		var owned = new HashSet<>(Set.of(FIRST));
		tracker.observeCommittedUnits(SESSION, 120, owned);

		owned.clear();

		assertEquals(Set.of(FIRST), tracker.remainingUnits());
		assertThrows(UnsupportedOperationException.class, () -> tracker.remainingUnits().remove(FIRST));
	}

	@Test
	void rejectsNonPositiveGrace() {
		assertThrows(IllegalArgumentException.class, () -> new HandBackTracker(SESSION, 0));
	}

	private void observeFirst(OwnershipLedger ledger, long now) {
		var owner = ledger.ownership(WORLD, WEST).owner();
		tracker.observeCommittedUnits(SESSION, now, SESSION.equals(owner) ? Set.of(FIRST) : Set.of());
	}

	private static void commit(OwnershipLedger ledger, Offer offer, long now, long tick) {
		var stopped = stop(ledger, offer, now, tick);
		assertTrue(ledger.destinationInstalled(offer, offer.destination(), stopped, now).isPresent());
	}

	private static FinalState stop(OwnershipLedger ledger, Offer offer, long now, long tick) {
		var ready = new Boundary(Map.of(WEST, new Frontier(tick - 1, 0)));
		var stopped = new FinalState(Map.of(WEST, tick - 1), new Boundary(Map.of(WEST, new Frontier(tick, 0))),
				new UUID(0, tick));
		assertTrue(ledger.ready(offer, offer.destination(), ready, now));
		assertTrue(ledger.requestStop(offer, true, now));
		assertTrue(ledger.sourceStopped(offer, offer.source(), stopped, now));
		return stopped;
	}
}
