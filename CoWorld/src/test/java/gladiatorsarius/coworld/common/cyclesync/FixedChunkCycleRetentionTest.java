package gladiatorsarius.coworld.common.cyclesync;

import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts.Facts;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.common.cyclesync.CompletedCycles.*;
import static gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.ScopeState.*;
import static org.junit.jupiter.api.Assertions.*;

class FixedChunkCycleRetentionTest {
	private static final History OVERWORLD = new History("minecraft:overworld", new UUID(0, 1));
	private static final History NETHER = new History("minecraft:the_nether", new UUID(0, 2));
	private static final Chunk A = new Chunk(OVERWORLD.dimension(), 0, 0);
	private static final Chunk B = new Chunk(OVERWORLD.dimension(), 1, 0);
	private static final Chunk C = new Chunk(NETHER.dimension(), 0, 0);
	private static final Map<History, Frontier> PREVIOUS = Map.of(
		OVERWORLD, frontier(3, 40, Map.of(A, new Boundary(9, 2), B, new Boundary(4, 0))),
		NETHER, frontier(8, 6, Map.of(C, new Boundary(2, 0))));
	private static final List<Facts> ROWS = List.of(
		new Facts(NETHER, C, 8, 7, new Boundary(3, 0), true),
		new Facts(OVERWORLD, B, 3, 41, new Boundary(4, 1), false),
		new Facts(OVERWORLD, A, 3, 41, new Boundary(10, 3), true));
	private static final List<Change> CHANGES = List.of(
		new Change(A, 3, 41, 9, new byte[]{1, 2}),
		new Change(C, 8, 7, 2, new byte[]{3}));
	private static final CycleEnvelopeCodec CODEC = new CycleEnvelopeCodec();

	@Test
	void retainsTheExactAssembledBytesUnderTheCallersCost() {
		var history = new CycleResendHistory(20, 1_000);
		var result = retainCycle(history, 19, 4, 100);
		assertTrue(result.retained());
		assertArrayEquals(candidate(19), result.encoded());
		assertArrayEquals(candidate(19), history.resend(19, 19, 100).orElseThrow().getFirst().encoded());
	}

	@Test
	void reportsAnOversizeBatchAsNotRetainedWithItsExactBytes() {
		var history = new CycleResendHistory(20, 3);
		var result = retainCycle(history, 19, 0, 100);
		assertFalse(result.retained());
		assertArrayEquals(candidate(19), result.encoded());
		assertTrue(history.resend(19, 19, 100).isEmpty());
	}

	@Test
	void countsTheCallersBookkeepingCostAgainstTheByteBound() {
		int bytes = candidate(19).length;
		assertTrue(retainCycle(new CycleResendHistory(20, bytes + 3), 19, 3, 100).retained());
		assertFalse(retainCycle(new CycleResendHistory(20, bytes + 3), 19, 4, 100).retained());
	}

	@Test
	void reportsAnAlreadyRetainedSequenceAsNotRetained() {
		var history = new CycleResendHistory(20, 1_000);
		assertTrue(retainCycle(history, 19, 1, 100).retained());
		var duplicate = retainCycle(history, 19, 1, 100);
		assertFalse(duplicate.retained());
		assertArrayEquals(candidate(19), duplicate.encoded());
		assertArrayEquals(candidate(19), history.resend(19, 19, 100).orElseThrow().getFirst().encoded());
	}

	@Test
	void preservesTheHistorysRetentionAgePolicy() {
		var history = new CycleResendHistory(5, 1_000);
		assertTrue(retainCycle(history, 19, 1, 100).retained());
		assertTrue(retainCycle(history, 20, 1, 101).retained());
		assertEquals(2, history.resend(19, 20, 104).orElseThrow().size());
		assertTrue(history.resend(19, 20, 105).isEmpty());
		assertArrayEquals(candidate(20), history.resend(20, 20, 104).orElseThrow().getFirst().encoded());
	}

