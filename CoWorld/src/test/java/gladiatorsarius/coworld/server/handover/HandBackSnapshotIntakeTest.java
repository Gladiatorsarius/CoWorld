package gladiatorsarius.coworld.server.handover;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandBackSnapshotIntake.Decision;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class HandBackSnapshotIntakeTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
	private static final ChunkPos WEST = new ChunkPos(-1, 3);
	private static final ChunkPos EAST = new ChunkPos(0, 3);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST, EAST));
	private static final OwnershipLedger.SubServer ALICE = new OwnershipLedger.SubServer(new UUID(0, 1));
	private static final OwnershipLedger.SubServer BOB = new OwnershipLedger.SubServer(new UUID(0, 2));

	private final OwnershipLedger ledger = new OwnershipLedger(10);
	private final HandBackSnapshotIntake intake = new HandBackSnapshotIntake(ledger);

	@Test
	void theSourcesChunkAtTheAttemptGenerationIsAccepted() {
		handBack();

		var verdict = intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, 1024, 101);

		assertTrue(verdict.accepted());
		assertEquals(2, verdict.offer().id(), "the commit took the first offer id");
	}

	@Test
	void aPayloadNamingAnotherSessionIsRefused() {
		handBack();

		assertEquals(Decision.FOREIGN_SESSION,
			intake.chunk(ALICE.sessionId(), BOB.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, 1024, 101).decision());
		assertEquals(Decision.FOREIGN_SESSION,
			intake.chunk(null, ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, 1024, 101).decision());
	}

	@Test
	void aSessionWithoutALiveAttemptWritesNothing() {
		handBack();

		assertEquals(Decision.NO_LIVE_ATTEMPT,
			intake.chunk(BOB.sessionId(), BOB.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, 1024, 101).decision());
	}

	@Test
	void anAttemptThatExpiredNoLongerAuthorizesAWrite() {
		handBack();

		assertEquals(Decision.NO_LIVE_ATTEMPT,
			intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, 1024, 111).decision());
	}

	@Test
	void aChunkOutsideTheAttemptsUnitIsRefused() {
		handBack();

		assertEquals(Decision.NOT_A_MEMBER,
			intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, 40, 40, 1, 1024, 101).decision());
		assertEquals(Decision.NOT_A_MEMBER,
			intake.chunk(ALICE.sessionId(), ALICE.sessionId(), NETHER, WEST.x(), WEST.z(), 1, 1024, 101).decision());
	}

	@Test
	void aGenerationTheAttemptDidNotRecordIsRefused() {
		handBack();

		assertEquals(Decision.WRONG_GENERATION,
			intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 2, 1024, 101).decision());
	}

	@Test
	void aSessionCannotSpendMoreThanItsUnitsOwnSize() {
		handBack();
		int limit = SnapshotPackets.SNAPSHOT_LIMIT;

		assertTrue(intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, limit, 101)
			.accepted());
		assertTrue(intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, EAST.x(), EAST.z(), 1, 4, limit, 101)
			.accepted());

		assertEquals(Decision.OVER_BUDGET,
			intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, EAST.x(), EAST.z(), 1, 4, 1, 101).decision());
	}

	@Test
	void aPartWithAnImpossibleCountIsRefused() {
		handBack();

		assertEquals(Decision.NOT_A_MEMBER,
			intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, 0, 1024, 101).decision());
		assertEquals(Decision.NOT_A_MEMBER, intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(),
			WEST.z(), 1, SnapshotPackets.MAX_PARTS + 1, 1024, 101).decision());
	}

	@Test
	void anAcceptedPayloadWithoutBytesIsRefused() {
		handBack();

		assertEquals(Decision.NOT_A_MEMBER,
			intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, 0, 101).decision());
	}

	@Test
	void forgettingASessionGivesItsBudgetBack() {
		handBack();
		int limit = SnapshotPackets.SNAPSHOT_LIMIT;
		assertTrue(intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, limit, 101)
			.accepted());
		assertTrue(intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, EAST.x(), EAST.z(), 1, limit, 101)
			.accepted());

		intake.forget(ALICE.sessionId());

		assertTrue(intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, limit, 101)
			.accepted(), "the budget starts again after the attempt ended");
	}

	@Test
	void clearingForgetsEveryBudget() {
		handBack();
		int limit = SnapshotPackets.SNAPSHOT_LIMIT;
		intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, limit, 101);
		intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, EAST.x(), EAST.z(), 1, limit, 101);

		intake.clear();

		assertFalse(intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, 1, 101)
			.decision() == Decision.OVER_BUDGET);
	}

	/** Commits the unit to ALICE, then opens the hand-back attempt ALICE to the real server at tick 100. */
	private void handBack() {
		commitToAlice();
		assertTrue(ledger.offer(UNIT, ALICE, OwnershipLedger.RealServer.INSTANCE, 100).isPresent());
	}

	private void commitToAlice() {
		var out = ledger.offer(UNIT, OwnershipLedger.RealServer.INSTANCE, ALICE, 10).orElseThrow();
		var ready = new OwnershipLedger.Boundary(Map.of(WEST, new OwnershipLedger.Frontier(30, 11),
			EAST, new OwnershipLedger.Frontier(30, 11)));
		var stopped = new OwnershipLedger.FinalState(Map.of(WEST, 34L, EAST, 34L),
			new OwnershipLedger.Boundary(Map.of(WEST, new OwnershipLedger.Frontier(35, 14),
				EAST, new OwnershipLedger.Frontier(35, 14))), new UUID(0, 3));
		assertTrue(ledger.ready(out, ALICE, ready, 10));
		assertTrue(ledger.requestStop(out, true, 10));
		assertTrue(ledger.sourceStopped(out, OwnershipLedger.RealServer.INSTANCE, stopped, 11));
		assertTrue(ledger.destinationInstalled(out, ALICE, stopped, 12).isPresent());
	}
}
