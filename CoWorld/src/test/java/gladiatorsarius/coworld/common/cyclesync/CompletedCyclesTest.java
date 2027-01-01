package gladiatorsarius.coworld.common.cyclesync;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.common.cyclesync.CompletedCycles.*;
import static org.junit.jupiter.api.Assertions.*;

class CompletedCyclesTest {
	private static final UUID SESSION = new UUID(0, 1);
	private static final UUID OTHER = new UUID(0, 2);
	private static final History HISTORY = new History("minecraft:overworld", new UUID(0, 3));
	private static final Chunk A = new Chunk("minecraft:overworld", 0, 0);
	private static final Chunk B = new Chunk("minecraft:overworld", 1, 0);
	private static final Map<Chunk, Long> NO_ACKNOWLEDGED_INPUTS = Map.of(A, 0L, B, 0L);

	@Test
	void emptyCycleWithMarkerAdvancesTickButNotVersionAfterExactAcknowledgment() {
		var cycles = receiver();
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 101));
		assertTrue(cycles.ready().isEmpty());
		assertEquals(Admission.BUFFERED, cycles.offerFinalMarker(SESSION, 1));
		var next = cycles.ready().orElseThrow();
		assertTrue(next.records().isEmpty());
		assertEquals(10, cycles.installed().get(HISTORY).tick());
		assertTrue(cycles.noteInstalled(next));
		assertEquals(11, cycles.installed().get(HISTORY).tick());
		assertEquals(4, cycles.installed().get(HISTORY).chunks().get(A).version());
		assertFalse(cycles.noteInstalled(next));
	}

	@Test
	void validProgressRenewsTimerWithoutInstallingEvenWhenRecordsAreMissing() {
		var cycles = receiver();
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(1, 11, 5, 7, Set.of(A, B)), 104));
		assertEquals(Admission.BUFFERED, cycles.offerFinalMarker(SESSION, 1));
		assertEquals(Admission.BUFFERED, cycles.offerRecord(SESSION, 1, record(A, 11, 4, 1)));
		assertTrue(cycles.ready().isEmpty());
		assertEquals(11, cycles.advertised().orElseThrow().frontiers().get(HISTORY).tick());
		assertEquals(10, cycles.installed().get(HISTORY).tick());
		assertFalse(cycles.timedOut(108));
		assertTrue(cycles.timedOut(109));
		assertEquals(Admission.BUFFERED, cycles.offerRecord(SESSION, 1, record(B, 11, 6, 2)));
		assertEquals(Set.of(A, B), cycles.ready().orElseThrow().records().keySet());
	}

	@Test
	void duplicateOldAndInvalidHeartbeatsDoNotRenewTheTimer() {
		var cycles = receiver();
		var recent = header(2, 12, 4, 6, Set.of());
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, recent, 102));
		assertEquals(Admission.DUPLICATE, cycles.offerHeader(SESSION, recent, 103));
		assertEquals(Admission.BUFFERED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 104));
		assertEquals(Admission.INVALID, cycles.offerHeader(SESSION, header(3, 12, 4, 6, Set.of()), 105));
		assertEquals(Admission.WRONG_SESSION, cycles.offerHeader(OTHER, header(3, 13, 4, 6, Set.of()), 106));
		assertTrue(cycles.timedOut(107));
	}

	@Test
	void aFullyReceivedSuccessorWaitsForItsPredecessorToInstall() {
		var cycles = receiver();
		cycles.offerHeader(SESSION, header(2, 12, 5, 6, Set.of()), 102);
		cycles.offerFinalMarker(SESSION, 2);
		assertTrue(cycles.ready().isEmpty());
		cycles.offerHeader(SESSION, header(1, 11, 5, 6, Set.of(A)), 103);
		cycles.offerFinalMarker(SESSION, 1);
		cycles.offerRecord(SESSION, 1, record(A, 11, 4, 1));
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));
		assertEquals(12, cycles.installed().get(HISTORY).tick());
		assertEquals(5, cycles.installed().get(HISTORY).chunks().get(A).version());
	}

	@Test
	void wrongReceiptOrFailedInstallationCannotPublishAnyFrontier() {
		var cycles = receiver();
		var foreign = receiver();
		var header = header(1, 11, 4, 6, Set.of());
		cycles.offerHeader(SESSION, header, 101);
		foreign.offerHeader(SESSION, header, 101);
		cycles.offerFinalMarker(SESSION, 1);
		foreign.offerFinalMarker(SESSION, 1);
		var next = cycles.ready().orElseThrow();
		assertFalse(cycles.noteInstalled(foreign.ready().orElseThrow()));
		assertTrue(cycles.noteInstallFailed(next));
		assertFalse(cycles.noteInstalled(next));
		assertTrue(cycles.needsSnapshot());
		assertEquals(10, cycles.installed().get(HISTORY).tick());
	}

	@Test
	void pausedOwnershipDoesNotTickAndLastDepartureDisarmsTimeout() {
		var cycles = receiver();
		var fence = cycles.beginBaselineFence(0);
		assertTrue(cycles.noteDrainedBaselineInstalled(fence, cycles.installed(), Set.of(HISTORY), NO_ACKNOWLEDGED_INPUTS, 101));
		assertEquals(Admission.INVALID, cycles.offerHeader(SESSION, header(1, 10, 4, 6, Set.of()), 104));
		assertTrue(cycles.timedOut(105));
		cycles.retireOwnership(105);
		assertFalse(cycles.timedOut(500));
	}

	@Test
	void generationChangeRetiresQueuedCandidatesAndRejectsFormerOwnerProgress() {
		var cycles = receiver();
		cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 101);
		cycles.offerFinalMarker(SESSION, 1);
		var retired = cycles.ready().orElseThrow();
		var fence = cycles.beginBaselineFence(1);
		assertTrue(cycles.noteFencedBaselineInstalled(fence, Map.of(HISTORY, frontier(8, 11, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 102));
		assertFalse(cycles.noteInstalled(retired));
		assertEquals(Admission.INVALID, cycles.offerHeader(SESSION, header(2, 12, 4, 6, Set.of()), 104));
		assertTrue(cycles.timedOut(106));
	}

	@Test
	void rejectsRegressingWatermarksAndFabricatedVersionChanges() {
		var cycles = receiver();
		var lowerInput = new Frontier(7, 11, Map.of(A, new Boundary(4, 1), B, new Boundary(6, 2)), Set.of());
		assertEquals(Admission.INVALID, cycles.offerHeader(SESSION, new Header(1, Map.of(HISTORY, lowerInput), Set.of(), 1), 102));
		assertEquals(Admission.INVALID, cycles.offerHeader(SESSION, header(1, 11, 5, 6, Set.of()), 103));
		assertTrue(cycles.timedOut(105));
	}

	@Test
	void bufferLimitDoesNotTurnValidAdvertisedProgressIntoInstalledState() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 5, 1, 8);
		assertEquals(Admission.ADVANCED_UNBUFFERED, cycles.offerHeader(SESSION, header(2, 12, 4, 6, Set.of()), 102));
		assertEquals(Admission.BUFFERED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 103));
		assertEquals(12, cycles.advertised().orElseThrow().frontiers().get(HISTORY).tick());
		assertTrue(cycles.ready().isEmpty());
		assertTrue(cycles.timedOut(107));
	}

	@Test
	void aMissingPredecessorCanEvictFutureBufferedDataWithoutEvictingItsHeartbeat() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 5, 8, 9);
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(2, 12, 5, 6, Set.of()), 102));
		assertEquals(Admission.BUFFERED, cycles.offerHeader(SESSION, header(1, 11, 5, 6, Set.of(A)), 103));
		assertEquals(Admission.NEED_HEADER, cycles.offerFinalMarker(SESSION, 2));
		assertEquals(Admission.BUFFERED, cycles.offerRecord(SESSION, 1, record(A, 11, 4, 1)));
		cycles.offerFinalMarker(SESSION, 1);
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));
		assertEquals(2, cycles.advertised().orElseThrow().sequence());
		assertEquals(Admission.BUFFERED, cycles.offerHeader(SESSION, header(2, 12, 5, 6, Set.of()), 104));
		assertTrue(cycles.timedOut(107));
	}

	@Test
	void distinctHistoriesMaintainSeparateTicksAndAnExplicitlyPausedHistoryDoesNotAdvance() {
		var frozen = new History("minecraft:the_nether", new UUID(0, 4));
		var frozenFrontier = new Frontier(3, 45, Map.of(), Set.of(new UUID(0, 5)));
		var initial = Map.of(HISTORY, frontier(7, 10, 4, 6), frozen, frozenFrontier);
		var cycles = new CompletedCycles(SESSION, 0, initial, Set.of(frozen), NO_ACKNOWLEDGED_INPUTS, 100, 5, 8, 1024);
		var next = Map.of(HISTORY, frontier(7, 11, 4, 6), frozen, frozenFrontier);
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, new Header(1, next, Set.of(), 12), 103));
		cycles.offerFinalMarker(SESSION, 1);
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));
		assertEquals(11, cycles.installed().get(HISTORY).tick());
		assertEquals(45, cycles.installed().get(frozen).tick());
		assertFalse(cycles.timedOut(105));
	}

	@Test
	void conflictingRecordWithdrawsPreparedCandidateWithoutAdvancingTheFrontier() {
		var cycles = receiver();
		cycles.offerHeader(SESSION, header(1, 11, 5, 6, Set.of(A)), 101);
		cycles.offerFinalMarker(SESSION, 1);
		cycles.offerRecord(SESSION, 1, record(A, 11, 4, 1));
		var next = cycles.ready().orElseThrow();
		assertEquals(Admission.DUPLICATE, cycles.offerRecord(SESSION, 1, record(A, 11, 4, 1)));
		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerRecord(SESSION, 1, record(A, 11, 4, 2)));
		assertFalse(cycles.noteInstalled(next));
		assertTrue(cycles.ready().isEmpty());
		assertEquals(0, cycles.installedSequence());
	}

	@Test
	void replacementCannotRetireOldAuthorityWithInputAlreadyAcknowledgedButMissingFromSnapshot() {
		var initial = Map.of(HISTORY, new Frontier(7, 10, Map.of(A, new Boundary(4, 0)), Set.of()));
		var cycles = new CompletedCycles(SESSION, 0, initial, Set.of(), Map.of(A, 0L), 100, 5, 8, 1024);
		var progressed = Map.of(HISTORY, new Frontier(7, 11, Map.of(A, new Boundary(4, 1)), Set.of()));
		cycles.offerHeader(SESSION, new Header(1, progressed, Set.of(), 8), 101);
		cycles.offerFinalMarker(SESSION, 1);
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));
		var next = Map.of(HISTORY, new Frontier(7, 12, Map.of(A, new Boundary(4, 1)), Set.of()));
		cycles.offerHeader(SESSION, new Header(2, next, Set.of(), 8), 102);
		cycles.offerFinalMarker(SESSION, 2);
		var stillOwned = cycles.ready().orElseThrow();
		var staleSnapshot = Map.of(HISTORY, new Frontier(8, 12, Map.of(A, new Boundary(4, 0)), Set.of()));
		var floor = Map.of(A, 1L);

		var fence = cycles.beginBaselineFence(2);
		assertFalse(cycles.baselineIncludesAcknowledgedInputs(staleSnapshot, floor));
		assertThrows(IllegalArgumentException.class,
			() -> cycles.noteFencedBaselineInstalled(fence, staleSnapshot, Set.of(), floor, 102));
		assertEquals(progressed, cycles.installed());
		assertSame(stillOwned, cycles.ready().orElseThrow());
	}

	@Test
	void freshDestinationCannotBootstrapBelowTheSequencerFloorOrWithUnknownFloor() {
		var oldSnapshot = Map.of(HISTORY, new Frontier(8, 10, Map.of(A, new Boundary(4, 0)), Set.of()));
		assertThrows(IllegalArgumentException.class,
			() -> new CompletedCycles(SESSION, 0, oldSnapshot, Set.of(), Map.of(A, 1L), 100, 5, 8, 1024));
		assertThrows(IllegalArgumentException.class,
			() -> new CompletedCycles(SESSION, 0, oldSnapshot, Set.of(), Map.of(), 100, 5, 8, 1024));
	}

	@Test
	void laterAdvertisementsCannotEraseTheExactIdentityOfAnUnbufferedCycle() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 8, 1, 32);
		var second = new Frontier(7, 12, Map.of(A, new Boundary(4, 3), B, new Boundary(6, 2)), Set.of());
		var third = new Frontier(7, 13, second.chunks(), Set.of());
		assertEquals(Admission.ADVANCED_UNBUFFERED, cycles.offerHeader(SESSION, new Header(2, Map.of(HISTORY, second), Set.of(), 8), 102));
		assertEquals(Admission.ADVANCED_UNBUFFERED, cycles.offerHeader(SESSION, new Header(3, Map.of(HISTORY, third), Set.of(), 8), 103));
		cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 104);
		cycles.offerFinalMarker(SESSION, 1);
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));

		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(2, 12, 4, 6, Set.of()), 105));
		assertEquals(1, cycles.installedSequence());
		assertEquals(3, cycles.advertised().orElseThrow().sequence());
	}

	@Test
	void requiredRecordThatCannotFitItsOwnBatchRequestsSnapshot() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 8, 2, 16);
		cycles.offerHeader(SESSION, header(1, 11, 5, 6, Set.of(A)), 101);
		cycles.offerHeader(SESSION, header(2, 12, 5, 6, Set.of()), 102);

		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerRecord(SESSION, 1, new Change(A, 7, 11, 4, new byte[9])));
		assertTrue(cycles.needsSnapshot());
		assertTrue(cycles.ready().isEmpty());
	}

	@Test
	void oversizedRequiredHeaderStillAdvertisesLivenessButRequiresSnapshot() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 5, 2, 7);
		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 104));
		assertFalse(cycles.timedOut(105));
		assertTrue(cycles.needsSnapshot());
		assertEquals(1, cycles.advertised().orElseThrow().sequence());
		assertEquals(0, cycles.installedSequence());
	}

	@Test
	void exhaustingHeaderEvidenceRequiresACompleteCoveringBaseline() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 5, 1, 8, 2);
		cycles.offerHeader(SESSION, header(2, 12, 4, 6, Set.of()), 102);
		cycles.offerHeader(SESSION, header(3, 13, 4, 6, Set.of()), 103);
		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(4, 14, 4, 6, Set.of()), 104));
		assertTrue(cycles.ready().isEmpty());
		assertThrows(IllegalArgumentException.class, () -> cycles.beginBaselineFence(3));
		var fence = cycles.beginBaselineFence(4);
		assertFalse(cycles.isFenceDrained(fence));
		assertTrue(cycles.noteFencedBaselineInstalled(fence, Map.of(HISTORY, frontier(7, 14, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 104));
		assertFalse(cycles.needsSnapshot());
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(5, 15, 4, 6, Set.of()), 105));
	}

	@Test
	void resumeCannotChangePendingCyclesPauseEpochAndCanDrainOldEpochFirst() {
		var other = new History("minecraft:overworld", new UUID(0, 4));
		var pausedFrontier = new Frontier(7, 11, Map.of(A, new Boundary(4, 2)), Set.of());
		var first = Map.of(HISTORY, pausedFrontier, other, new Frontier(9, 51, Map.of(B, new Boundary(6, 2)), Set.of()));
		var second = Map.of(HISTORY, pausedFrontier, other, new Frontier(9, 52, first.get(other).chunks(), Set.of()));
		var third = Map.of(HISTORY, pausedFrontier, other, new Frontier(9, 53, first.get(other).chunks(), Set.of()));
		var cycles = new CompletedCycles(SESSION, 1, first, Set.of(HISTORY), NO_ACKNOWLEDGED_INPUTS, 100, 8, 3, 32);
		cycles.offerHeader(SESSION, new Header(2, second, Set.of(), 8), 101);
		cycles.offerHeader(SESSION, new Header(3, third, Set.of(), 8), 102);

		var fence = cycles.beginBaselineFence(3);
		assertFalse(cycles.isFenceDrained(fence));
		assertFalse(cycles.noteDrainedBaselineInstalled(fence, first, Set.of(), NO_ACKNOWLEDGED_INPUTS, 102));
		cycles.offerFinalMarker(SESSION, 2);
		cycles.offerFinalMarker(SESSION, 3);
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));
		assertTrue(cycles.noteDrainedBaselineInstalled(fence, cycles.installed(), Set.of(), NO_ACKNOWLEDGED_INPUTS, 102));
		var fourth = Map.of(HISTORY, new Frontier(7, 12, pausedFrontier.chunks(), Set.of()),
			other, new Frontier(9, 54, first.get(other).chunks(), Set.of()));
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, new Header(4, fourth, Set.of(), 8), 103));
	}

	@Test
	void groupOnlyHistoryInstallsItsOwnChangedRecordAndCannotInstallItAsEmpty() {
		var group = new Group("minecraft:overworld", new UUID(0, 6));
		var baseline = new Frontier(4, 20, Map.of(), Set.of(group.id()));
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, baseline), Set.of(), Map.of(), 100, 5, 2, 16);
		var frontier = new Frontier(4, 21, Map.of(), Set.of(group.id()));
		cycles.offerHeader(SESSION, new Header(1, Map.of(HISTORY, frontier), Set.of(group), 8), 101);
		cycles.offerFinalMarker(SESSION, 1);
		assertTrue(cycles.ready().isEmpty());
		var wrongDimension = new Group("minecraft:the_nether", group.id());
		assertEquals(Admission.INVALID, cycles.offerRecord(SESSION, 1, Change.group(wrongDimension, 4, 21, new byte[]{1})));
		assertEquals(Admission.INVALID, cycles.offerRecord(SESSION, 1, Change.group(group, 3, 21, new byte[]{1})));
		assertEquals(Admission.BUFFERED, cycles.offerRecord(SESSION, 1, Change.group(group, 4, 21, new byte[]{1})));
		var next = cycles.ready().orElseThrow();
		assertArrayEquals(new byte[]{1}, next.records().get(group).encoded());
		assertTrue(cycles.noteInstalled(next));
	}

	@Test
	void sourceFenceKeepsADelayedRecoverySnapshotInstallableAtItsExactCut() {
		var cycles = receiver();
		cycles.offerHeader(SESSION, header(1, 11, 5, 6, Set.of(A)), 101);
		cycles.offerFinalMarker(SESSION, 1);
		cycles.offerRecord(SESSION, 1, record(A, 11, 4, 1));
		assertTrue(cycles.noteInstallFailed(cycles.ready().orElseThrow()));
		var fence = cycles.beginBaselineFence(1);

		assertEquals(Admission.BEYOND_FENCE, cycles.offerHeader(SESSION, header(2, 12, 6, 6, Set.of(A)), 104));
		assertEquals(Admission.BEYOND_FENCE, cycles.offerFinalMarker(SESSION, 2));
		assertEquals(Admission.BEYOND_FENCE, cycles.offerRecord(SESSION, 2, record(A, 12, 5, 2)));
		assertEquals(1, cycles.advertised().orElseThrow().sequence());
		assertTrue(cycles.noteFencedBaselineInstalled(fence, Map.of(HISTORY, frontier(7, 11, 5, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 105));
		assertEquals(1, cycles.installedSequence());
		assertTrue(cycles.timedOut(106));
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(2, 12, 6, 6, Set.of(A)), 105));
		assertFalse(cycles.noteFencedBaselineInstalled(fence, Map.of(HISTORY, frontier(7, 11, 5, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 105));
	}

	@Test
	void abortingTheFenceResumesTheOldEpochAndRevokesTheExactInstallReceipt() {
		var cycles = receiver();
		var first = cycles.beginBaselineFence(0);
		assertEquals(Admission.BEYOND_FENCE, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 101));
		assertTrue(cycles.abortBaselineFence(first));
		var next = cycles.beginBaselineFence(0);
		assertFalse(cycles.abortBaselineFence(first));
		assertFalse(cycles.noteFencedBaselineInstalled(first, cycles.installed(), Set.of(), NO_ACKNOWLEDGED_INPUTS, 101));
		assertTrue(cycles.abortBaselineFence(next));
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 101));
	}

	@Test
	void partialDepartureCannotRebaseAheadOfAnOldEpochCycleStillInTransit() {
		var other = new History("minecraft:overworld", new UUID(0, 4));
		var firstA = new Frontier(7, 10, Map.of(A, new Boundary(4, 2)), Set.of());
		var firstB = new Frontier(9, 50, Map.of(B, new Boundary(6, 2)), Set.of());
		var baseline = Map.of(HISTORY, firstA, other, firstB);
		var cycles = new CompletedCycles(SESSION, 0, baseline, Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 8, 3, 32);
		assertEquals(0, cycles.installedSequence());
		assertTrue(cycles.advertised().isEmpty());
		var fence = cycles.beginBaselineFence(1);
		assertFalse(cycles.noteDrainedBaselineInstalled(fence, Map.of(other, firstB), Set.of(), NO_ACKNOWLEDGED_INPUTS, 101));
		assertEquals(baseline, cycles.installed());

		var nextA = new Frontier(7, 11, firstA.chunks(), Set.of());
		var nextB = new Frontier(9, 51, firstB.chunks(), Set.of());
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, new Header(1, Map.of(HISTORY, nextA, other, nextB), Set.of(), 8), 102));
		cycles.offerFinalMarker(SESSION, 1);
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));
		assertTrue(cycles.isFenceDrained(fence));
		assertTrue(cycles.noteDrainedBaselineInstalled(fence, Map.of(other, nextB), Set.of(), NO_ACKNOWLEDGED_INPUTS, 102));

		var newScope = new Frontier(9, 52, firstB.chunks(), Set.of());
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, new Header(2, Map.of(other, newScope), Set.of(), 8), 103));
		cycles.offerFinalMarker(SESSION, 2);
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));
		assertEquals(Map.of(other, newScope), cycles.installed());
	}

	@Test
	void installedScopeReadsInstalledFrontiersAndPausesNotAnUninstalledCycle() {
		var frozen = new History("minecraft:the_nether", new UUID(0, 4));
		var frozenFrontier = new Frontier(3, 45, Map.of(), Set.of(new UUID(0, 5)));
		var baseline = Map.of(HISTORY, frontier(7, 10, 4, 6), frozen, frozenFrontier);
		var cycles = new CompletedCycles(SESSION, 5, baseline, Set.of(frozen), NO_ACKNOWLEDGED_INPUTS, 100, 5, 8, 1024);
		var next = Map.of(HISTORY, frontier(7, 11, 4, 6), frozen, frozenFrontier);
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, new Header(6, next, Set.of(), 8), 101));
		assertEquals(Admission.BUFFERED, cycles.offerFinalMarker(SESSION, 6));

		var scope = cycles.installedScope(SESSION).orElseThrow();

		assertEquals(5, scope.sequence());
		assertEquals(baseline, scope.frontiers());
		assertEquals(Set.of(frozen), scope.paused());
	}

	@Test
	void installedScopeRemainsUnchangedAfterReceiverRebases() {
		var cycles = receiver();
		var scope = cycles.installedScope(SESSION).orElseThrow();
		var fence = cycles.beginBaselineFence(2);

		assertTrue(cycles.noteFencedBaselineInstalled(fence, Map.of(HISTORY, frontier(7, 12, 4, 6)),
			Set.of(HISTORY), NO_ACKNOWLEDGED_INPUTS, 102));

		assertEquals(0, scope.sequence());
		assertEquals(Map.of(HISTORY, frontier(7, 10, 4, 6)), scope.frontiers());
		assertTrue(scope.paused().isEmpty());
		var replacement = cycles.installedScope(SESSION).orElseThrow();
		assertEquals(2, replacement.sequence());
		assertEquals(Map.of(HISTORY, frontier(7, 12, 4, 6)), replacement.frontiers());
		assertEquals(Set.of(HISTORY), replacement.paused());
	}

	@Test
	void installedScopeRejectsWrongSession() {
		assertTrue(receiver().installedScope(OTHER).isEmpty());
	}

	@Test
	void installedScopeRejectsEvenADrainedActiveFence() {
		var cycles = receiver();
		var fence = cycles.beginBaselineFence(0);
		assertTrue(cycles.isFenceDrained(fence));

		assertTrue(cycles.installedScope(SESSION).isEmpty());
	}

	@Test
	void installedScopeRejectsReceiverThatNeedsASnapshot() {
		var cycles = receiver();
		cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 101);
		cycles.offerFinalMarker(SESSION, 1);
		assertTrue(cycles.noteInstallFailed(cycles.ready().orElseThrow()));

		assertTrue(cycles.installedScope(SESSION).isEmpty());
	}

	/**
	 * The smallest limit each field accepts, which is where a boundary mutant of the guard shows: a receiver built with
	 * one of everything is valid, and one built with a zero in any of the four is not.
	 */
	@Test
	void acceptsEveryLimitAtOne() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 1, 1, 1, 1);

		assertEquals(0, cycles.installedSequence());
		assertEquals(10, cycles.installed().get(HISTORY).tick());
	}

	@Test
	void refusesATimeoutOfZeroTicks() {
		assertThrows(IllegalArgumentException.class, () -> new CompletedCycles(SESSION, 0,
			Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 0, 1, 1, 1));
	}

	@Test
	void refusesAZeroCycleBuffer() {
		assertThrows(IllegalArgumentException.class, () -> new CompletedCycles(SESSION, 0,
			Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 1, 0, 1, 1));
	}

	@Test
	void refusesAZeroByteBuffer() {
		assertThrows(IllegalArgumentException.class, () -> new CompletedCycles(SESSION, 0,
			Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 1, 1, 0, 1));
	}

	@Test
	void refusesZeroEvidenceHeaders() {
		assertThrows(IllegalArgumentException.class, () -> new CompletedCycles(SESSION, 0,
			Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 1, 1, 1, 0));
	}

	/**
	 * A cycle at the sequence already installed is behind this receiver, not a new one: the boundary between "the
	 * predecessor of the next cycle" and "a cycle that is already installed" is the installed sequence itself.
	 */
	@Test
	void refusesACycleAtTheInstalledSequenceAsStale() {
		var cycles = new CompletedCycles(SESSION, 1, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 5, 8, 1024);

		assertEquals(Admission.STALE, cycles.offerHeader(SESSION, header(1, 10, 4, 6, Set.of()), 101));
		assertEquals(Admission.STALE, cycles.offerRecord(SESSION, 1, record(A, 10, 4, 1)));
	}

	/**
	 * Every admission boundary below is a guard a peer's frame has to cross, and each test offers the one frame that
	 * sits exactly on it: a cycle at the installed sequence, at the baseline tick, at the fence's own cut.
	 */
	@Test
	void aFenceReportsTheCutItCovers() {
		var fence = receiver().beginBaselineFence(3);

		assertEquals(3, fence.sequence());
	}

	/** A rebase may not move a chunk's acknowledged input backwards, even when the caller's own floor is low enough. */
	@Test
	void aRebaseCannotLowerAnInstalledChunksInputWatermark() {
		var cycles = receiver();
		var lowered = Map.of(HISTORY, new Frontier(7, 12, Map.of(A, new Boundary(4, 1), B, new Boundary(6, 2)), Set.of()));

		assertFalse(cycles.baselineIncludesAcknowledgedInputs(lowered, NO_ACKNOWLEDGED_INPUTS));
	}

	@Test
	void anInventoryTargetThisSessionDoesNotOwnIsInvalid() {
		var stranger = new Chunk("minecraft:overworld", 9, 9);
		var header = new Header(1, Map.of(HISTORY, frontier(7, 11, 4, 6)), Set.of(stranger), 8);

		assertEquals(Admission.INVALID, receiver().offerHeader(SESSION, header, 101));
	}

	@Test
	void aHeaderWithADifferentHistorySetIsInvalid() {
		var other = new History("minecraft:the_nether", new UUID(0, 4));
		var header = new Header(1, Map.of(HISTORY, frontier(7, 11, 4, 6),
			other, new Frontier(3, 45, Map.of(), Set.of(new UUID(0, 5)))), Set.of(), 8);

		assertEquals(Admission.INVALID, receiver().offerHeader(SESSION, header, 101));
	}

	/** A paused history is frozen: a chunk that moves while its history is paused cannot be admitted. */
	@Test
	void aPausedHistoryThatMovesAChunkWithoutListingItIsInvalid() {
		var nether = new Chunk("minecraft:the_nether", 0, 0);
		var frozen = new History("minecraft:the_nether", new UUID(0, 4));
		var initial = Map.of(HISTORY, frontier(7, 10, 4, 6), frozen, new Frontier(3, 45, Map.of(nether, new Boundary(2, 0)), Set.of()));
		var cycles = new CompletedCycles(SESSION, 0, initial, Set.of(frozen),
			Map.of(A, 0L, B, 0L, nether, 0L), 100, 5, 8, 1024);
		var moved = Map.of(HISTORY, frontier(7, 11, 4, 6),
			frozen, new Frontier(3, 45, Map.of(nether, new Boundary(3, 0)), Set.of()));

		assertEquals(Admission.INVALID, cycles.offerHeader(SESSION, new Header(1, moved, Set.of(), 12), 103));
	}

	/** A cycle offered at the very tick its baseline installed is in time; the timer starts at that tick. */
	@Test
	void aCycleAtTheBaselineTickIsStillInTime() {
		var cycles = receiver();

		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 100));
		assertFalse(cycles.timedOut(99));
		assertTrue(cycles.timedOut(105));
	}

	@Test
	void aHeaderBehindAPendingSnapshotIsRefusedAsSnapshotRequired() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 5, 2, 7);
		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 104));

		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(2, 12, 4, 6, Set.of()), 105));
		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerRecord(SESSION, 2, record(A, 12, 4, 1)));
		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerFinalMarker(SESSION, 2));
	}

	/**
	 * The cycle that asked for the snapshot keeps the identity it advertised: the same sequence with other frontiers is
	 * a different cycle, not a new one, and it cannot be measured against the installed state instead.
	 */
	@Test
	void aSecondIdentityForTheAdvertisedSequenceStillAsksForTheSnapshot() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 5, 2, 7);
		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 104));

		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(1, 15, 4, 6, Set.of()), 105));
	}

	@Test
	void aRecordBeforeItsHeaderNeedsTheHeader() {
		assertEquals(Admission.NEED_HEADER, receiver().offerRecord(SESSION, 1, record(A, 11, 4, 1)));
	}

	@Test
	void aRecordWhoseBaseVersionDoesNotFollowTheHeaderIsInvalid() {
		var cycles = receiver();
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(1, 11, 5, 6, Set.of(A)), 101));

		assertEquals(Admission.INVALID, cycles.offerRecord(SESSION, 1, record(A, 11, 3, 1)));
	}

	/** A record for the newest buffered cycle cannot evict that cycle's own batch to make room for itself. */
	@Test
	void aRecordForTheNewestBufferedCycleCannotEvictItsOwnBatch() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 5, 8, 12);
		assertEquals(Admission.ADVANCED,
			cycles.offerHeader(SESSION, new Header(1, Map.of(HISTORY, frontier(7, 11, 5, 6)), Set.of(A), 6), 101));
		assertEquals(Admission.ADVANCED,
			cycles.offerHeader(SESSION, new Header(2, Map.of(HISTORY, frontier(7, 12, 5, 7)), Set.of(B), 6), 102));

		assertEquals(Admission.BUFFER_FULL, cycles.offerRecord(SESSION, 2, record(B, 12, 6, 1)));
	}

	@Test
	void aCycleHeaderTooLargeForAnyBufferIsNotBuffered() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 5, 8, 9);

		assertEquals(Admission.ADVANCED_UNBUFFERED,
			cycles.offerHeader(SESSION, new Header(2, Map.of(HISTORY, frontier(7, 12, 4, 6)), Set.of(), 10), 102));
	}

	@Test
	void aStaleFinalMarkerIsRefused() {
		assertEquals(Admission.STALE, receiver().offerFinalMarker(SESSION, 0));
	}

	@Test
	void aSecondFinalMarkerForTheSameCycleIsADuplicate() {
		var cycles = receiver();
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 101));
		assertEquals(Admission.BUFFERED, cycles.offerFinalMarker(SESSION, 1));

		assertEquals(Admission.DUPLICATE, cycles.offerFinalMarker(SESSION, 1));
	}

	/** A record at the fence's own cut is inside the old epoch; only traffic above the cut is beyond it. */
	@Test
	void aRecordAtTheFencedCutIsNotBeyondIt() {
		var cycles = receiver();
		cycles.beginBaselineFence(1);

		assertEquals(Admission.NEED_HEADER, cycles.offerRecord(SESSION, 1, record(A, 11, 4, 1)));
	}

	@Test
	void aStaleInstallReceiptReportsNoFailure() {
		assertFalse(receiver().noteInstallFailed(null));
	}

	private static CompletedCycles receiver() {
		return new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(), NO_ACKNOWLEDGED_INPUTS, 100, 5, 8, 1024);
	}

	private static Frontier frontier(long generation, long tick, long a, long b) {
		return new Frontier(generation, tick, Map.of(A, new Boundary(a, 2), B, new Boundary(b, 2)), Set.of());
	}

	private static Header header(long sequence, long tick, long a, long b, Set<Chunk> changes) {
		return new Header(sequence, Map.of(HISTORY, frontier(7, tick, a, b)), changes, 8);
	}

	private static Change record(Chunk target, long tick, long base, int payload) {
		return new Change(target, 7, tick, base, new byte[]{(byte) payload});
	}

	@Test
	void thePayloadAccessorHandsOutTheRecordsOwnBytesAndEncodedCopies() {
		var group = new Group("minecraft:overworld", new UUID(0, 7));
		byte[] payload = {1, 2, 3};
		var change = Change.group(group, 1L, 2L, payload);

		assertNotSame(payload, change.encodedPayload(), "the record copies what it is handed");
		assertSame(change.encodedPayload(), change.encodedPayload(), "the accessor does not copy per call");
		assertNotSame(change.encoded(), change.encoded(), "encoded() copies on every call");
		assertArrayEquals(change.encodedPayload(), change.encoded(), "and the copy is the same payload");
		assertEquals(3, change.length(), "the size comes from the same array without copying it");
	}

	@Test
	void aBoundaryAtTheFirstVersionIsAllowed() {
		var boundary = new Boundary(0, 0);

		assertEquals(0, boundary.version(), "a boundary at version zero is not negative");
		assertEquals(0, boundary.lastAppliedInput());
	}

	@Test
	void aFrontierAtTheFirstGenerationAndTickIsAllowed() {
		var frontier = new Frontier(0, 0, Map.of(A, new Boundary(0, 0)), Set.of());

		assertEquals(0, frontier.generation(), "a frontier at generation zero is not negative");
		assertEquals(0, frontier.tick());
	}

	@Test
	void aChangeAtTheFirstGenerationAndTickIsAllowed() {
		var change = new Change(A, 0, 0, OptionalLong.of(0), new byte[] {1});

		assertEquals(0, change.generation(), "a change at generation zero is not negative");
		assertEquals(0, change.tick());
	}


	@Test
	void aRequiredRecordThatCannotFitAfterAnInstallStillAsksForASnapshot() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 8, 2, 16);
		cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 101);
		cycles.offerFinalMarker(SESSION, 1);
		assertTrue(cycles.noteInstalled(cycles.ready().orElseThrow()));
		assertEquals(1, cycles.installedSequence());
		cycles.offerHeader(SESSION, header(2, 12, 5, 6, Set.of(A)), 102);

		assertEquals(Admission.SNAPSHOT_REQUIRED,
			cycles.offerRecord(SESSION, 2, new Change(A, 7, 12, 4, new byte[9])),
			"the very next cycle after an install must ask for a snapshot, not a fuller buffer");
	}


	@Test
	void anAdvertisedHeartbeatIsTheReferenceWhileASnapshotIsNeeded() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 5, 2, 7);
		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 104));
		assertEquals(1, cycles.advertised().orElseThrow().sequence());

		assertEquals(Admission.INVALID, cycles.offerHeader(SESSION, header(2, 12, 5, 6, Set.of()), 105),
			"a header one version past the advertised heartbeat was admitted while a snapshot is needed");
	}


	@Test
	void aHeaderAtTheAdvertisedSequenceIsMeasuredAgainstWhatWasInstalled() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 5, 2, 7);
		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 104));

		// The same sequence as the advertised heartbeat, carrying the change that heartbeat did not: it steps one
		// version from what was installed, which is a whole sequence away, not zero.
		assertEquals(Admission.SNAPSHOT_REQUIRED,
			cycles.offerHeader(SESSION, header(1, 11, 5, 6, Set.of(A)), 105),
			"a header at the advertised sequence was compared with itself instead of with what was installed");
	}



	@Test
	void theBytesOfEveryBufferedCycleAreCountedTowardsTheNextOne() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 5, 1024, 16);
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 101));
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(2, 12, 4, 6, Set.of()), 102));

		assertEquals(Admission.ADVANCED_UNBUFFERED,
			cycles.offerHeader(SESSION, header(3, 13, 4, 6, Set.of()), 103),
			"a third cycle was buffered past the buffer's own byte bound");
	}

	@Test
	void aFencedBaselineOverAnInstalledScopeDoesNotRenewTheTimer() {
		var cycles = receiver();
		var fence = cycles.beginBaselineFence(1);

		assertTrue(cycles.noteFencedBaselineInstalled(fence, Map.of(HISTORY, frontier(7, 12, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 200));
		assertTrue(cycles.timedOut(204), "installing a baseline renewed the reclaim timer it must not renew");
	}


	@Test
	void theBytesOfEveryBufferedRecordAreCountedTowardsTheNextOne() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 5, 1024, 26);
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(1, 11, 5, 6, Set.of(A)), 101));
		assertEquals(Admission.BUFFERED, cycles.offerRecord(SESSION, 1, record(A, 11, 4, 1)));
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(2, 12, 5, 7, Set.of(B)), 102));
		assertEquals(Admission.BUFFERED, cycles.offerRecord(SESSION, 2, record(B, 12, 6, 2)));
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(3, 13, 6, 7, Set.of(A)), 103));

		assertEquals(Admission.BUFFER_FULL, cycles.offerRecord(SESSION, 3, record(A, 13, 5, 3)),
			"a third record was buffered past the buffer's own byte bound");
	}

	@Test
	void aBaselineInstallForgetsTheEvidenceOfTheCyclesItReplaced() {
		var cycles = receiver();
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 101));
		var fence = cycles.beginBaselineFence(2);
		assertTrue(cycles.noteFencedBaselineInstalled(fence, Map.of(HISTORY, frontier(7, 12, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 102));

		assertEquals(Admission.INVALID, cycles.offerHeader(SESSION, header(3, 13, 5, 6, Set.of()), 103),
			"a header was measured against evidence the baseline install had discarded");
	}

	@Test
	void aSnapshotRequestForgetsTheEvidenceOfTheCyclesItDropped() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(HISTORY, frontier(7, 10, 4, 6)), Set.of(),
			NO_ACKNOWLEDGED_INPUTS, 100, 5, 5, 1024, 2);
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(1, 11, 4, 6, Set.of()), 101));
		assertEquals(Admission.ADVANCED, cycles.offerHeader(SESSION, header(3, 13, 5, 6, Set.of(A)), 102));
		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(4, 14, 5, 6, Set.of()), 103));

		assertEquals(Admission.SNAPSHOT_REQUIRED, cycles.offerHeader(SESSION, header(2, 12, 5, 6, Set.of()), 104),
			"a header was measured against evidence the snapshot request had discarded");
	}

	@Test
	void aFirstBaselineInstallStartsTheTimer() {
		var cycles = new CompletedCycles(SESSION, 0, Map.of(), Set.of(), Map.of(), 100, 5, 8, 1024);
		var fence = cycles.beginBaselineFence(1);

		assertTrue(cycles.noteFencedBaselineInstalled(fence, Map.of(HISTORY, frontier(7, 12, 4, 6)), Set.of(),
			Map.of(A, 0L, B, 0L), 200));
		assertFalse(cycles.timedOut(204), "the first baseline install did not start the reclaim timer at its own tick");
	}

}