	@Test
	void refusesAFailedAssemblyWithoutTouchingTheHistory() {
		var history = new CycleResendHistory(5, 1_000);
		assertTrue(history.retain(1, new byte[]{7}, 1, 100));
		var missingRecord = List.of(new Change(A, 3, 41, 9, new byte[]{1}));
		assertThrows(IllegalArgumentException.class, () -> FixedChunkCycleRetention.assembleAndRetain(
			CODEC, 2, FIXED_ACTIVE, PREVIOUS, ROWS, missingRecord, history, 1, 200));
		assertArrayEquals(new byte[]{7}, history.resend(1, 1, 100).orElseThrow().getFirst().encoded());
		assertTrue(history.retain(2, new byte[]{8}, 1, 100));
	}

	@Test
	void refusesAMissingCodecWithoutTouchingTheHistory() {
		var history = new CycleResendHistory(20, 1_000);
		assertThrows(IllegalArgumentException.class, () -> FixedChunkCycleRetention.assembleAndRetain(
			null, 19, FIXED_ACTIVE, PREVIOUS, ROWS, CHANGES, history, 1, 100));
		assertTrue(history.retain(1, new byte[]{7}, 1, 100));
	}

	@Test
	void refusesAMissingHistory() {
		assertThrows(IllegalArgumentException.class, () -> FixedChunkCycleRetention.assembleAndRetain(
			CODEC, 19, FIXED_ACTIVE, PREVIOUS, ROWS, CHANGES, null, 1, 100));
	}

	@Test
	void refusesANegativeBookkeepingCostWithoutTouchingTheHistory() {
		var history = new CycleResendHistory(20, 1_000);
		assertThrows(IllegalArgumentException.class, () -> retainCycle(history, 19, -1, 100));
		assertTrue(history.retain(1, new byte[]{7}, 1, 100));
	}

	@Test
	void refusesANegativeServerTickWithoutTouchingTheHistory() {
		var history = new CycleResendHistory(20, 1_000);
		assertThrows(IllegalArgumentException.class, () -> retainCycle(history, 19, 1, -1));
		assertTrue(history.retain(1, new byte[]{7}, 1, 100));
	}

	@Test
	void refusesAnOverflowingByteAccountingWithoutTouchingTheHistory() {
		var history = new CycleResendHistory(20, 1_000);
		long largest = Long.MAX_VALUE - candidate(19).length;
		assertThrows(IllegalArgumentException.class, () -> retainCycle(history, 19, largest + 1, 100));
		assertTrue(history.retain(1, new byte[]{7}, 1, 100));
	}

	@Test
	void keepsTheLargestAccountableCostReportableInsteadOfOverflowing() {
		long largest = Long.MAX_VALUE - candidate(19).length;
		assertFalse(retainCycle(new CycleResendHistory(20, 1_000), 19, largest, 100).retained());
	}

	@Test
	void returnsCopiesOfTheExactBytes() {
		var result = retainCycle(new CycleResendHistory(20, 1_000), 19, 1, 100);
		byte[] copy = result.encoded();
		copy[0] = 9;
		assertArrayEquals(candidate(19), result.encoded());
	}

	private static byte[] candidate(long sequence) {
		return FixedChunkCycleEnvelope.encode(CODEC, sequence, FIXED_ACTIVE, PREVIOUS, ROWS, CHANGES);
	}

	private static FixedChunkCycleRetention.Result retainCycle(CycleResendHistory history, long sequence,
			long bookkeepingBytes, long realTick) {
		return FixedChunkCycleRetention.assembleAndRetain(CODEC, sequence, FIXED_ACTIVE, PREVIOUS, ROWS, CHANGES,
			history, bookkeepingBytes, realTick);
	}

	private static Frontier frontier(long generation, long tick, Map<Chunk, Boundary> chunks) {
		return new Frontier(generation, tick, chunks, Set.of());
	}
}
