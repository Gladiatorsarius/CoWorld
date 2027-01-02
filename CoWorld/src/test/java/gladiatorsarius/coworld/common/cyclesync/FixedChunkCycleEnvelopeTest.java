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

class FixedChunkCycleEnvelopeTest {
	private static final History OVERWORLD = new History("minecraft:overworld", new UUID(0, 1));
	private static final History NETHER = new History("minecraft:the_nether", new UUID(0, 2));
	private static final Chunk A = new Chunk(OVERWORLD.dimension(), 0, 0);
	private static final Chunk B = new Chunk(OVERWORLD.dimension(), 1, 0);
	private static final Chunk C = new Chunk(NETHER.dimension(), 0, 0);
	private static final Frontier OLD_OVERWORLD = frontier(3, 40, Map.of(A, new Boundary(9, 2), B, new Boundary(4, 0)));
	private static final Frontier OLD_NETHER = frontier(8, 6, Map.of(C, new Boundary(2, 0)));
	private static final Map<History, Frontier> PREVIOUS = Map.of(OVERWORLD, OLD_OVERWORLD, NETHER, OLD_NETHER);
	private static final Facts A_CHANGED = new Facts(OVERWORLD, A, 3, 41, new Boundary(10, 3), true);
	private static final Facts A_UNCHANGED = new Facts(OVERWORLD, A, 3, 41, new Boundary(9, 3), false);
	private static final Facts B_UNCHANGED = new Facts(OVERWORLD, B, 3, 41, new Boundary(4, 1), false);
	private static final Facts C_CHANGED = new Facts(NETHER, C, 8, 7, new Boundary(3, 0), true);
	private static final Facts C_UNCHANGED = new Facts(NETHER, C, 8, 7, new Boundary(2, 0), false);
	private static final List<Facts> MIXED = List.of(C_CHANGED, B_UNCHANGED, A_CHANGED);
	private static final Change A_RECORD = new Change(A, 3, 41, 9, new byte[]{1, 2});
	private static final Change C_RECORD = new Change(C, 8, 7, 2, new byte[]{3});
	private static final CycleEnvelopeCodec CODEC = new CycleEnvelopeCodec();

