package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerOwnershipTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(0, 0);
	private static final ChunkPos EAST = new ChunkPos(1, 0);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(WEST, EAST));
	private static final OwnerRef CHILD = new OwnerRef(new UUID(0L, 0xAA));

	private final List<TransferUnit> retained = new ArrayList<>();
	private final List<TransferUnit> released = new ArrayList<>();
	private final SubServerOwnership ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
		@Override
		public void retain(TransferUnit unit) {
			retained.add(unit);
		}

		@Override
		public void release(TransferUnit unit) {
			released.add(unit);
		}
	});

	@org.junit.jupiter.api.BeforeEach
	void knowsItsSession() {
		ownership.session(CHILD.sessionId());
	}

	@Test
	void aUnitIsOwnedOnlyFromItsCommit() {
		assertTrue(ownership.stopped(3, UNIT));
		assertEquals(OptionalLong.empty(), ownership.generation(UNIT));
		assertTrue(retained.isEmpty(), "a stopped unit is not loaded before its commit");
		assertEquals(Set.of(3L), ownership.pendingAttempts());

		assertTrue(ownership.committed(3, CHILD, 7));

		assertEquals(OptionalLong.of(7), ownership.generation(UNIT));
		assertEquals(Set.of(UNIT), ownership.units());
		assertEquals(List.of(UNIT), retained);
		assertTrue(ownership.pendingAttempts().isEmpty(), "the attempt is spent by its commit");
	}

	@Test
	void aChunkIsThisChildsFailureOnlyAfterItsUnitWasCommitted() {
		// An attempt that was only stopped owns nothing: an install abandoned for one of its chunks ends that attempt
		// and not the child, because nothing was handed over for the real server to reclaim.
		assertTrue(ownership.stopped(3, UNIT));
		assertFalse(ownership.owns(WORLD, WEST), "a unit still being prepared is not this child's to answer for");

		assertTrue(ownership.committed(3, CHILD, 7));

		assertTrue(ownership.owns(WORLD, WEST));
		assertTrue(ownership.owns(WORLD, EAST));
		assertFalse(ownership.owns(WORLD, new ChunkPos(9, 9)), "a chunk in no owned unit is not this child's");
		assertFalse(ownership.owns(Identifier.withDefaultNamespace("the_nether"), WEST),
			"nor is the same chunk in another dimension");
	}

	@Test
	void aCommitNamingTheOtherSubServerDropsTheUnitThisChildLost() {
		// A sub-to-sub handover sends the same commit to both children: the source must not claim what it lost.
		ownership.stopped(3, UNIT);
		ownership.committed(3, CHILD, 7);
		ownership.stopped(4, UNIT);

		assertTrue(ownership.committed(4, new OwnerRef(new UUID(0L, 0xBB)), 8));

		assertEquals(OptionalLong.empty(), ownership.generation(UNIT));
		assertEquals(List.of(UNIT), released);
	}

	@Test
	void aCommitBeforeTheChildKnowsItsSessionIsRefused() {
		var unknown = new SubServerOwnership(new SubServerOwnership.Tickets() {
			@Override
			public void retain(TransferUnit unit) {
				retained.add(unit);
			}

			@Override
			public void release(TransferUnit unit) {
				released.add(unit);
			}
		});
		unknown.stopped(3, UNIT);

		assertFalse(unknown.committed(3, CHILD, 7), "an unattributable commit grants nothing");
		assertTrue(unknown.units().isEmpty());
		assertTrue(retained.isEmpty());
	}

	@Test
	void aDestinationChildTakesTheUnitItsOfferNamed() {
		// The real server sends the stop to the source only, so a destination child has no stopped unit: the offer it
		// prepared under is where the unit the commit names comes from.
		assertTrue(ownership.committed(3, UNIT, CHILD, 7));

		assertEquals(OptionalLong.of(7), ownership.generation(UNIT));
		assertEquals(Set.of(UNIT), ownership.units());
		assertEquals(List.of(UNIT), retained, "and it is loaded, which is what keeps it simulating");
	}

	@Test
	void aCommitForAnAttemptThisChildWasNeverStoppedForIsIgnored() {
		assertFalse(ownership.committed(9, CHILD, 4));

		assertTrue(ownership.units().isEmpty());
		assertTrue(retained.isEmpty());
	}

	@Test
	void anAbortDropsTheAttemptAndOwnsNothing() {
		assertTrue(ownership.stopped(3, UNIT));

		assertTrue(ownership.aborted(3));

		assertFalse(ownership.aborted(3), "an aborted attempt is gone");
		assertTrue(ownership.units().isEmpty());
		assertTrue(retained.isEmpty());
		assertTrue(released.isEmpty(), "nothing was loaded, so nothing is released");
	}

	@Test
	void aCommitNamingTheRealServerHandsTheUnitBack() {
		assertTrue(ownership.stopped(3, UNIT));
		assertTrue(ownership.committed(3, CHILD, 7));
		assertTrue(ownership.stopped(4, UNIT));

		assertTrue(ownership.committed(4, OwnerRef.REAL_SERVER, 8));

		assertEquals(OptionalLong.empty(), ownership.generation(UNIT));
		assertEquals(List.of(UNIT), released);
		assertTrue(ownership.units().isEmpty());
	}

	@Test
	void oneAttemptCannotNameTwoUnits() {
		assertTrue(ownership.stopped(3, UNIT));

		assertFalse(ownership.stopped(3, new TransferUnit(WORLD, Set.of(WEST))));
		assertEquals(Set.of(3L), ownership.pendingAttempts());
	}

	@Test
	void anUnusableGenerationIsRefused() {
		ownership.stopped(3, UNIT);

		assertFalse(ownership.committed(3, CHILD, 0));
		assertFalse(ownership.committed(3, null, 5));

		assertTrue(ownership.units().isEmpty());
		assertEquals(Set.of(3L), ownership.pendingAttempts(), "a refused commit does not spend the attempt");
	}

	@Test
	void anUnusableStopIsRefused() {
		assertFalse(ownership.stopped(0, UNIT));
		assertFalse(ownership.stopped(3, null));
		assertTrue(ownership.pendingAttempts().isEmpty());
	}

	@Test
	void anOwnedChunkIsFoundInsideItsWholeUnit() {
		ownership.session(CHILD.sessionId());
		ownership.stopped(3, UNIT);
		ownership.committed(3, CHILD, 5);

		assertEquals(5, ownership.generationOf(WORLD, EAST).orElseThrow());
		assertTrue(ownership.generationOf(WORLD, new ChunkPos(2, 1)).isEmpty());
		assertTrue(ownership.generationOf(null, EAST).isEmpty());
		assertTrue(ownership.generationOf(WORLD, null).isEmpty());
	}

	@Test
	void oneCaptureNamingAnOlderGenerationDoesNotDropTheClaim() {
		ownership.committed(9L, UNIT, CHILD, 1L);

		assertFalse(ownership.contradicted(WORLD, WEST, 0L, 500L, 3L, 400L),
			"one capture settles nothing: the real server may have been about to commit it");
		assertEquals(1L, ownership.generationOf(WORLD, WEST).orElseThrow(), "the claim stands");
	}

	@Test
	void theSameCaptureTwiceDoesNotDropTheClaim() {
		ownership.committed(9L, UNIT, CHILD, 1L);
		ownership.contradicted(WORLD, WEST, 0L, 500L, 3L, 400L);

		assertFalse(ownership.contradicted(WORLD, WEST, 0L, 500L, 3L, 400L),
			"a queued snapshot drained twice is one capture, and counting it twice would strip a valid claim");
		assertEquals(1L, ownership.generationOf(WORLD, WEST).orElseThrow());
	}

	@Test
	void aCaptureTakenBeforeTheClaimNeverDropsIt() {
		ownership.committed(9L, UNIT, CHILD, 1L);

		// The commit's own boundary is tick 400. A capture at or before it can still be in flight when the commit lands.
		assertFalse(ownership.contradicted(WORLD, WEST, 0L, 400L, 3L, 400L));
		assertFalse(ownership.contradicted(WORLD, WEST, 0L, 399L, 2L, 400L));
		assertFalse(ownership.contradicted(WORLD, WEST, 0L, 399L, 1L, 400L));
		assertEquals(1L, ownership.generationOf(WORLD, WEST).orElseThrow(),
			"nothing taken before the claim is evidence against it, however many of them arrive");
	}

	@Test
	void aSecondDistinctCaptureAfterTheClaimDropsThatChunkOnly() {
		ownership.committed(9L, UNIT, CHILD, 1L);
		ownership.contradicted(WORLD, WEST, 0L, 500L, 3L, 400L);

		assertTrue(ownership.contradicted(WORLD, WEST, 0L, 501L, 4L, 400L),
			"two different captures, both taken after the claim, are the real server naming it again");

		assertTrue(ownership.generationOf(WORLD, WEST).isEmpty(), "the contradicted chunk is no longer claimed");
		assertEquals(0L, ownership.disownedAt(WORLD, WEST).orElse(-1L),
			"the generation the real server named is what its own state is installed at");
		assertEquals(1L, ownership.generationOf(WORLD, EAST).orElseThrow(),
			"the rest of the unit is untouched");
		assertEquals(OptionalLong.of(1L), ownership.generation(UNIT),
			"the unit is still this child's, which is what a hand-back asks");
		assertTrue(ownership.owns(WORLD, WEST),
			"and an abandoned install of that chunk is still this child's failure to report");
		assertTrue(released.isEmpty(), "nothing is unloaded, so no unwritten state is lost");
	}

	@Test
	void aFreshCommitTakesTheContradictedChunkBack() {
		ownership.committed(9L, UNIT, CHILD, 1L);
		ownership.contradicted(WORLD, WEST, 0L, 500L, 3L, 400L);
		ownership.contradicted(WORLD, WEST, 0L, 501L, 4L, 400L);
		assertTrue(ownership.generationOf(WORLD, WEST).isEmpty());

		ownership.committed(10L, UNIT, CHILD, 2L);

		assertEquals(2L, ownership.generationOf(WORLD, WEST).orElseThrow(),
			"the real server naming this child the owner again settles it");
		assertTrue(ownership.disownedAt(WORLD, WEST).isEmpty());
	}

	@Test
	void aSessionIsAcceptedOnceAndRefusedWhenMissing() {
		assertFalse(ownership.session(null));
		assertTrue(ownership.session(CHILD.sessionId()));
		assertEquals(CHILD.sessionId(), ownership.session().orElseThrow());
	}
}
