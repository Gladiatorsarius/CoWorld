package gladiatorsarius.coworld.common.handover.control;

import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Attempt;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Boundary;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Frontier;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.StoppedReceipt;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.CancelStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class SourceHandoverFenceTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(-1, 2);
	private static final ChunkPos EAST = new ChunkPos(0, 2);
	private static final Attempt FIRST = attempt(1, 1, WEST, 4);
	private static final Attempt RETRY = attempt(1, 2, WEST, 4);
	private static final Boundary STOPPED = boundary(WEST, 11, 5, 1);

	@Test
	void cancelBeforeStopFencesLateDelivery() {
		var fence = registered(FIRST);

		assertEquals(FENCED_BEFORE_ARM, fence.cancel(FIRST).status());
		assertFalse(fence.requestStop(FIRST, Map.of(WEST, 10L)));
		assertFalse(fence.recordStopped(FIRST, STOPPED));
	}

	@Test
	void duplicateStopDoesNotSelectAnotherBoundary() {
		var fence = registered(FIRST);
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 10L)));

		assertFalse(fence.requestStop(FIRST, Map.of(WEST, 11L)));
		assertFalse(fence.recordStopped(FIRST, boundary(WEST, 12, 6, 2)));
		assertTrue(fence.recordStopped(FIRST, STOPPED));
		assertFalse(fence.requestStop(FIRST, Map.of(WEST, 12L)));
		assertFalse(fence.recordStopped(FIRST, boundary(WEST, 11, 5, 2)));
		assertEquals(Optional.of(STOPPED), fence.cancel(FIRST).boundary());
	}

	@Test
	void lateCancelDoesNotAffectRetryOnSameGeneration() {
		var fence = registered(FIRST);
		fence.cancel(FIRST);
		assertTrue(fence.register(RETRY));
		assertTrue(fence.requestStop(RETRY, Map.of(WEST, 20L)));

		assertEquals(FENCED_BEFORE_ARM, fence.cancel(FIRST).status());
		assertFalse(fence.confirmDisarmed(FIRST));
		assertTrue(fence.recordStopped(RETRY, boundary(WEST, 21, 7, 2)));
	}

	@Test
	void cancelCannotChangeAnotherUnitOrGeneration() {
		var fence = registered(FIRST);
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 10L)));

		assertEquals(IGNORED, fence.cancel(attempt(1, 1, EAST, 4)).status());
		assertEquals(IGNORED, fence.cancel(attempt(1, 1, WEST, 5)).status());
		assertEquals(IGNORED, fence.cancel(attempt(1, 2, WEST, 4)).status());
		assertTrue(fence.recordStopped(FIRST, STOPPED));
	}

	@Test
	void cancelAfterStopReturnsExactBoundaryAndWaitsForNativeResume() {
		var fence = registered(FIRST);
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 10L)));
		assertTrue(fence.recordStopped(FIRST, STOPPED));

		var cancel = fence.cancel(FIRST);
		assertEquals(NEEDS_NATIVE, cancel.status());
		assertEquals(Optional.of(STOPPED), cancel.boundary());
		assertFalse(fence.confirmDisarmed(FIRST));
		assertFalse(fence.confirmResumed(FIRST, boundary(WEST, 11, 5, 2)));
		assertFalse(fence.confirmResumed(FIRST, boundary(WEST, 11, 6, 1)));
		assertEquals(cancel, fence.cancel(FIRST));
		assertFalse(fence.retireThrough(1, FIRST.id()));
		assertFalse(fence.closeEpoch(1));
		assertFalse(fence.register(RETRY));
		assertTrue(fence.confirmResumed(FIRST, STOPPED));
		assertFalse(fence.confirmResumed(FIRST, STOPPED));
		assertEquals(NATIVE_APPLIED, fence.cancel(FIRST).status());
		assertEquals(Optional.of(STOPPED), fence.cancel(FIRST).boundary());
		assertTrue(fence.register(RETRY));
	}

	@Test
	void armedCancelRequiresNativeDisarmProofWhenNoStopOccurred() {
		var fence = registered(FIRST);
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 10L)));

		assertEquals(NEEDS_NATIVE, fence.cancel(FIRST).status());
		assertEquals(Optional.empty(), fence.cancel(FIRST).boundary());
		assertFalse(fence.confirmResumed(FIRST, STOPPED));
		assertTrue(fence.confirmDisarmed(FIRST));
		assertFalse(fence.recordStopped(FIRST, STOPPED));
		assertEquals(NATIVE_APPLIED, fence.cancel(FIRST).status());
	}

	@Test
	void nativeStopObservedWhileCancelPendingRequiresResumeInsteadOfDisarm() {
		var fence = registered(FIRST);
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 10L)));
		assertEquals(NEEDS_NATIVE, fence.cancel(FIRST).status());

		assertTrue(fence.recordStopped(FIRST, STOPPED));
		assertFalse(fence.confirmDisarmed(FIRST));
		assertEquals(Optional.of(STOPPED), fence.cancel(FIRST).boundary());
		assertTrue(fence.confirmResumed(FIRST, STOPPED));
	}

	@Test
	void recordsOnlyAnExactWholeUnitNextBoundary() {
		var unit = new TransferUnit(WORLD, Set.of(WEST, EAST));
		var attempt = new Attempt(1, 1, unit, Map.of(WEST, 4L, EAST, 7L));
		var fence = registered(attempt);
		assertFalse(fence.requestStop(attempt, Map.of(WEST, 10L)));
		assertTrue(fence.requestStop(attempt, Map.of(WEST, 10L, EAST, 20L)));
		var marker = new Boundary(Map.of(WEST, new Frontier(11, 5), EAST, new Frontier(21, 8)), new UUID(0, 1));

		assertFalse(fence.recordStopped(attempt, STOPPED));
		assertTrue(fence.recordStopped(attempt, marker));
		assertEquals(Optional.of(marker), fence.cancel(attempt).boundary());
	}

	@Test
	void fullFenceDoesNotForgetLiveOrRetiredAttempts() {
		var fence = new SourceHandoverFence(1);
		assertTrue(fence.openEpoch(1));
		assertTrue(fence.register(FIRST));
		var disjoint = attempt(1, 2, EAST, 4);

		assertFalse(fence.register(disjoint));
		assertFalse(fence.retireThrough(1, 1));
		assertEquals(FENCED_BEFORE_ARM, fence.cancel(FIRST).status());
		assertTrue(fence.retireThrough(1, 1));
		assertTrue(fence.register(disjoint));
		assertFalse(fence.register(FIRST));
		assertFalse(fence.requestStop(FIRST, Map.of(WEST, 10L)));
	}

	@Test
	void terminalAttemptCannotReopenOrResume() {
		var fence = registered(FIRST);
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 10L)));
		assertTrue(fence.recordStopped(FIRST, STOPPED));

		assertTrue(fence.retireAfterRevocation(FIRST));
		assertFalse(fence.register(FIRST));
		assertFalse(fence.requestStop(FIRST, Map.of(WEST, 10L)));
		assertEquals(IGNORED, fence.cancel(FIRST).status());
		assertFalse(fence.confirmResumed(FIRST, STOPPED));
	}

	@Test
	void closedAndSupersededEpochsCannotReopen() {
		var fence = registered(FIRST);
		assertFalse(fence.closeEpoch(1));
		assertFalse(fence.openEpoch(2));
		assertTrue(fence.retireAfterRevocation(FIRST));
		assertTrue(fence.closeEpoch(1));

		assertFalse(fence.openEpoch(1));
		assertFalse(fence.register(FIRST));
		assertTrue(fence.openEpoch(2));
		var current = attempt(2, 1, WEST, 4);
		assertTrue(fence.register(current));
		assertEquals(IGNORED, fence.cancel(FIRST).status());
		assertTrue(fence.requestStop(current, Map.of(WEST, 10L)));
	}

	@Test
	void aFenceNeedsAPositiveCapacity() {
		assertThrows(IllegalArgumentException.class, () -> new SourceHandoverFence(0));
	}

	@Test
	void aStopBaseMayBeTheFirstTick() {
		var fence = registered(FIRST);

		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 0L)));
	}

	@Test
	void aStopBaseMustLeaveRoomForTheNextTick() {
		var fence = registered(FIRST);

		assertFalse(fence.requestStop(FIRST, Map.of(WEST, Long.MAX_VALUE - 1)));
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, Long.MAX_VALUE - 2)));
	}

	@Test
	void aStopBeforeCancellationReturnsAReceiptOfWhatWasObserved() {
		var fence = registered(FIRST);
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 10L)));

		var receipt = fence.recordStoppedWithReceipt(FIRST, STOPPED);

		assertEquals(Optional.of(STOPPED), receipt.map(StoppedReceipt::boundary));
		assertEquals(Map.of(WEST, 10L), receipt.orElseThrow().lastCompletedTicksAtStop());
	}

	@Test
	void aStopObservedDuringCancellationIsRecordedWithoutAReceipt() {
		var fence = registered(FIRST);
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 10L)));
		assertEquals(NEEDS_NATIVE, fence.cancel(FIRST).status());

		assertEquals(Optional.empty(), fence.recordStoppedWithReceipt(FIRST, STOPPED));
		assertEquals(Optional.of(STOPPED), fence.cancel(FIRST).boundary());
		assertTrue(fence.confirmResumed(FIRST, STOPPED));
	}

	@Test
	void aReceiptNeedsTheRegisteredAttemptAndAnExactBoundary() {
		var fence = registered(FIRST);
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 10L)));

		assertEquals(Optional.empty(), fence.recordStoppedWithReceipt(null, STOPPED));
		assertEquals(Optional.empty(), fence.recordStoppedWithReceipt(FIRST, null));
		assertEquals(Optional.empty(), fence.recordStoppedWithReceipt(attempt(1, 1, WEST, 4), STOPPED),
			"an equal attempt that is not the registered object cannot claim its stop");
		assertEquals(Optional.empty(), fence.recordStoppedWithReceipt(RETRY, STOPPED));
		assertEquals(Optional.empty(), fence.recordStoppedWithReceipt(FIRST, boundary(WEST, 12, 5, 1)));
	}

	@Test
	void aRetiredAttemptIsNoLongerLiveForRetirement() {
		var fence = registered(FIRST);
		assertTrue(fence.retireAfterRevocation(FIRST));

		assertFalse(fence.retireAfterRevocation(FIRST));
		assertFalse(fence.retireAfterRevocation(RETRY));
	}

	@Test
	void theRetirementWatermarkRefusesAnAttemptAtItsOwnId() {
		var fence = registered(FIRST);
		assertTrue(fence.retireAfterRevocation(FIRST));
		assertTrue(fence.retireThrough(1, 1));

		assertFalse(fence.register(FIRST), "the watermark still refuses the id it retired, with capacity free");
		assertTrue(fence.register(RETRY));
	}

	@Test
	void aRetirementWatermarkKeepsTheEntriesAboveIt() {
		var second = attempt(1, 2, EAST, 4);
		var fence = new SourceHandoverFence(4);
		assertTrue(fence.openEpoch(1));
		assertTrue(fence.register(FIRST));
		assertTrue(fence.register(second));
		assertTrue(fence.retireAfterRevocation(FIRST));
		assertTrue(fence.retireAfterRevocation(second));

		assertTrue(fence.retireThrough(1, 1));

		assertFalse(fence.register(FIRST));
		assertFalse(fence.register(second), "an id above the watermark is still registered, so it cannot register again");
	}

	@Test
	void anAttemptMayStartAtEpochZeroAndGenerationZeroButNotAtIdZero() {
		var unit = new TransferUnit(WORLD, Set.of(WEST));

		assertEquals(0L, new Attempt(0, 1, unit, Map.of(WEST, 0L)).epoch());
		assertThrows(IllegalArgumentException.class, () -> new Attempt(0, 0, unit, Map.of(WEST, 0L)));
		assertThrows(IllegalArgumentException.class, () -> new Attempt(-1, 1, unit, Map.of(WEST, 0L)));
		assertThrows(IllegalArgumentException.class, () -> new Attempt(0, 1, unit, Map.of(WEST, -1L)));
	}

	@Test
	void aFrontierMayStartAtTickAndVersionZero() {
		assertEquals(0L, new Frontier(0, 0).completedTick());
		assertThrows(IllegalArgumentException.class, () -> new Frontier(-1, 0));
		assertThrows(IllegalArgumentException.class, () -> new Frontier(0, -1));
	}

	@Test
	void aReceiptNamesTheAttemptItObserved() {
		var fence = registered(FIRST);
		assertTrue(fence.requestStop(FIRST, Map.of(WEST, 10L)));

		var receipt = fence.recordStoppedWithReceipt(FIRST, STOPPED).orElseThrow();

		assertEquals(FIRST, receipt.attempt());
	}

	@Test
	void aRepeatedRetirementWatermarkIsRefused() {
		var fence = registered(FIRST);
		assertTrue(fence.retireAfterRevocation(FIRST));
		assertTrue(fence.retireThrough(1, 5));

		assertFalse(fence.retireThrough(1, 5));
		assertFalse(fence.retireThrough(2, 6));
		assertTrue(fence.retireThrough(1, 6));
	}

	private static SourceHandoverFence registered(Attempt attempt) {
		var fence = new SourceHandoverFence(4);
		assertTrue(fence.openEpoch(attempt.epoch()));
		assertTrue(fence.register(attempt));
		return fence;
	}

	private static Attempt attempt(long epoch, long id, ChunkPos chunk, long generation) {
		return new Attempt(epoch, id, new TransferUnit(WORLD, Set.of(chunk)), Map.of(chunk, generation));
	}

	private static Boundary boundary(ChunkPos chunk, long tick, long version, long stateId) {
		return new Boundary(Map.of(chunk, new Frontier(tick, version)), new UUID(0, stateId));
	}
}