	@Test
	void encodesExactChangedRecordsAndIndependentNextFrontiers() {
		var decoded = CODEC.decode(encode(MIXED, List.of(A_RECORD, C_RECORD)));
		assertEquals(19, decoded.header().sequence());
		assertEquals(Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(10, 3), B, new Boundary(4, 1))),
			NETHER, frontier(8, 7, Map.of(C, new Boundary(3, 0)))), decoded.header().frontiers());
		assertEquals(Set.of(A, C), decoded.header().inventory());
		assertEquals(Set.of(A, C), decoded.records().keySet());
		assertRecord(A_RECORD, decoded.records().get(A));
		assertRecord(C_RECORD, decoded.records().get(C));
		assertEquals(CODEC.headerFrameBytes(decoded.header()), decoded.header().accountedBytes());
	}

	@Test
	void allUnchangedAdvancesFrontiersWithAnEmptyInventory() {
		var decoded = CODEC.decode(encode(List.of(A_UNCHANGED, B_UNCHANGED, C_UNCHANGED), List.of()));
		assertEquals(19, decoded.header().sequence());
		assertEquals(Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 3), B, new Boundary(4, 1))),
			NETHER, frontier(8, 7, Map.of(C, new Boundary(2, 0)))), decoded.header().frontiers());
		assertTrue(decoded.header().inventory().isEmpty());
		assertTrue(decoded.records().isEmpty());
	}

	@Test
	void rejectsAMissingChangedRecord() {
		assertThrows(IllegalArgumentException.class, () -> encode(MIXED, List.of(C_RECORD)));
	}

	@Test
	void rejectsDuplicateRecordsEvenWhenCountMatches() {
		assertThrows(IllegalArgumentException.class, () -> encode(MIXED, List.of(A_RECORD, A_RECORD)));
	}

	@Test
	void rejectsARecordForAnUnchangedChunk() {
		assertThrows(IllegalArgumentException.class,
			() -> encode(MIXED, List.of(new Change(B, 3, 41, 4, new byte[]{7}), C_RECORD)));
	}

	@Test
	void rejectsAForeignChunkRecordWithTheSameCoordinates() {
		var foreign = new Chunk("minecraft:the_end", A.x(), A.z());
		assertThrows(IllegalArgumentException.class,
			() -> encode(MIXED, List.of(new Change(foreign, 3, 41, 9, new byte[]{7}), C_RECORD)));
	}

	@Test
	void rejectsAnEntityGroupRecord() {
		var group = Change.group(new Group(OVERWORLD.dimension(), new UUID(0, 3)), 3, 41, new byte[]{7});
		assertThrows(IllegalArgumentException.class, () -> encode(MIXED, List.of(group, C_RECORD)));
	}

	@Test
	void rejectsTheWrongGeneration() {
		assertThrows(IllegalArgumentException.class,
			() -> encode(MIXED, List.of(new Change(A, 4, 41, 9, new byte[]{7}), C_RECORD)));
	}

	@Test
	void rejectsAnotherHistorysNextTick() {
		assertThrows(IllegalArgumentException.class,
			() -> encode(MIXED, List.of(A_RECORD, new Change(C, 8, 41, 2, new byte[]{7}))));
	}

	@Test
	void rejectsTheNewVersionAsTheBase() {
		assertThrows(IllegalArgumentException.class,
			() -> encode(MIXED, List.of(new Change(A, 3, 41, 10, new byte[]{7}), C_RECORD)));
	}

	@Test
	void rejectsIncompleteFactsEvenWhenChangedRecordsMatchTheRows() {
		assertThrows(IllegalArgumentException.class, () -> encode(List.of(A_CHANGED, C_CHANGED), List.of(A_RECORD, C_RECORD)));
	}

	@Test
	void rejectsAPausedScope() {
		assertThrows(IllegalArgumentException.class,
			() -> FixedChunkCycleEnvelope.encode(CODEC, 19, PAUSED, PREVIOUS, MIXED, List.of(A_RECORD, C_RECORD)));
	}

	@Test
	void rejectsAChangingScope() {
		assertThrows(IllegalArgumentException.class,
			() -> FixedChunkCycleEnvelope.encode(CODEC, 19, CHANGING, PREVIOUS, MIXED, List.of(A_RECORD, C_RECORD)));
	}

	@Test
	void rejectsAnInvalidSequence() {
		assertThrows(IllegalArgumentException.class,
			() -> FixedChunkCycleEnvelope.encode(CODEC, 0, FIXED_ACTIVE, PREVIOUS, MIXED, List.of(A_RECORD, C_RECORD)));
	}

	@Test
	void honorsTheCodecsExactEnvelopeByteLimit() {
		byte[] expected = encode(MIXED, List.of(A_RECORD, C_RECORD));
		assertArrayEquals(expected, encodeWithLimits(expected.length, 8));
		assertThrows(IllegalArgumentException.class, () -> encodeWithLimits(expected.length - 1, 8));
	}

	@Test
	void honorsTheCodecsOpaqueRecordByteLimit() {
		assertThrows(IllegalArgumentException.class, () -> encodeWithLimits(4096, 1));
	}

	private static Frontier frontier(long generation, long tick, Map<Chunk, Boundary> chunks) {
		return new Frontier(generation, tick, chunks, Set.of());
	}

	private static void assertRecord(Change expected, Change actual) {
		assertEquals(expected.target(), actual.target());
		assertEquals(expected.generation(), actual.generation());
		assertEquals(expected.tick(), actual.tick());
		assertEquals(expected.baseVersion(), actual.baseVersion());
		assertArrayEquals(expected.encoded(), actual.encoded());
	}

	private static byte[] encode(List<Facts> rows, List<Change> records) {
		return FixedChunkCycleEnvelope.encode(CODEC, 19, FIXED_ACTIVE, PREVIOUS, rows, records);
	}

	private static byte[] encodeWithLimits(int envelopeBytes, int recordBytes) {
		var limited = new CycleEnvelopeCodec(new CycleEnvelopeCodec.Limits(envelopeBytes, 2, 2, 0, 2, 64, recordBytes));
		return FixedChunkCycleEnvelope.encode(limited, 19, FIXED_ACTIVE, PREVIOUS, MIXED, List.of(A_RECORD, C_RECORD));
	}

	@Test
	void theFirstSequenceIsAccepted() {
		var decoded = CODEC.decode(FixedChunkCycleEnvelope.encode(CODEC, 1, FIXED_ACTIVE, PREVIOUS, MIXED,
			List.of(A_RECORD, C_RECORD)));

		assertEquals(1, decoded.header().sequence());
	}
}
