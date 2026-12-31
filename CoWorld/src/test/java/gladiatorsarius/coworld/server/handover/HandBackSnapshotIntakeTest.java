package gladiatorsarius.coworld.server.handover;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandBackSnapshotAssembly.Result;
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
	private static final byte[] STATE = {1, 2, 3, 4};

	private final OwnershipLedger ledger = new OwnershipLedger(10);
	private final HandBackSnapshotIntake intake = new HandBackSnapshotIntake(ledger);

	@Test
	void theSourcesChunkAtTheAttemptGenerationIsAcceptedAndBuffered() {
		handBack();

		var verdict = intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 40, 20, 1,
			STATE, 101);

		assertTrue(verdict.accepted());
		assertEquals(2, verdict.offer().id(), "the commit took the first offer id");
		assertEquals(Result.COMPLETE, verdict.stored());
		assertTrue(verdict.complete());
		var assembled = intake.assembly().take(verdict.offer(), OVERWORLD, WEST.x(), WEST.z());
		assertNotNull(assembled);
		assertEquals(40, assembled.completedTick());
		assertEquals(20, assembled.version());
		assertEquals(1, assembled.generation());
		assertEquals(4, assembled.canonical().length);
		assertNull(intake.assembly().take(verdict.offer(), OVERWORLD, WEST.x(), WEST.z()),
			"the seam takes a member exactly once");
	}

	@Test
	void partsAssembleIntoOneCompleteMember() {
		handBack();

		var first = intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 0, 2, 40, 20, 1,
			new byte[] {1, 2}, 101);
		assertTrue(first.accepted());
		assertEquals(Result.STORED, first.stored());
		assertFalse(first.complete());
		var second = intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, 2, 40, 20, 1,
			new byte[] {3}, 101);
		assertEquals(Result.COMPLETE, second.stored());

		var assembled = intake.assembly().take(second.offer(), OVERWORLD, WEST.x(), WEST.z());
		assertEquals(3, assembled.canonical().length);
		assertEquals(1, assembled.canonical()[0]);
		assertEquals(3, assembled.canonical()[2]);
	}

	@Test
	void aRepeatedPartIsRefusedAndChangesNothing() {
		handBack();
		intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 0, 2, 40, 20, 1, STATE, 101);

		var repeat = intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 0, 2, 40, 20, 1,
			STATE, 101);

		assertEquals(Result.DUPLICATE_PART, repeat.stored());
		assertFalse(repeat.complete());
	}

	@Test
	void aPartWithAnotherBoundaryIsRefused() {
		handBack();
		intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 0, 2, 40, 20, 1, STATE, 101);

		var mixed = intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 1, 2, 41, 21, 1,
			STATE, 101);

		assertEquals(Result.MIXED_BOUNDARY, mixed.stored());
	}

	@Test
	void aPayloadNamingAnotherSessionIsRefused() {
		handBack();

		assertEquals(Decision.FOREIGN_SESSION, intake.chunk(ALICE.sessionId(), BOB.sessionId(), OVERWORLD, WEST.x(),
			WEST.z(), 40, 20, 1, STATE, 101).decision());
		assertEquals(Decision.FOREIGN_SESSION, intake.chunk(null, ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 40,
			20, 1, STATE, 101).decision());
	}

	@Test
	void aSessionWithoutALiveAttemptWritesNothing() {
		handBack();

		assertEquals(Decision.NO_LIVE_ATTEMPT, intake.chunk(BOB.sessionId(), BOB.sessionId(), OVERWORLD, WEST.x(),
			WEST.z(), 40, 20, 1, STATE, 101).decision());
	}

	@Test
	void anAttemptThatExpiredNoLongerAuthorizesAWrite() {
		handBack();

		assertEquals(Decision.NO_LIVE_ATTEMPT, intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(),
			WEST.z(), 40, 20, 1, STATE, 111).decision());
	}

	@Test
	void aChunkOutsideTheAttemptsUnitIsRefused() {
		handBack();

		assertEquals(Decision.NOT_A_MEMBER, intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, 40, 40, 40,
			20, 1, STATE, 101).decision());
		assertEquals(Decision.NOT_A_MEMBER, intake.chunk(ALICE.sessionId(), ALICE.sessionId(), NETHER, WEST.x(), WEST.z(),
			40, 20, 1, STATE, 101).decision());
	}

	@Test
	void aBoundaryBehindWhatTheServerAlreadyInstalledIsRefused() {
		handBack();

		// The commit installed tick 35 at version 14, so a member at 30/11 would roll the chunk back.
		assertEquals(Decision.WRONG_BOUNDARY, intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(),
			WEST.z(), 30, 11, 1, STATE, 101).decision());
		assertTrue(intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 35, 14, 1, STATE,
			101).accepted(), "the installed frontier itself is not behind it");
	}

	@Test
	void aPartBehindTheInstalledFrontierIsRefusedToo() {
		handBack();

		assertEquals(Decision.WRONG_BOUNDARY, intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, EAST.x(),
			EAST.z(), 0, 2, 30, 11, 1, STATE, 101).decision());
	}

	@Test
	void aGenerationTheAttemptDidNotRecordIsRefused() {
		handBack();

		assertEquals(Decision.WRONG_GENERATION, intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(),
			WEST.z(), 40, 20, 2, STATE, 101).decision());
	}

	@Test
	void aSessionCannotSpendMoreThanItsUnitsOwnSize() {
		handBack();
		int limit = SnapshotPackets.SNAPSHOT_LIMIT;
		var large = new byte[limit];

		// A member travels twice, at two boundaries: its preparation while the source still ticks, and the state at the
		// completed tick the stop named. Both are whole states of that member, not a repeat of one.
		for (int state = 0; state < HandBackSnapshotIntake.STATES_PER_MEMBER; state++) {
			long tick = 40 + state;
			long version = 20 + state;
			assertTrue(intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), tick, version,
				1, large, 101).accepted());
			assertTrue(intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, EAST.x(), EAST.z(), tick, version,
				1, large, 101).accepted());
		}

		assertEquals(Decision.OVER_BUDGET, intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, EAST.x(),
			EAST.z(), 42, 22, 1, STATE, 101).decision());
	}

	@Test
	void aPartWithAnImpossibleCountIsRefused() {
		handBack();

		assertEquals(Decision.NOT_A_MEMBER, intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(),
			WEST.z(), 0, 0, 40, 20, 1, STATE, 101).decision());
		assertEquals(Decision.NOT_A_MEMBER, intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(),
			WEST.z(), 0, SnapshotPackets.MAX_PARTS + 1, 40, 20, 1, STATE, 101).decision());
		assertEquals(Decision.NOT_A_MEMBER, intake.part(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(),
			WEST.z(), 2, 2, 40, 20, 1, STATE, 101).decision());
	}

	@Test
	void aPayloadWithoutBytesIsRefused() {
		handBack();

		assertEquals(Decision.NOT_A_MEMBER, intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(),
			WEST.z(), 40, 20, 1, new byte[0], 101).decision());
	}

	@Test
	void forgettingASessionDropsItsBufferAndGivesItsBudgetBack() {
		handBack();
		int limit = SnapshotPackets.SNAPSHOT_LIMIT;
		var large = new byte[limit];
		var verdict = intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 40, 20, 1, large,
			101);
		assertTrue(intake.assembly().holding(verdict.offer(), OVERWORLD, WEST.x(), WEST.z()));

		intake.forget(ALICE.sessionId());

		assertFalse(intake.assembly().holding(verdict.offer(), OVERWORLD, WEST.x(), WEST.z()));
		assertTrue(intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 40, 20, 1, large,
			101).accepted(), "the budget starts again after the attempt ended");
	}

	@Test
	void clearingForgetsEveryBuffer() {
		handBack();
		var verdict = intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 40, 20, 1, STATE,
			101);

		intake.clear();

		assertFalse(intake.assembly().holding(verdict.offer(), OVERWORLD, WEST.x(), WEST.z()));
	}

	/** Commits the unit to ALICE, then opens the hand-back attempt ALICE to the real server at tick 100. */
	@Test
	void aConsolidationAttemptsOwnOfferPassesTheSameGate() {
		handBack();
		// The offer is long past its own timeout here, so the ordinary path cannot see it: only the provider the
		// consolidation coordinator supplies can name it, and it has to pass the same unit, generation and budget checks.
		int far = 100_000;
		assertEquals(Decision.NO_LIVE_ATTEMPT, intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD,
			WEST.x(), WEST.z(), 40, 20, 1, STATE, far).decision(), "the ordinary path sees no live attempt");
		intake.consolidation((session, dimension, chunk, generation, now) -> {
			if (!session.equals(ALICE.sessionId()) || !dimension.equals(OVERWORLD)) return java.util.Optional.empty();
			return ledger.liveAttempts(ALICE, 100).stream()
				.filter(offer -> offer.unit().chunks().contains(chunk))
				.findFirst();
		});

		var verdict = intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, WEST.x(), WEST.z(), 40, 20, 1,
			STATE, far);

		assertTrue(verdict.accepted(), "a consolidation attempt's own offer admits its member");
		assertEquals(Result.COMPLETE, verdict.stored());
		var wrongGeneration = intake.chunk(ALICE.sessionId(), ALICE.sessionId(), OVERWORLD, EAST.x(), EAST.z(), 40, 20,
			2, STATE, far);
		assertEquals(Decision.WRONG_GENERATION, wrongGeneration.decision(), "the generation is checked the same way");
	}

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
