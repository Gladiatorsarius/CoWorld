package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.ScopeState;
import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts.Facts;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FixedChunkCycleFactsTest {
	private static final String DIMENSION = "minecraft:overworld";
	private static final History FIRST = new History(DIMENSION, new UUID(0, 1));
	private static final History SECOND = new History(DIMENSION, new UUID(0, 2));
	private static final Chunk A = new Chunk(DIMENSION, 1, 2);
	private static final Chunk B = new Chunk(DIMENSION, 3, 4);
	private static final Chunk C = new Chunk(DIMENSION, -1, -2);
	private static final Boundary BEFORE = new Boundary(7, 4);
	private static final Boundary CHANGED = new Boundary(8, 5);
	private static final Boundary UNCHANGED = new Boundary(7, 5);
	private static final Map<History, Frontier> SINGLE = Map.of(FIRST, frontier(3, 40, A, BEFORE));
	private static final Facts ROW = new Facts(FIRST, A, 3, 41, CHANGED, true);

	@Test
	void coversEveryDeclaredChunkAndPreservesEachHistoryClock() {
		var previous = Map.of(FIRST, new Frontier(3, 40, Map.of(A, BEFORE, B, BEFORE), Set.of()),
			SECOND, frontier(9, 90, C, BEFORE));
		var rows = List.of(new Facts(SECOND, C, 9, 91, CHANGED, true),
			new Facts(FIRST, B, 3, 41, UNCHANGED, false), ROW);

		var result = FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, rows).orElseThrow();

		assertEquals(Map.of(FIRST, new Frontier(3, 41, Map.of(A, CHANGED, B, UNCHANGED), Set.of()),
			SECOND, frontier(9, 91, C, CHANGED)), result.frontiers());
		assertEquals(Set.of(A, C), result.changedChunks());
	}

	@Test
	void unchangedChunkCanKeepBothVersionAndWatermark() {
		var unchanged = new Facts(FIRST, A, 3, 41, BEFORE, false);

		var result = FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, SINGLE, List.of(unchanged)).orElseThrow();

		assertEquals(Map.of(FIRST, frontier(3, 41, A, BEFORE)), result.frontiers());
		assertTrue(result.changedChunks().isEmpty());
	}

	@Test
	void resultDoesNotRetainCallerCollections() {
		var previous = new HashMap<>(SINGLE);
		var rows = new ArrayList<>(List.of(ROW));

		var result = FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, rows).orElseThrow();
		previous.clear();
		rows.clear();

		assertEquals(Map.of(FIRST, frontier(3, 41, A, CHANGED)), result.frontiers());
		assertEquals(Set.of(A), result.changedChunks());
	}

	@Test
	void outputMapNestedChunkMapAndInventoryAreReadOnly() {
		var result = FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, SINGLE, List.of(ROW)).orElseThrow();

		assertThrows(UnsupportedOperationException.class, () -> result.frontiers().remove(FIRST));
		assertThrows(UnsupportedOperationException.class, () -> result.frontiers().get(FIRST).chunks().remove(A));
		assertThrows(UnsupportedOperationException.class, () -> result.changedChunks().remove(A));
	}

	@Test
	void refusesPausedScopeEvenWithValidRow() {
		assertTrue(FixedChunkCycleFacts.collect(ScopeState.PAUSED, SINGLE, List.of(ROW)).isEmpty());
	}

	@Test
	void refusesRotatingScopeEvenWithValidRow() {
		assertTrue(FixedChunkCycleFacts.collect(ScopeState.CHANGING, SINGLE, List.of(ROW)).isEmpty());
	}

	@Test
	void refusesAHistoryThatAlsoOwnsAnEntityGroup() {
		var previous = Map.of(FIRST, new Frontier(3, 40, Map.of(A, BEFORE), Set.of(new UUID(0, 3))));

		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, List.of(ROW)).isEmpty());
	}

	@Test
	void refusesEmptyScope() {
		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, Map.of(), List.of()).isEmpty());
	}

	@Test
	void refusesMissingChunkEvenWhenAnotherChunkIsPresent() {
		var previous = Map.of(FIRST, new Frontier(3, 40, Map.of(A, BEFORE, B, BEFORE), Set.of()));

		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, List.of(ROW)).isEmpty());
	}

	@Test
	void refusesDuplicateRowsEvenIfIdentical() {
		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, SINGLE, List.of(ROW, ROW)).isEmpty());
	}

	@Test
	void refusesAnExtraForeignChunk() {
		var extra = new Facts(FIRST, B, 3, 41, CHANGED, true);

		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, SINGLE, List.of(ROW, extra)).isEmpty());
	}

	@Test
	void refusesTheRightChunkAssignedToTheWrongHistory() {
		refuses(new Facts(SECOND, A, 3, 41, CHANGED, true));
	}

	@Test
	void refusesPriorChunkInMultipleHistories() {
		var previous = Map.of(FIRST, SINGLE.get(FIRST), SECOND, frontier(3, 40, A, BEFORE));

		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, List.of(ROW)).isEmpty());
	}

	@Test
	void refusesPriorChunkFromAnotherDimensionEvenWhenRowMatches() {
		var foreign = new Chunk("minecraft:the_nether", A.x(), A.z());
		var previous = Map.of(FIRST, frontier(3, 40, foreign, BEFORE));
		var row = new Facts(FIRST, foreign, 3, 41, CHANGED, true);

		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, List.of(row)).isEmpty());
	}

	@Test
	void refusesWrongGeneration() {
		refuses(new Facts(FIRST, A, 2, 41, CHANGED, true));
	}

	@Test
	void refusesRepeatedCompletedTick() {
		refuses(new Facts(FIRST, A, 3, 40, CHANGED, true));
	}

	@Test
	void refusesSkippedCompletedTick() {
		refuses(new Facts(FIRST, A, 3, 42, CHANGED, true));
	}

	@Test
	void refusesTickWrapEvenIfRowIsPubliclyConstructed() {
		var previous = Map.of(FIRST, frontier(3, Long.MAX_VALUE, A, BEFORE));
		var row = new Facts(FIRST, A, 3, Long.MIN_VALUE, CHANGED, true);

		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, List.of(row)).isEmpty());
	}

	@Test
	void refusesAnAppliedInputRegression() {
		refuses(new Facts(FIRST, A, 3, 41, new Boundary(8, 3), true));
	}

	@Test
	void refusesAChangedRowWithoutAVersionStep() {
		refuses(new Facts(FIRST, A, 3, 41, UNCHANGED, true));
	}

	@Test
	void refusesAChangedRowWithAVersionGap() {
		refuses(new Facts(FIRST, A, 3, 41, new Boundary(9, 5), true));
	}

	@Test
	void refusesUnchangedRowWithChangedVersion() {
		refuses(new Facts(FIRST, A, 3, 41, CHANGED, false));
	}

	@Test
	void refusesAChangedRowAtMaximumPriorVersion() {
		var max = new Boundary(Long.MAX_VALUE, 0);
		var previous = Map.of(FIRST, frontier(3, 40, A, max));
		var row = new Facts(FIRST, A, 3, 41, max, true);

		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, List.of(row)).isEmpty());
	}

	@Test
	void allowsUnchangedRowAtMaximumVersion() {
		var max = new Boundary(Long.MAX_VALUE, 0);
		var previous = Map.of(FIRST, frontier(3, 40, A, max));
		var row = new Facts(FIRST, A, 3, 41, max, false);

		assertEquals(Map.of(FIRST, frontier(3, 41, A, max)),
			FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, List.of(row)).orElseThrow().frontiers());
	}

	@Test
	void refusesNullRow() {
		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, SINGLE, Arrays.asList((Facts) null)).isEmpty());
	}

	@Test
	void refusesNullChunk() {
		refuses(new Facts(FIRST, null, 3, 41, CHANGED, true));
	}

	@Test
	void refusesNullBoundary() {
		refuses(new Facts(FIRST, A, 3, 41, null, true));
	}

	@Test
	void refusesNullHistory() {
		refuses(new Facts(null, A, 3, 41, CHANGED, true));
	}

	@Test
	void refusesNullPreviousFrontier() {
		var previous = new HashMap<History, Frontier>();
		previous.put(FIRST, null);

		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, List.of(ROW)).isEmpty());
	}

	@Test
	void refusesNullPreviousHistory() {
		var previous = new HashMap<History, Frontier>();
		previous.put(null, SINGLE.get(FIRST));

		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, previous, List.of(ROW)).isEmpty());
	}

	@Test
	void refusesNullScopeState() {
		assertTrue(FixedChunkCycleFacts.collect(null, SINGLE, List.of(ROW)).isEmpty());
	}

	@Test
	void refusesNullPreviousScope() {
		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, null, List.of(ROW)).isEmpty());
	}

	@Test
	void refusesNullRows() {
		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, SINGLE, null).isEmpty());
	}

	private static void refuses(Facts row) {
		assertTrue(FixedChunkCycleFacts.collect(ScopeState.FIXED_ACTIVE, SINGLE, List.of(row)).isEmpty());
	}

	private static Frontier frontier(long generation, long tick, Chunk chunk, Boundary boundary) {
		return new Frontier(generation, tick, Map.of(chunk, boundary), Set.of());
	}
}
