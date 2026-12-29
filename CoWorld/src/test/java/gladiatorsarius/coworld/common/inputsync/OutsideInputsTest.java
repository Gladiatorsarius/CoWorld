package gladiatorsarius.coworld.common.inputsync;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.LongStream;

import static gladiatorsarius.coworld.common.inputsync.InputReplayWindow.Offer.*;
import static org.junit.jupiter.api.Assertions.*;

class OutsideInputsTest {
	private static final UUID FIRST_OWNER = new UUID(0, 1);
	private static final UUID NEXT_OWNER = new UUID(0, 2);
	private static final UUID FIRST_CAUSE = new UUID(1, 1);
	private static final UUID SECOND_CAUSE = new UUID(1, 2);
	private static final UUID THIRD_CAUSE = new UUID(1, 3);
	private static final InputScope<String> FIRST = new InputScope<>("overworld:0,0", FIRST_OWNER, 1);
	private static final InputScope<String> NEXT = new InputScope<>(FIRST.target(), NEXT_OWNER, 2);

	@Test
	void sourceRetryReusesIdentityEvenAfterAcknowledgement() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		assertEquals(1L, sequencer.submit(FIRST_CAUSE, "place"));
		assertEquals(1L, sequencer.submit(FIRST_CAUSE, "ignore replacement"));
		assertEquals("place", sequencer.delivery(FIRST, 1).orElseThrow().payload());
		assertTrue(sequencer.acknowledge(new InputWatermark<>(FIRST, 1)));

