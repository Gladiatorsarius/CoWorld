package gladiatorsarius.coworld.common.sync;

import java.util.UUID;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.ALREADY_APPLIED;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.ALREADY_BUFFERED;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.BLOCKED;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.BUFFERED;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.CONFLICT;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.INVALID_BOUNDARY;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.OVERFLOW;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.READY;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.WRONG_SCOPE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkDeltaReceiverTest {
	private static final UUID BASELINE = new UUID(0, 1);
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos CHUNK = new ChunkPos(-1, 2);
	private static final ChunkCatchUp.Scope SCOPE = new ChunkCatchUp.Scope(BASELINE, WORLD, CHUNK, 3);
	private static final ChunkCatchUp.Boundary SNAPSHOT = new ChunkCatchUp.Boundary(20, 4);

	private static ChunkCatchUp.Delta delta(long completedTick, long baseVersion, long version) {
		return delta(SCOPE, completedTick, baseVersion, version);
	}

	private static ChunkCatchUp.Delta delta(ChunkCatchUp.Scope scope, long completedTick, long baseVersion, long version) {
		return new ChunkCatchUp.Delta(scope, baseVersion, new ChunkCatchUp.Boundary(completedTick, version));
	}

	@Test
	void defaultsMatchTheDocumentedResendWindow() {
		assertEquals(200, ChunkDeltaReceiver.DEFAULT_RETAINED_RECORDS);
		assertEquals(64_000_000L, ChunkDeltaReceiver.DEFAULT_RETAINED_BYTES);
	}

	@Test
	void laterArrivalIsRetainedWithoutAdvancingTheBoundary() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);

		var decision = receiver.offer(delta(26, 5, 6), 10);
		assertEquals(BUFFERED, decision.kind());
		assertEquals(SNAPSHOT, receiver.applied());
		assertEquals(1, receiver.retainedRecords());
		assertEquals(10, receiver.retainedBytes());
		assertTrue(receiver.pending().isEmpty());
	}

	@Test
	void contiguousRecordBecomesPendingWithoutBeingRetained() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);

		var decision = receiver.offer(delta(21, 4, 5), 10);
		assertEquals(READY, decision.kind());
		assertEquals(0, receiver.retainedRecords());
		assertEquals(0, receiver.retainedBytes());
		var pending = receiver.pending().orElseThrow();
		assertEquals(decision.receipt(), pending.receipt());
		assertEquals(SNAPSHOT, receiver.applied());
	}

	@Test
	void applyingThePendingReceiptAdvancesAndPromotesTheSuccessor() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var successor = receiver.offer(delta(26, 5, 6), 10).receipt();
		var first = receiver.offer(delta(21, 4, 5), 10).receipt();

		assertTrue(receiver.noteApplied(first));
		assertEquals(new ChunkCatchUp.Boundary(21, 5), receiver.applied());
		var promoted = receiver.pending().orElseThrow();
		assertEquals(successor, promoted.receipt());
		assertEquals(0, receiver.retainedRecords());
		assertEquals(0, receiver.retainedBytes());
		assertTrue(receiver.noteApplied(promoted.receipt()));
		assertEquals(new ChunkCatchUp.Boundary(26, 6), receiver.applied());
		assertTrue(receiver.pending().isEmpty());
	}

	@Test
	void applyingWithoutAPendingRecordIsRefused() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var retained = receiver.offer(delta(26, 5, 6), 10).receipt();

		assertFalse(receiver.noteApplied(retained));
		assertFalse(receiver.noteApplied(null));
		assertEquals(SNAPSHOT, receiver.applied());
		assertEquals(1, receiver.retainedRecords());
	}

	@Test
	void applyingTheSameReceiptTwiceIsRefused() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var receipt = receiver.offer(delta(21, 4, 5), 10).receipt();

		assertTrue(receiver.noteApplied(receipt));
		assertFalse(receiver.noteApplied(receipt));
		assertEquals(new ChunkCatchUp.Boundary(21, 5), receiver.applied());
	}

	@Test
	void aForeignReceiptCannotApplyThePendingRecord() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var other = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		receiver.offer(delta(21, 4, 5), 10);
		var foreign = other.offer(delta(21, 4, 5), 10).receipt();

		assertFalse(receiver.noteApplied(foreign));
		assertEquals(SNAPSHOT, receiver.applied());
		assertTrue(receiver.pending().isPresent());
	}

	@Test
	void conflictingMetadataForThePendingVersionLatchesAndWithdrawsTheAdmission() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var admitted = receiver.offer(delta(21, 4, 5), 10).receipt();

		assertEquals(CONFLICT, receiver.offer(delta(22, 4, 5), 10).kind());
		assertTrue(receiver.pending().isEmpty());
		assertFalse(receiver.noteApplied(admitted));
		assertEquals(SNAPSHOT, receiver.applied());
		assertEquals(admitted, receiver.stalled().orElseThrow().receipt());
		assertEquals(BLOCKED, receiver.offer(delta(21, 4, 5), 10).kind());
	}

	@Test
	void conflictingMetadataForARetainedVersionLatchesAndKeepsTheRecord() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var admitted = receiver.offer(delta(26, 5, 6), 10).receipt();

		assertEquals(CONFLICT, receiver.offer(delta(27, 5, 6), 10).kind());
		assertEquals(1, receiver.retainedRecords());
		assertEquals(10, receiver.retainedBytes());
		assertEquals(admitted, receiver.stalled().orElseThrow().receipt());
		assertTrue(receiver.pending().isEmpty());
		assertEquals(BLOCKED, receiver.offer(delta(21, 4, 5), 10).kind());
	}

	@Test
	void appliedVersionsAndInvalidStepsAreNotConflictsAndDoNotLatch() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		assertTrue(receiver.noteApplied(receiver.offer(delta(21, 4, 5), 10).receipt()));

		assertEquals(ALREADY_APPLIED, receiver.offer(delta(21, 4, 5), 10).kind());
		assertEquals(INVALID_BOUNDARY, receiver.offer(delta(22, 3, 5), 10).kind());
		assertTrue(receiver.stalled().isEmpty());
		var next = receiver.offer(delta(23, 5, 6), 10);
		assertEquals(READY, next.kind());
		assertTrue(receiver.noteApplied(next.receipt()));
	}

	@Test
	void aLaterPredecessorTickAlsoStallsTheRetainedRecord() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		receiver.offer(delta(25, 5, 6), 10);

		assertTrue(receiver.noteApplied(receiver.offer(delta(40, 4, 5), 10).receipt()));
		assertEquals(new ChunkCatchUp.Boundary(40, 5), receiver.applied());
		assertTrue(receiver.pending().isEmpty());
		assertEquals(6, receiver.stalled().orElseThrow().delta().result().version());
		assertEquals(1, receiver.retainedRecords());
	}

	@Test
	void anIdenticalDuplicateReturnsTheOriginalReceipt() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var retained = receiver.offer(delta(26, 5, 6), 10);
		var pending = receiver.offer(delta(21, 4, 5), 10);

		assertEquals(ALREADY_BUFFERED, receiver.offer(delta(26, 5, 6), 10).kind());
		assertEquals(retained.receipt(), receiver.offer(delta(26, 5, 6), 10).receipt());
		assertEquals(ALREADY_BUFFERED, receiver.offer(delta(21, 4, 5), 10).kind());
		assertEquals(pending.receipt(), receiver.offer(delta(21, 4, 5), 10).receipt());
		assertEquals(1, receiver.retainedRecords());
		assertEquals(10, receiver.retainedBytes());
	}

	@Test
	void duplicateOfAnAppliedVersionIsDropped() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var receipt = receiver.offer(delta(21, 4, 5), 10).receipt();
		assertTrue(receiver.noteApplied(receipt));

		var duplicate = receiver.offer(delta(21, 4, 5), 10);
		assertEquals(ALREADY_APPLIED, duplicate.kind());
		assertNull(duplicate.receipt());
		assertEquals(new ChunkCatchUp.Boundary(21, 5), receiver.applied());
	}

	@Test
	void recordCapRefusesWithoutChangingState() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 1, 100);

		assertEquals(BUFFERED, receiver.offer(delta(26, 5, 6), 10).kind());
		assertEquals(OVERFLOW, receiver.offer(delta(28, 6, 7), 10).kind());
		assertEquals(1, receiver.retainedRecords());
		assertEquals(10, receiver.retainedBytes());
		assertTrue(receiver.pending().isEmpty());
	}

	@Test
	void byteCapRefusesWithoutChangingState() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 10, 10);

		assertEquals(BUFFERED, receiver.offer(delta(26, 5, 6), 10).kind());
		assertEquals(OVERFLOW, receiver.offer(delta(28, 6, 7), 1).kind());
		assertEquals(1, receiver.retainedRecords());
		assertEquals(10, receiver.retainedBytes());
	}

	@Test
	void refusedRecordsLeaveThePendingRecordAndBoundaryAlone() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var pending = receiver.offer(delta(21, 4, 5), 10).receipt();
		var otherScope = new ChunkCatchUp.Scope(new UUID(0, 2), WORLD, CHUNK, 3);

		assertEquals(WRONG_SCOPE, receiver.offer(
			new ChunkCatchUp.Delta(otherScope, 4, new ChunkCatchUp.Boundary(21, 5)), 10).kind());
		assertEquals(INVALID_BOUNDARY, receiver.offer(delta(21, 3, 5), 10).kind());
		assertEquals(pending, receiver.pending().orElseThrow().receipt());
		assertEquals(SNAPSHOT, receiver.applied());
		assertEquals(0, receiver.retainedRecords());
	}

	@Test
	void aReplacementBaselineRefusesTheOldReceiptsAndScope() {
		var newScope = new ChunkCatchUp.Scope(new UUID(0, 2), WORLD, CHUNK, 4);
		var replacement = new ChunkDeltaReceiver(newScope, new ChunkCatchUp.Boundary(30, 9));
		var old = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var oldReceipt = old.offer(delta(21, 4, 5), 10).receipt();
		var fresh = replacement.offer(delta(newScope, 31, 9, 10), 10).receipt();

		assertEquals(WRONG_SCOPE, replacement.offer(delta(31, 9, 10), 10).kind());
		assertFalse(replacement.noteApplied(oldReceipt));
		assertTrue(replacement.noteApplied(fresh));
		assertNotEquals(oldReceipt, fresh);
	}

	@Test
	void capsMustAllowAtLeastOneRecord() {
		assertThrows(IllegalArgumentException.class,
			() -> new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 0, 100));
		assertThrows(IllegalArgumentException.class,
			() -> new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 1, -1));
		assertThrows(IllegalArgumentException.class,
			() -> new ChunkDeltaReceiver(SCOPE, SNAPSHOT).offer(delta(26, 5, 6), -1));
	}

	@Test
	void aRetainedRecordThatCanNoLongerApplyIsSurfacedAndKept() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		var impossible = receiver.offer(delta(30, 5, 6), 10).receipt();
		receiver.offer(delta(31, 6, 7), 10);

		assertTrue(receiver.noteApplied(receiver.offer(delta(30, 4, 5), 10).receipt()));
		assertEquals(new ChunkCatchUp.Boundary(30, 5), receiver.applied());
		assertTrue(receiver.pending().isEmpty());
		var stalled = receiver.stalled().orElseThrow();
		assertEquals(impossible, stalled.receipt());
		assertEquals(6, stalled.delta().result().version());
		assertEquals(2, receiver.retainedRecords());
		assertEquals(20, receiver.retainedBytes());
		assertEquals(BLOCKED, receiver.offer(delta(32, 6, 7), 10).kind());
		assertEquals(new ChunkCatchUp.Boundary(30, 5), receiver.applied());
	}

	@Test
	void capsAtTheirExactLimitStillAdmitAndOneMoreIsRefused() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 2, 20);

		assertEquals(BUFFERED, receiver.offer(delta(26, 5, 6), 10).kind());
		assertEquals(BUFFERED, receiver.offer(delta(28, 6, 7), 10).kind());
		assertEquals(2, receiver.retainedRecords());
		assertEquals(20, receiver.retainedBytes());
		assertEquals(OVERFLOW, receiver.offer(delta(30, 7, 8), 0).kind());
		assertEquals(2, receiver.retainedRecords());
		assertEquals(20, receiver.retainedBytes());
	}

	@Test
	void aReadyRecordIsAdmittedWhenTheCapsAreFull() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 1, 10);

		assertEquals(BUFFERED, receiver.offer(delta(26, 5, 6), 10).kind());
		var decision = receiver.offer(delta(21, 4, 5), 10);
		assertEquals(READY, decision.kind());
		assertEquals(1, receiver.retainedRecords());
		assertEquals(10, receiver.retainedBytes());
		assertEquals(decision.receipt(), receiver.pending().orElseThrow().receipt());
	}

	@Test
	void thePendingRecordIsHeldOutsideTheRetentionCaps() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT, 1, 1);

		assertEquals(READY, receiver.offer(delta(21, 4, 5), 5).kind());
		assertEquals(0, receiver.retainedRecords());
		assertEquals(0, receiver.retainedBytes());
	}
}
