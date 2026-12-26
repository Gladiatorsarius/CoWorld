package gladiatorsarius.coworld.common.sync;

import java.util.UUID;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Admission.ALREADY_APPLIED;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Admission.ALREADY_BUFFERED;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Admission.BUFFERED;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Admission.INVALID_BOUNDARY;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Admission.OVERFLOW;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Admission.READY;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Admission.WRONG_SCOPE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkDeltaReceiverTest {
	private static final UUID BASELINE = new UUID(0, 1);
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos CHUNK = new ChunkPos(-1, 2);
	private static final ChunkCatchUp.Scope SCOPE = new ChunkCatchUp.Scope(BASELINE, WORLD, CHUNK, 3);
	private static final ChunkCatchUp.Boundary SNAPSHOT = new ChunkCatchUp.Boundary(20, 4);

	private static ChunkCatchUp.Delta delta(long completedTick, long baseVersion, long version) {
		return new ChunkCatchUp.Delta(SCOPE, baseVersion, new ChunkCatchUp.Boundary(completedTick, version));
	}

	@Test
	void defaultsMatchTheDocumentedResendWindow() {
		assertEquals(200, ChunkDeltaReceiver.DEFAULT_BUFFERED_RECORDS);
		assertEquals(64_000_000L, ChunkDeltaReceiver.DEFAULT_BUFFERED_BYTES);
	}

	@Test
	void laterArrivalIsRetainedWithoutAdvancingTheBoundary() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);

		assertEquals(BUFFERED, receiver.offer(delta(26, 5, 6), 10));
		assertEquals(SNAPSHOT, receiver.applied());
		assertEquals(1, receiver.bufferedRecords());
		assertEquals(10, receiver.bufferedBytes());
		assertFalse(receiver.ready());
	}

	@Test
	void contiguousRecordIsReadyAndAppliesOnlyWhenReported() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var next = delta(21, 4, 5);

		assertEquals(READY, receiver.offer(next, 10));
		assertEquals(SNAPSHOT, receiver.applied());
		// A record that continues the boundary is applied now, not retained behind a gap.
		assertEquals(0, receiver.bufferedRecords());
		assertFalse(receiver.ready());
		assertTrue(receiver.nextReady().isEmpty());
		assertTrue(receiver.noteApplied(next));
		assertEquals(new ChunkCatchUp.Boundary(21, 5), receiver.applied());
		assertFalse(receiver.ready());
	}

	@Test
	void retainedSuccessorBecomesReadyAfterItsPredecessorIsApplied() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var first = delta(21, 4, 5);
		var second = delta(26, 5, 6);

		assertEquals(BUFFERED, receiver.offer(second, 10));
		assertEquals(READY, receiver.offer(first, 10));
		assertTrue(receiver.noteApplied(first));
		assertEquals(second, receiver.nextReady().orElseThrow());
		assertTrue(receiver.noteApplied(second));
		assertEquals(new ChunkCatchUp.Boundary(26, 6), receiver.applied());
		assertEquals(0, receiver.bufferedRecords());
		assertEquals(0, receiver.bufferedBytes());
		assertFalse(receiver.ready());
	}

	@Test
	void duplicateOfAnAppliedVersionIsDropped() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var first = delta(21, 4, 5);

		assertTrue(receiver.noteApplied(first));
		assertEquals(ALREADY_APPLIED, receiver.offer(first, 10));
		assertEquals(new ChunkCatchUp.Boundary(21, 5), receiver.applied());
		assertEquals(0, receiver.bufferedRecords());
	}

	@Test
	void duplicateRetainedRecordIsNotCountedTwice() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);

		assertEquals(BUFFERED, receiver.offer(delta(26, 5, 6), 10));
		assertEquals(ALREADY_BUFFERED, receiver.offer(delta(26, 5, 6), 10));
		assertEquals(1, receiver.bufferedRecords());
		assertEquals(10, receiver.bufferedBytes());
	}

	@Test
	void recordBoundRefusesWithoutChangingState() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 1, 100);

		assertEquals(BUFFERED, receiver.offer(delta(26, 5, 6), 10));
		assertEquals(OVERFLOW, receiver.offer(delta(28, 6, 7), 10));
		assertEquals(1, receiver.bufferedRecords());
		assertEquals(10, receiver.bufferedBytes());
		assertFalse(receiver.ready());
	}

	@Test
	void byteBoundRefusesWithoutChangingState() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 10, 10);

		assertEquals(BUFFERED, receiver.offer(delta(26, 5, 6), 10));
		assertEquals(OVERFLOW, receiver.offer(delta(28, 6, 7), 1));
		assertEquals(1, receiver.bufferedRecords());
		assertEquals(10, receiver.bufferedBytes());
	}

	@Test
	void foreignScopeAndBrokenStepAreRefused() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var otherScope = new ChunkCatchUp.Scope(new UUID(0, 2), WORLD, CHUNK, 3);

		assertEquals(WRONG_SCOPE, receiver.offer(
			new ChunkCatchUp.Delta(otherScope, 4, new ChunkCatchUp.Boundary(21, 5)), 10));
		assertEquals(INVALID_BOUNDARY, receiver.offer(delta(21, 3, 5), 10));
		assertEquals(0, receiver.bufferedRecords());
		assertEquals(SNAPSHOT, receiver.applied());
	}

	@Test
	void applyIsRefusedForARecordThatDoesNotContinueTheBoundary() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var later = delta(26, 5, 6);

		assertEquals(BUFFERED, receiver.offer(later, 10));
		assertFalse(receiver.noteApplied(later));
		assertEquals(SNAPSHOT, receiver.applied());
		assertEquals(1, receiver.bufferedRecords());
	}

	@Test
	void replacementBaselineRefusesRecordsFromTheOldScope() {
		var replacement = new ChunkDeltaReceiver(
			new ChunkCatchUp.Scope(new UUID(0, 2), WORLD, CHUNK, 4), new ChunkCatchUp.Boundary(30, 9));

		assertEquals(WRONG_SCOPE, replacement.offer(delta(31, 9, 10), 10));
		assertEquals(0, replacement.bufferedRecords());
		assertEquals(new ChunkCatchUp.Boundary(30, 9), replacement.applied());
	}

	@Test
	void boundsMustAllowAtLeastOneRecord() {
		assertThrows(IllegalArgumentException.class,
			() -> new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 0, 100));
		assertThrows(IllegalArgumentException.class,
			() -> new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 1, -1));
		assertThrows(IllegalArgumentException.class,
			() -> new ChunkDeltaReceiver(SCOPE, SNAPSHOT).offer(delta(26, 5, 6), -1));
	}
}