		assertEquals(1L, sequencer.submit(FIRST_CAUSE, "place"));
		assertTrue(sequencer.delivery(FIRST, 1).isEmpty());
		assertEquals(2L, sequencer.submit(SECOND_CAUSE, "break"));
	}

	@Test
	void sameCauseHasIndependentDeliveriesInDifferentTargets() {
		var neighbor = new InputScope<>("overworld:1,0", FIRST_OWNER, 1);
		var left = new InputSequencer<String, String>(FIRST);
		var right = new InputSequencer<String, String>(neighbor);
		right.submit(SECOND_CAUSE, "other");
		assertEquals(1L, left.submit(FIRST_CAUSE, "left"));
		assertEquals(2L, right.submit(FIRST_CAUSE, "right"));
		assertTrue(left.acknowledge(new InputWatermark<>(FIRST, 1)));

		assertEquals(List.of(), left.replay(FIRST));
		assertEquals(List.of(SECOND_CAUSE, FIRST_CAUSE), right.replay(neighbor).stream().map(InputDelivery::cause).toList());
		assertFalse(right.acknowledge(new InputWatermark<>(FIRST, 1)));
		assertEquals(WRONG_SCOPE, new InputReplayWindow<String, String>(FIRST).offer(right.delivery(neighbor, 2).orElseThrow()));
	}

	@Test
	void tickAppliesOnlyTheContiguousPrefixAndIgnoresRetransmissions() {
		var window = new InputReplayWindow<String, String>(FIRST);
		var applied = new ArrayList<String>();
		assertEquals(BUFFERED, window.offer(input(FIRST, 2, SECOND_CAUSE, "second")));
		assertEquals(DUPLICATE, window.offer(input(FIRST, 2, SECOND_CAUSE, "second")));
		assertEquals(0L, window.applyTick(d -> applied.add(d.payload())).lastAppliedSequence());
		assertEquals(List.of(), applied);
		assertEquals(READY, window.offer(input(FIRST, 1, FIRST_CAUSE, "first")));

		assertEquals(2L, window.applyTick(d -> applied.add(d.payload())).lastAppliedSequence());
		assertEquals(DUPLICATE, window.offer(input(FIRST, 1, FIRST_CAUSE, "first")));
		window.applyTick(d -> applied.add(d.payload()));
		assertEquals(List.of("first", "second"), applied);
	}

	@Test
	void changedSequenceForKnownCauseOrChangedPendingPayloadDoesNotReplaceInput() {
		var window = new InputReplayWindow<String, String>(FIRST);
		window.offer(input(FIRST, 1, FIRST_CAUSE, "first"));
		assertEquals(CONFLICT, window.offer(input(FIRST, 1, FIRST_CAUSE, "replacement")));
		assertEquals(CONFLICT, window.offer(input(FIRST, 2, FIRST_CAUSE, "first")));
		var applied = new ArrayList<String>();
		window.applyTick(d -> applied.add(d.payload()));
		assertEquals(CONFLICT, window.offer(input(FIRST, 2, FIRST_CAUSE, "first")));
		assertEquals(List.of("first"), applied);
	}

	@Test
	void committedGenerationRetiresOldTrafficAndKeepsPausedInputs() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		var oldWindow = new InputReplayWindow<String, String>(FIRST);
		assertTrue(sequencer.pause(FIRST));
		sequencer.submit(FIRST_CAUSE, "during pause");
		assertTrue(sequencer.delivery(FIRST, 1).isEmpty());
		assertEquals(List.of(), sequencer.replay(FIRST));
		assertFalse(sequencer.commit(NEXT, FIRST, oldWindow.snapshot().watermark()));
		assertTrue(sequencer.commit(FIRST, NEXT, oldWindow.snapshot().watermark()));
		assertFalse(sequencer.resume(FIRST));
		assertFalse(sequencer.acknowledge(new InputWatermark<>(FIRST, 1)));
		assertEquals(List.of(), sequencer.replay(FIRST));
		assertEquals(List.of(input(NEXT, 1, FIRST_CAUSE, "during pause")), sequencer.replay(NEXT));

		var newWindow = InputReplayWindow.restore(NEXT, oldWindow.snapshot());
		oldWindow.retire();
		assertEquals(RETIRED, oldWindow.offer(input(FIRST, 1, FIRST_CAUSE, "late")));
		assertEquals(WRONG_SCOPE, newWindow.offer(input(FIRST, 1, FIRST_CAUSE, "late")));
		assertThrows(IllegalArgumentException.class, () -> InputReplayWindow.restore(FIRST, newWindow.snapshot()));
	}

	@Test
	void abortOfFinalPauseResumesOriginalGeneration() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		assertTrue(sequencer.pause(FIRST));
		sequencer.submit(FIRST_CAUSE, "queued");
		assertTrue(sequencer.resume(FIRST));

		assertEquals(input(FIRST, 1, FIRST_CAUSE, "queued"), sequencer.delivery(FIRST, 1).orElseThrow());
	}

	@Test
	void installedSnapshotRestoresPendingWorkWithoutReexecutingRepresentedWork() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		sequencer.submit(FIRST_CAUSE, "represented");
		sequencer.submit(SECOND_CAUSE, "missing");
		sequencer.submit(THIRD_CAUSE, "pending");
		var oldWindow = new InputReplayWindow<String, String>(FIRST);
		oldWindow.offer(sequencer.delivery(FIRST, 1).orElseThrow());
		oldWindow.offer(sequencer.delivery(FIRST, 3).orElseThrow());
		var applied = new ArrayList<String>();
		assertEquals(1L, oldWindow.applyTick(d -> applied.add(d.payload())).lastAppliedSequence());
		var snapshot = oldWindow.snapshot();
		assertTrue(sequencer.commit(FIRST, NEXT, snapshot.watermark()));
		oldWindow.retire();
		assertEquals(3, sequencer.replay(NEXT).size());
		var restored = InputReplayWindow.restore(NEXT, snapshot);
		assertEquals(DUPLICATE, restored.offer(sequencer.delivery(NEXT, 1).orElseThrow()));
		assertEquals(DUPLICATE, restored.offer(sequencer.delivery(NEXT, 3).orElseThrow()));
		assertEquals(READY, restored.offer(sequencer.delivery(NEXT, 2).orElseThrow()));

		var installed = restored.applyTick(d -> applied.add(d.payload()));
		assertEquals(List.of("represented", "missing", "pending"), applied);
		assertEquals(new InputWatermark<>(NEXT, 3), installed);
		assertTrue(sequencer.acknowledge(installed));
		assertEquals(List.of(), sequencer.replay(NEXT));
		assertEquals(new InputWatermark<>(FIRST, 1), snapshot.watermark());
		assertEquals(List.of(input(FIRST, 3, THIRD_CAUSE, "pending")), snapshot.pendingInputs());
		assertThrows(UnsupportedOperationException.class, () -> snapshot.pendingInputs().clear());
	}

	@Test
	void recoveryRejectsSnapshotBehindDiscardedInputsWithoutChangingRouting() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		var window = new InputReplayWindow<String, String>(FIRST);
		var oldSnapshot = window.snapshot();
		sequencer.submit(FIRST_CAUSE, "first");
		sequencer.submit(SECOND_CAUSE, "still pending");
		window.offer(sequencer.delivery(FIRST, 1).orElseThrow());
		assertTrue(sequencer.acknowledge(window.applyTick(ignored -> {})));
		assertTrue(sequencer.pause(FIRST));

		assertFalse(sequencer.commit(FIRST, NEXT, oldSnapshot.watermark()));
		assertFalse(sequencer.commit(FIRST, NEXT, new InputWatermark<>(FIRST, 3)));
		var otherTarget = new InputScope<>("overworld:1,0", FIRST_OWNER, 1);
		assertFalse(sequencer.commit(FIRST, NEXT, new InputWatermark<>(otherTarget, 1)));
		var wrongSession = new InputScope<>(FIRST.target(), NEXT_OWNER, FIRST.generation());
		assertFalse(sequencer.commit(FIRST, NEXT, new InputWatermark<>(wrongSession, 1)));
		assertEquals(new InputWatermark<>(FIRST, 1), sequencer.acknowledged());
		assertTrue(sequencer.resume(FIRST));
		assertEquals(List.of(input(FIRST, 2, SECOND_CAUSE, "still pending")), sequencer.replay(FIRST));
		assertEquals(List.of(), sequencer.replay(NEXT));
	}

	@Test
	void recoveryFromAcknowledgedSnapshotReplaysOnlyLaterInputs() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		var window = new InputReplayWindow<String, String>(FIRST);
		sequencer.submit(FIRST_CAUSE, "already installed");
		sequencer.submit(SECOND_CAUSE, "waiting");
		window.offer(sequencer.delivery(FIRST, 1).orElseThrow());
		var applied = new ArrayList<String>();
		assertTrue(sequencer.acknowledge(window.applyTick(d -> applied.add(d.payload()))));
		var snapshot = window.snapshot();
		assertTrue(sequencer.commit(FIRST, NEXT, snapshot.watermark()));
		assertEquals(new InputWatermark<>(NEXT, 1), sequencer.acknowledged());
		window.retire();
		var restored = InputReplayWindow.restore(NEXT, snapshot);
		assertEquals(List.of(input(NEXT, 2, SECOND_CAUSE, "waiting")), sequencer.replay(NEXT));
		assertEquals(READY, restored.offer(sequencer.delivery(NEXT, 2).orElseThrow()));

		assertEquals(new InputWatermark<>(NEXT, 2), restored.applyTick(d -> applied.add(d.payload())));
		assertEquals(List.of("already installed", "waiting"), applied);
	}

	@Test
	void recoveryMayReuseStillCurrentInstalledSnapshotAcrossSuccessiveOwnerFailures() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		var window = new InputReplayWindow<String, String>(FIRST);
		sequencer.submit(FIRST_CAUSE, "retained");
		var snapshot = window.snapshot();
		assertTrue(sequencer.commit(FIRST, NEXT, snapshot.watermark()));
		var last = new InputScope<>(FIRST.target(), FIRST_OWNER, 3);

		assertTrue(sequencer.commit(NEXT, last, snapshot.watermark()));
		assertEquals(List.of(input(last, 1, FIRST_CAUSE, "retained")), sequencer.replay(last));
		assertEquals(new InputWatermark<>(last, 0), InputReplayWindow.restore(last, snapshot).snapshot().watermark());
	}

	@Test
	void snapshotsPreserveAppliedCauseIdsAcrossPageBoundariesAndAdditionalTicks() {
		var window = new InputReplayWindow<String, String>(FIRST);
		LongStream.rangeClosed(1, 140).forEach(sequence ->
			window.offer(input(FIRST, sequence, new UUID(2, sequence), "apply")));
		window.applyTick(ignored -> {});
		var snapshot = window.snapshot();
		window.offer(input(FIRST, 141, new UUID(2, 141), "apply"));
		window.applyTick(ignored -> {});

		var restored = InputReplayWindow.restore(NEXT, snapshot);
		assertEquals(DUPLICATE, restored.offer(input(NEXT, 1, new UUID(2, 1), "apply")));
		assertEquals(DUPLICATE, restored.offer(input(NEXT, 128, new UUID(2, 128), "apply")));
		assertEquals(CONFLICT, restored.offer(input(NEXT, 141, new UUID(2, 140), "apply")));
		assertEquals(READY, restored.offer(input(NEXT, 141, new UUID(2, 141), "apply")));
	}

	@Test
	void acknowledgementsCannotJumpPastAssignedInputsOrRegress() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		sequencer.submit(FIRST_CAUSE, "first");
		sequencer.submit(SECOND_CAUSE, "second");
		assertFalse(sequencer.acknowledge(new InputWatermark<>(FIRST, 3)));
		assertEquals(2, sequencer.replay(FIRST).size());
		assertTrue(sequencer.acknowledge(new InputWatermark<>(FIRST, 1)));
		assertFalse(sequencer.acknowledge(new InputWatermark<>(FIRST, 0)));
		assertEquals(List.of(input(FIRST, 2, SECOND_CAUSE, "second")), sequencer.replay(FIRST));
	}

	@Test
	void failedTickCannotBeRetriedOrPublishedFromTheFailedWindow() {
		var window = new InputReplayWindow<String, String>(FIRST);
		var applied = new ArrayList<String>();
		window.offer(input(FIRST, 1, FIRST_CAUSE, "partially changed"));
		assertThrows(IllegalStateException.class, () -> window.applyTick(d -> {
			applied.add(d.payload());
			throw new IllegalStateException("failed write");
		}));

		assertThrows(IllegalStateException.class, () -> window.applyTick(d -> applied.add(d.payload())));
		assertThrows(IllegalStateException.class, window::snapshot);
		assertEquals(RETIRED, window.offer(input(FIRST, 1, FIRST_CAUSE, "retry")));
		assertEquals(List.of("partially changed"), applied);
	}

	@Test
	void tickCallbackCannotReenterTheWindow() {
		var window = new InputReplayWindow<String, String>(FIRST);
		window.offer(input(FIRST, 1, FIRST_CAUSE, "apply"));
		assertEquals(new InputWatermark<>(FIRST, 1), window.applyTick(d -> {
			assertThrows(IllegalStateException.class, () -> window.applyTick(ignored -> fail("reentrant application")));
			assertThrows(IllegalStateException.class, () -> window.offer(input(FIRST, 2, SECOND_CAUSE, "reentrant")));
			assertThrows(IllegalStateException.class, window::snapshot);
			assertThrows(IllegalStateException.class, window::retire);
		}));
	}

	@Test
	void ownerGenerationStartsAtZeroAndNeverGoesNegative() {
		assertEquals(0L, new InputScope<>(FIRST.target(), FIRST_OWNER, 0).generation());
		assertThrows(IllegalArgumentException.class, () -> new InputScope<>(FIRST.target(), FIRST_OWNER, -1));
	}

	@Test
	void inputSequenceStartsAtOne() {
		assertEquals(1L, input(FIRST, 1, FIRST_CAUSE, "first").sequence());
		assertThrows(IllegalArgumentException.class, () -> input(FIRST, 0, FIRST_CAUSE, "zero"));
		assertThrows(IllegalArgumentException.class, () -> input(FIRST, -1, FIRST_CAUSE, "negative"));
	}

	@Test
	void pauseOfAnotherScopeLeavesTheTargetDelivering() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		sequencer.submit(FIRST_CAUSE, "queued");
		assertFalse(sequencer.pause(NEXT));
		assertEquals(input(FIRST, 1, FIRST_CAUSE, "queued"), sequencer.delivery(FIRST, 1).orElseThrow());
	}

	@Test
	void repeatedAcknowledgementOfTheSameWatermarkIsAccepted() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		sequencer.submit(FIRST_CAUSE, "first");
		assertTrue(sequencer.acknowledge(new InputWatermark<>(FIRST, 1)));
		assertTrue(sequencer.acknowledge(new InputWatermark<>(FIRST, 1)));
		assertEquals(new InputWatermark<>(FIRST, 1), sequencer.acknowledged());
	}

	@Test
	void commitAcceptsAnInstalledSnapshotAtTheLastAssignedInput() {
		var sequencer = new InputSequencer<String, String>(FIRST);
		var window = new InputReplayWindow<String, String>(FIRST);
		sequencer.submit(FIRST_CAUSE, "only");
		window.offer(sequencer.delivery(FIRST, 1).orElseThrow());
		var installed = window.applyTick(ignored -> {});

		assertTrue(sequencer.commit(FIRST, NEXT, installed));
		assertEquals(List.of(input(NEXT, 1, FIRST_CAUSE, "only")), sequencer.replay(NEXT));
	}

	private static InputDelivery<String, String> input(InputScope<String> scope, long sequence, UUID cause, String payload) {
		return new InputDelivery<>(scope, sequence, cause, payload);
	}
}
