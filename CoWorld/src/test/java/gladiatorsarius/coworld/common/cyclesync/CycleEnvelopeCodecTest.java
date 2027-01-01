package gladiatorsarius.coworld.common.cyclesync;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.common.cyclesync.CompletedCycles.*;
import static gladiatorsarius.coworld.common.cyclesync.CycleEnvelopeCodec.*;
import static org.junit.jupiter.api.Assertions.*;

class CycleEnvelopeCodecTest {
	private static final UUID OVERWORLD_ID = new UUID(0, 3);
	private static final UUID NETHER_ID = new UUID(0, 4);
	private static final UUID GROUP_ID = new UUID(0, 5);
	private static final UUID SECOND_GROUP_ID = new UUID(0, 6);
	private static final History OVERWORLD = new History("minecraft:overworld", OVERWORLD_ID);
	private static final History NETHER = new History("minecraft:the_nether", NETHER_ID);
	private static final Chunk A = new Chunk("minecraft:overworld", 0, 0);
	private static final Chunk B = new Chunk("minecraft:overworld", 1, 0);
	private static final Chunk C = new Chunk("minecraft:the_nether", 0, 0);
	private static final Chunk D = new Chunk("minecraft:overworld", 0, 1);
	private static final Group GROUP = new Group("minecraft:overworld", GROUP_ID);
	private static final int PREFIX_BYTES = Integer.BYTES + Byte.BYTES;
	private static final int MARKER_BYTES = FRAME_OVERHEAD + Long.BYTES;

	private final CycleEnvelopeCodec codec = new CycleEnvelopeCodec();

	@Test
	void roundTripsHeaderRecordsAndMarker() {
		var header = header(7, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		var decoded = codec.decode(codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1))));
		assertEquals(7, decoded.header().sequence());
		assertEquals(header.frontiers(), decoded.header().frontiers());
		assertEquals(Set.of(A), decoded.header().inventory());
		assertEquals(1, decoded.records().size());
		assertArrayEquals(new byte[]{1}, decoded.records().get(A).encoded());
		assertEquals(9, decoded.records().get(A).baseVersion().orElseThrow());
		assertEquals(3, decoded.records().get(A).generation());
	}

	@Test
	void roundTripsEmptyChangeSet() {
		var header = header(2, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of());
		var decoded = codec.decode(codec.encode(header, Map.<Target, Change>of()));
		assertTrue(decoded.records().isEmpty());
		assertEquals(41, decoded.header().frontiers().get(OVERWORLD).tick());
		assertEquals(9, decoded.header().frontiers().get(OVERWORLD).chunks().get(A).version());
	}

	@Test
	void writesTheFrontierChunksInXThenZOrder() {
		var chunks = new LinkedHashMap<Chunk, Boundary>();
		for (int index = 0; index < 24; index++) {
			chunks.put(new Chunk("minecraft:overworld", (index * 7) % 11, (index * 5) % 13), new Boundary(index, index));
		}
		var header = header(13, Map.of(OVERWORLD, frontier(3, 41, chunks)), Set.of());

		var written = chunkPositionsInHeader(codec.encode(header, Map.<Target, Change>of()));
		var expected = chunks.keySet().stream()
			.sorted(java.util.Comparator.comparingInt(Chunk::x).thenComparingInt(Chunk::z))
			.map(chunk -> new int[]{chunk.x(), chunk.z()})
			.toList();

		assertEquals(expected.size(), written.size(), "the envelope did not write every chunk");
		for (int index = 0; index < expected.size(); index++) {
			assertArrayEquals(expected.get(index), written.get(index), "chunk " + index
				+ " was not written in x then z order: " + java.util.Arrays.deepToString(written.toArray()));
		}
	}

	/**
	 * The (x, z) of every chunk in the first history of the header frame, in the order the frame carries them. The
	 * order only exists in the bytes: a frontier copies its chunk map into an immutable one, which loses it.
	 */
	private static java.util.List<int[]> chunkPositionsInHeader(byte[] envelope) {
		var buffer = java.nio.ByteBuffer.wrap(envelope);
		buffer.position(Integer.BYTES + 2 * Byte.BYTES);
		buffer.position(buffer.position() + Integer.BYTES);
		buffer.getLong();
		assertEquals(1, buffer.getInt(), "the fixture writes one history");
		int dimensionBytes = buffer.getInt();
		buffer.position(buffer.position() + dimensionBytes);
		buffer.position(buffer.position() + Long.BYTES * 2);
		buffer.getLong();
		buffer.getLong();
		int count = buffer.getInt();
		var positions = new java.util.ArrayList<int[]>(count);
		for (int index = 0; index < count; index++) {
			positions.add(new int[]{buffer.getInt(), buffer.getInt()});
			buffer.position(buffer.position() + Long.BYTES * 2);
		}
		return positions;
	}

	@Test
	void roundTripsMixedChunkAndGroupInventory() {
		var header = header(4, Map.of(OVERWORLD, frontier(5, 12, Map.of(A, new Boundary(1, 0)), GROUP_ID)),
			Set.of(A, GROUP));
		var records = Map.<Target, Change>of(A, chunkChange(A, 5, 12, 1, 4), GROUP, groupChange(GROUP, 5, 12, 5));
		var decoded = codec.decode(codec.encode(header, records));
		assertEquals(Set.of(A, GROUP), decoded.header().inventory());
		assertEquals(2, decoded.records().size());
		assertArrayEquals(new byte[]{5}, decoded.records().get(GROUP).encoded());
		assertTrue(decoded.records().get(GROUP).baseVersion().isEmpty());
		assertEquals(Set.of(GROUP_ID), decoded.header().frontiers().get(OVERWORLD).entityGroups());
	}

	@Test
	void preservesIndependentHistoryTicks() {
		var frontiers = Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2))),
			NETHER, frontier(8, 7, Map.of(C, new Boundary(2, 0))));
		var records = Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1), C, chunkChange(C, 8, 7, 2, 2));
		var decoded = codec.decode(codec.encode(header(5, frontiers, Set.of(A, C)), records));
		assertEquals(41, decoded.header().frontiers().get(OVERWORLD).tick());
		assertEquals(7, decoded.header().frontiers().get(NETHER).tick());
		assertEquals(3, decoded.header().frontiers().get(OVERWORLD).generation());
		assertEquals(8, decoded.header().frontiers().get(NETHER).generation());
		assertEquals(41, decoded.records().get(A).tick());
		assertEquals(7, decoded.records().get(C).tick());
		assertEquals(8, decoded.records().get(C).generation());
	}

	@Test
	void rejectsEnvelopeAboveTheByteLimitIncludingFrameOverhead() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		var emptyHeader = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of());
		int headerAndMarker = PREFIX_BYTES + codec.headerFrameBytes(header) + MARKER_BYTES;
		var limited = new CycleEnvelopeCodec(new Limits(headerAndMarker + 1, 8, 8, 8, 8, 64, 1_000));
		assertNotNull(limited.encode(emptyHeader, Map.<Target, Change>of()));
		assertThrows(IllegalArgumentException.class,
			() -> limited.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1))));
	}

	@Test
	void acceptsEveryLimitAtItsOwnBoundaryAndRefusesOneBelowEach() {
		new CycleEnvelopeCodec(new Limits(FRAME_OVERHEAD, 1, 0, 0, 0, 1, 1));

		assertThrows(IllegalArgumentException.class,
			() -> new CycleEnvelopeCodec(new Limits(FRAME_OVERHEAD - 1, 1, 0, 0, 0, 1, 1)), "envelope bytes");
		assertThrows(IllegalArgumentException.class,
			() -> new CycleEnvelopeCodec(new Limits(FRAME_OVERHEAD, 0, 0, 0, 0, 1, 1)), "histories");
		assertThrows(IllegalArgumentException.class,
			() -> new CycleEnvelopeCodec(new Limits(FRAME_OVERHEAD, 1, -1, 0, 0, 1, 1)), "chunks per history");
		assertThrows(IllegalArgumentException.class,
			() -> new CycleEnvelopeCodec(new Limits(FRAME_OVERHEAD, 1, 0, -1, 0, 1, 1)), "groups per history");
		assertThrows(IllegalArgumentException.class,
			() -> new CycleEnvelopeCodec(new Limits(FRAME_OVERHEAD, 1, 0, 0, -1, 1, 1)), "inventory targets");
		assertThrows(IllegalArgumentException.class,
			() -> new CycleEnvelopeCodec(new Limits(FRAME_OVERHEAD, 1, 0, 0, 0, 0, 1)), "dimension bytes");
		assertThrows(IllegalArgumentException.class,
			() -> new CycleEnvelopeCodec(new Limits(FRAME_OVERHEAD, 1, 0, 0, 0, 1, 0)), "record bytes");
	}

	@Test
	void acceptsAnEnvelopeOfExactlyTheByteLimitWithAndWithoutRecords() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		var emptyHeader = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of());
		int headerOnly = PREFIX_BYTES + codec.headerFrameBytes(emptyHeader) + MARKER_BYTES;
		var records = Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1));
		int withRecord = codec.encode(header, records).length;

		assertEquals(headerOnly, new CycleEnvelopeCodec(new Limits(headerOnly, 8, 8, 8, 8, 64, 1_000))
			.encode(emptyHeader, Map.<Target, Change>of()).length, "a header-only envelope at the limit was refused");
		assertEquals(withRecord, new CycleEnvelopeCodec(new Limits(withRecord, 8, 8, 8, 8, 64, 1_000))
			.encode(header, records).length, "an envelope with one record at the limit was refused");
		assertThrows(IllegalArgumentException.class,
			() -> new CycleEnvelopeCodec(new Limits(headerOnly - 1, 8, 8, 8, 8, 64, 1_000))
				.encode(emptyHeader, Map.<Target, Change>of()));
		assertThrows(IllegalArgumentException.class,
			() -> new CycleEnvelopeCodec(new Limits(withRecord - 1, 8, 8, 8, 8, 64, 1_000)).encode(header, records));
	}

	@Test
	void acceptsAHeaderFrameAtTheExactEnvelopeLimit() {
		var emptyHeader = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of());
		int minimum = PREFIX_BYTES + codec.headerFrameBytes(emptyHeader) + MARKER_BYTES;
		var limited = new CycleEnvelopeCodec(new Limits(minimum, 8, 8, 8, 8, 64, 1_000));

		assertEquals(codec.headerFrameBytes(emptyHeader), limited.headerFrameBytes(emptyHeader),
			"a header frame whose envelope fits the limit exactly was refused");
	}

	@Test
	void acceptsARecordAtTheExactRecordLimitAndRefusesOneByteMore() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		var change = new Change(A, 3, 41, 9L, new byte[]{1, 2, 3, 4});
		var atLimit = new CycleEnvelopeCodec(new Limits(100_000, 8, 8, 8, 8, 64, 4));

		assertArrayEquals(new byte[]{1, 2, 3, 4},
			atLimit.decode(atLimit.encode(header, Map.<Target, Change>of(A, change))).records().get(A).encoded(),
			"a record payload of exactly the record limit was refused");
		var over = new CycleEnvelopeCodec(new Limits(100_000, 8, 8, 8, 8, 64, 3));
		assertThrows(IllegalArgumentException.class, () -> over.encode(header, Map.<Target, Change>of(A, change)));
	}

	@Test
	void acceptsADimensionNameAtTheExactDimensionLimit() {
		String name = "d".repeat(64);
		Chunk far = new Chunk(name, 0, 0);
		var history = new History(name, OVERWORLD_ID);
		var header = header(3, Map.of(history, frontier(3, 41, Map.of(far, new Boundary(9, 2)))), Set.of());
		var atLimit = new CycleEnvelopeCodec(new Limits(100_000, 8, 8, 8, 8, 64, 1_000));

		var decoded = atLimit.decode(atLimit.encode(header, Map.<Target, Change>of()));
		assertEquals(name, decoded.header().frontiers().keySet().iterator().next().dimension(),
			"a dimension name of exactly the dimension limit was refused");
	}

	@Test
	void refusesEveryTruncationOfAValidEnvelope() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)), GROUP_ID)),
			Set.of(A, GROUP));
		var records = Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1), GROUP, groupChange(GROUP, 3, 41, 5));
		byte[] encoded = codec.encode(header, records);

		for (int length : new int[]{0, 1, PREFIX_BYTES - 1, PREFIX_BYTES, PREFIX_BYTES + 1, encoded.length / 2,
			encoded.length - MARKER_BYTES - 1, encoded.length - MARKER_BYTES, encoded.length - 1}) {
			byte[] truncated = java.util.Arrays.copyOf(encoded, length);
			assertThrows(IllegalArgumentException.class, () -> codec.decode(truncated),
				"a truncated envelope of " + length + " bytes was accepted");
		}
	}

	@Test
	void encodesTheSameBytesWhateverOrderTheMapsWereBuiltIn() {
		var overworld = frontier(3, 41, Map.of(A, new Boundary(9, 2)), SECOND_GROUP_ID, GROUP_ID);
		var nether = frontier(8, 7, Map.of(C, new Boundary(2, 0)));
		var frontiersForward = new LinkedHashMap<History, Frontier>();
		frontiersForward.put(OVERWORLD, overworld);
		frontiersForward.put(NETHER, nether);
		var frontiersReverse = new LinkedHashMap<History, Frontier>();
		frontiersReverse.put(NETHER, nether);
		frontiersReverse.put(OVERWORLD, overworld);
		var recordsForward = new LinkedHashMap<Target, Change>();
		recordsForward.put(A, chunkChange(A, 3, 41, 9, 1));
		recordsForward.put(C, chunkChange(C, 8, 7, 2, 2));
		var recordsReverse = new LinkedHashMap<Target, Change>();
		recordsReverse.put(C, chunkChange(C, 8, 7, 2, 2));
		recordsReverse.put(A, chunkChange(A, 3, 41, 9, 1));

		assertArrayEquals(codec.encode(header(5, frontiersForward, Set.of(A, C)), recordsForward),
			codec.encode(header(5, frontiersReverse, Set.of(A, C)), recordsReverse),
			"the same cycle encoded to different bytes from a differently ordered map");
	}

	@Test
	void decodesAnEnvelopeOfExactlyTheByteLimit() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		byte[] encoded = codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1)));

		var atLimit = new CycleEnvelopeCodec(new Limits(encoded.length, 8, 8, 8, 8, 64, 1_000));
		assertEquals(3, atLimit.decode(encoded).header().sequence(), "an envelope of exactly the limit was refused");
	}

	@Test
	void readsAFiveBytePrefixAsAnIncompleteEnvelopeRatherThanATruncation() {
		byte[] prefix = new Raw().i32(MAGIC).u8(FORMAT_VERSION).encoded();

		assertEquals("missing cycle header", refusal(() -> codec.decode(prefix)));
	}

	@Test
	void rejectsAHeaderFrameWithTrailingBytesInsideIt() {
		byte[] historyBytes = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] payload = new Raw().i64(6).i32(1).bytes(historyBytes).i32(0).u8(0).encoded();

		assertEquals("trailing cycle frame bytes", refusal(() -> codec.decode(Raw.envelope(
			Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())))));
	}

	@Test
	void rejectsARecordFrameWithTrailingBytesInsideIt() {
		byte[] historyBytes = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] headerPayload = new Raw().i64(6).i32(1).bytes(historyBytes).i32(1)
			.bytes(chunkTarget(A).encoded()).encoded();
		byte[] record = new Raw().bytes(recordPayload(A, 3, 41, 9, new byte[]{1})).u8(0).encoded();

		assertEquals("trailing cycle frame bytes", refusal(() -> codec.decode(Raw.envelope(
			Raw.frame(FRAME_HEADER, headerPayload), Raw.frame(FRAME_RECORD, record),
			Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())))));
	}

	@Test
	void refusesARecordFrameThatEndsBeforeItsDeclaredLength() {
		byte[] historyBytes = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] headerPayload = new Raw().i64(6).i32(1).bytes(historyBytes).i32(1)
			.bytes(chunkTarget(A).encoded()).encoded();
		byte[] payload = recordPayload(A, 3, 41, 9, new byte[]{1});
		byte[] overlong = new Raw().u8(FRAME_RECORD).i32(payload.length + 10).bytes(payload).encoded();

		assertEquals("truncated cycle envelope", refusal(() -> codec.decode(
			Raw.envelope(Raw.frame(FRAME_HEADER, headerPayload), overlong))),
			"a frame longer than the bytes left was read as a padding instead of a truncation");
	}

	@Test
	void refusesARecordWhoseOpaqueLengthExceedsItsFrame() {
		byte[] historyBytes = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] headerPayload = new Raw().i64(6).i32(1).bytes(historyBytes).i32(1)
			.bytes(chunkTarget(A).encoded()).encoded();
		byte[] payload = new Raw().bytes(chunkTarget(A).encoded()).i64(3).i64(41).u8(1).i64(9)
			.i32(4).bytes(new byte[]{1, 2}).encoded();

		assertEquals("truncated cycle envelope", refusal(() -> codec.decode(Raw.envelope(
			Raw.frame(FRAME_HEADER, headerPayload), Raw.frame(FRAME_RECORD, payload),
			Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())))),
			"an opaque length past the frame's own bytes was read as a padding instead of a truncation");
	}

	@Test
	void writesHistoriesByDimensionBeforeIdWhenTheTwoOrdersDisagree() {
		var early = new History("minecraft:overworld", new UUID(0x7777777700000009L, 0x8888888800000009L));
		var late = new History("minecraft:the_nether", new UUID(0x7777777700000001L, 0x8888888800000001L));
		var frontiers = new LinkedHashMap<History, Frontier>();
		frontiers.put(late, new Frontier(3, 41, Map.of(C, new Boundary(9, 2)), Set.of()));
		frontiers.put(early, new Frontier(3, 41, Map.of(A, new Boundary(9, 2)), Set.of()));
		var expected = new Raw().i64(5).i32(2)
			.utf("minecraft:overworld").uuid(early.id()).i64(3).i64(41).i32(1).i32(A.x()).i32(A.z()).i64(9).i64(2).i32(0)
			.utf("minecraft:the_nether").uuid(late.id()).i64(3).i64(41).i32(1).i32(C.x()).i32(C.z()).i64(9).i64(2).i32(0)
			.i32(0);

		byte[] encoded = codec.encode(header(5, frontiers, Set.of()), Map.<Target, Change>of());

		assertArrayEquals(expected.encoded(), java.util.Arrays.copyOfRange(encoded, PREFIX_BYTES + FRAME_OVERHEAD,
			encoded.length - MARKER_BYTES),
			"histories of two dimensions were ordered by id instead of by dimension");
	}

	@Test
	void writesEntityGroupsInAscendingIdOrder() {
		var groups = new LinkedHashSet<UUID>();
		var expected = new Raw().i64(5).i32(1).utf("minecraft:overworld").uuid(new UUID(0, 1)).i64(3).i64(41).i32(0).i32(12);
		for (int i = 12; i >= 1; i--) groups.add(group(i));
		for (int i = 1; i <= 12; i++) expected.uuid(group(i));
		expected.i32(0);

		byte[] encoded = codec.encode(header(5, Map.of(new History("minecraft:overworld", new UUID(0, 1)),
			new Frontier(3, 41, Map.of(), groups)), Set.of()), Map.<Target, Change>of());

		assertArrayEquals(expected.encoded(), java.util.Arrays.copyOfRange(encoded, PREFIX_BYTES + FRAME_OVERHEAD,
			encoded.length - MARKER_BYTES), "entity groups were not written in ascending id order");
	}

	@Test
	void refusesAnEmptyDimensionNameAtEncodeTime() {
		var history = new History("", OVERWORLD_ID);
		var chunk = new Chunk("", 0, 0);
		var header = header(3, Map.of(history, new Frontier(3, 41, Map.of(chunk, new Boundary(9, 2)), Set.of())),
			Set.of());

		assertEquals("invalid dimension length",
			refusal(() -> codec.encode(header, Map.<Target, Change>of())));
	}

	@Test
	void refusesAZeroLengthDimensionInAReceivedHeader() {
		byte[] payload = new Raw().i64(6).i32(1).i32(0).uuid(OVERWORLD_ID).i64(3).i64(41).i32(0).i32(0)
			.i32(0).encoded();

		assertEquals("invalid dimension length", refusal(() -> codec.decode(Raw.envelope(
			Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())))));
	}

	@Test
	void writesHistoriesOfOneDimensionInAscendingIdOrder() {
		var frontiers = new LinkedHashMap<History, Frontier>();
		var expected = new Raw().i64(5).i32(12);
		for (int i = 12; i >= 1; i--) {
			frontiers.put(history(i), new Frontier(3, 41, Map.of(new Chunk("minecraft:overworld", i, 0),
				new Boundary(9, 2)), Set.of()));
		}
		for (int i = 1; i <= 12; i++) {
			expected.utf("minecraft:overworld").uuid(history(i).id()).i64(3).i64(41).i32(1).i32(i).i32(0)
				.i64(9).i64(2).i32(0);
		}
		expected.i32(0);

		byte[] encoded = codec.encode(header(5, frontiers, Set.of()), Map.<Target, Change>of());

		assertArrayEquals(expected.encoded(), java.util.Arrays.copyOfRange(encoded, PREFIX_BYTES + FRAME_OVERHEAD,
			encoded.length - MARKER_BYTES), "histories of one dimension were not written in ascending id order");
	}

	@Test
	void writesChunksOfOneHistoryInAscendingCoordinateOrder() {
		var chunks = new LinkedHashMap<Chunk, Boundary>();
		for (int z = 6; z >= 1; z--) chunks.put(new Chunk("minecraft:overworld", 7, z), new Boundary(9, 2));
		var expected = new Raw().i64(5).i32(1).utf("minecraft:overworld").uuid(OVERWORLD_ID).i64(3).i64(41).i32(6);
		for (int z = 1; z <= 6; z++) expected.i32(7).i32(z).i64(9).i64(2);
		expected.i32(0).i32(0);

		byte[] encoded = codec.encode(header(5, Map.of(OVERWORLD, new Frontier(3, 41, chunks, Set.of())), Set.of()),
			Map.<Target, Change>of());

		assertArrayEquals(expected.encoded(), java.util.Arrays.copyOfRange(encoded, PREFIX_BYTES + FRAME_OVERHEAD,
			encoded.length - MARKER_BYTES), "chunks were not written in ascending coordinate order");
	}

	@Test
	void roundTripsTwoHistoriesThatShareOneDimensionName() {
		var first = new History("minecraft:overworld", new UUID(0x3333333300000001L, 0x4444444400000001L));
		var second = new History("minecraft:overworld", new UUID(0x3333333300000002L, 0x4444444400000002L));
		var firstFrontier = new Frontier(3, 41, Map.of(A, new Boundary(9, 2)), Set.of());
		var secondFrontier = new Frontier(3, 41, Map.of(D, new Boundary(9, 2)), Set.of());

		var decoded = codec.decode(codec.encode(
			header(5, Map.of(first, firstFrontier, second, secondFrontier), Set.of()), Map.<Target, Change>of()));

		assertEquals(Set.of(first, second), decoded.header().frontiers().keySet());
		for (History history : decoded.header().frontiers().keySet()) {
			assertEquals("minecraft:overworld", history.dimension(),
				"a shared dimension name was not decoded for every history that carries it");
		}
	}

	@Test
	void refusesAHistoryCountTheFrameCannotHold() {
		byte[] one = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] payload = new Raw().i64(6).i32(5).bytes(one).encoded();

		assertEquals("invalid cycle count", refusal(() -> codec.decode(Raw.envelope(
			Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())))));
	}

	@Test
	void refusesAHistoryThatEndsBeforeItsLastField() {
		byte[] one = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] shortOne = java.util.Arrays.copyOf(one, one.length - 3);
		byte[] payload = new Raw().i64(6).i32(1).bytes(shortOne).encoded();

		assertEquals("truncated cycle envelope", refusal(() -> codec.decode(Raw.envelope(
			Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())))),
			"a field read past the end of its frame was not refused as a truncation");
	}

	@Test
	void refusesADimensionThatEndsItsFrameBeforeTheRestOfTheHistory() {
		byte[] name = "d".repeat(45).getBytes(StandardCharsets.UTF_8);
		byte[] payload = new Raw().i64(6).i32(1).i32(name.length).bytes(name).encoded();

		assertEquals("truncated cycle envelope", refusal(() -> codec.decode(Raw.envelope(
			Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())))),
			"a dimension filling its frame exactly was refused as an invalid dimension instead of a truncation");
	}

	@Test
	void decodesTwoDimensionsOfOneLengthThatDiffer() {
		String first = "minecraft:overworld";
		String second = "minecraft:overworle";
		assertEquals(first.length(), second.length());
		byte[] firstHistory = history(first, OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] secondHistory = history(second, NETHER_ID, 3, 41, C.x(), C.z(), 9, 2).encoded();
		byte[] payload = new Raw().i64(6).i32(2).bytes(firstHistory).bytes(secondHistory).i32(0).encoded();

		var decoded = codec.decode(Raw.envelope(Raw.frame(FRAME_HEADER, payload),
			Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())));

		assertEquals(Set.of(first, second),
			Set.of(decoded.header().frontiers().keySet().stream().map(History::dimension).toArray(String[]::new)[0],
				decoded.header().frontiers().keySet().stream().map(History::dimension).toArray(String[]::new)[1]),
			"one of two dimensions of the same length was replaced by the other");
	}

	@Test
	void acceptsAFrameWhoseBytesExactlyCoverItsOneHistory() {
		byte[] payload = new Raw().i64(6).i32(1).utf("d").uuid(OVERWORLD_ID).i64(3).i64(41).i32(0).i32(0)
			.i32(0).encoded();

		assertEquals("empty history", refusal(() -> codec.decode(Raw.envelope(
			Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())))),
			"a frame holding exactly the bytes one history needs was refused as a count it cannot hold");
	}

	@Test
	void writesChunkTargetsBeforeGroupTargetsOfOneDimension() {
		Chunk chunk = new Chunk("minecraft:overworld", 7, 9);
		var header = header(5, Map.of(OVERWORLD, frontier(3, 41, Map.of(chunk, new Boundary(9, 2)), GROUP_ID)),
			Set.of(chunk, GROUP));

		byte[] encoded = codec.encode(header, Map.<Target, Change>of(chunk, chunkChange(chunk, 3, 41, 9, 1),
			GROUP, groupChange(GROUP, 3, 41, 5)));

		assertTrue(indexOf(encoded, new byte[]{0, 0, 0, 7, 0, 0, 0, 9}) < indexOf(encoded, uuidBytes(GROUP_ID)),
			"a chunk target was not written before a group target of the same dimension");
	}

	@Test
	void decodesAHistoryCountOfExactlyTheLimit() {
		var limited = new CycleEnvelopeCodec(new Limits(100_000, 2, 8, 8, 8, 64, 1_000));
		var first = new History("minecraft:overworld", new UUID(0, 1));
		var second = new History("minecraft:the_nether", new UUID(0, 2));
		byte[] encoded = limited.encode(header(5, Map.of(
			first, new Frontier(3, 41, Map.of(A, new Boundary(9, 2)), Set.of()),
			second, new Frontier(3, 41, Map.of(C, new Boundary(9, 2)), Set.of())), Set.of()), Map.<Target, Change>of());

		assertEquals(2, limited.decode(encoded).header().frontiers().size(),
			"a history count of exactly the limit was refused");
	}

	@Test
	void refusesAZeroLengthRecordFrame() {
		byte[] historyBytes = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] headerPayload = new Raw().i64(6).i32(1).bytes(historyBytes).i32(1)
			.bytes(chunkTarget(A).encoded()).encoded();

		assertEquals("truncated cycle envelope", refusal(() -> codec.decode(Raw.envelope(
			Raw.frame(FRAME_HEADER, headerPayload), Raw.frame(FRAME_RECORD, new byte[0]),
			Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())))),
			"an empty record frame was not refused as a truncation");
	}

	@Test
	void rejectsMissingRecordInAReceivedEnvelope() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2), B, new Boundary(4, 0)))), Set.of(A, B));
		byte[] encoded = codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1),
			B, chunkChange(B, 3, 41, 4, 2)));
		int recordBytes = (encoded.length - PREFIX_BYTES - codec.headerFrameBytes(header) - MARKER_BYTES) / 2;
		var spliced = new byte[encoded.length - recordBytes];
		System.arraycopy(encoded, 0, spliced, 0, encoded.length - MARKER_BYTES - recordBytes);
		System.arraycopy(encoded, encoded.length - MARKER_BYTES, spliced,
			encoded.length - MARKER_BYTES - recordBytes, MARKER_BYTES);
		assertThrows(IllegalArgumentException.class, () -> codec.decode(spliced));
	}

	@Test
	void rejectsRecordOutsideTheInventoryInAReceivedEnvelope() {
		var onlyA = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2), B, new Boundary(4, 0)))), Set.of(A));
		byte[] encoded = codec.encode(onlyA, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1)));
		var otherHeader = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(B, new Boundary(4, 0)))), Set.of(B));
		byte[] other = codec.encode(otherHeader, Map.<Target, Change>of(B, chunkChange(B, 3, 41, 4, 2)));
		int otherRecordBytes = other.length - PREFIX_BYTES - codec.headerFrameBytes(otherHeader) - MARKER_BYTES;
		var spliced = new byte[encoded.length + otherRecordBytes];
		System.arraycopy(encoded, 0, spliced, 0, encoded.length - MARKER_BYTES);
		System.arraycopy(other, PREFIX_BYTES + codec.headerFrameBytes(otherHeader), spliced,
			encoded.length - MARKER_BYTES, otherRecordBytes);
		System.arraycopy(encoded, encoded.length - MARKER_BYTES, spliced, encoded.length, MARKER_BYTES);
		assertThrows(IllegalArgumentException.class, () -> codec.decode(spliced));
	}

	@Test
	void rejectsInventoryTargetFromAnotherDimension() {
		var netherGroup = new Group("minecraft:the_nether", GROUP_ID);
		var header = header(4, Map.of(OVERWORLD, frontier(5, 12, Map.of(A, new Boundary(1, 0)), GROUP_ID)),
			Set.of(A, netherGroup));
		assertThrows(IllegalArgumentException.class,
			() -> codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 5, 12, 1, 4),
				netherGroup, groupChange(netherGroup, 5, 12, 5))));
	}

	@Test
	void rejectsMalformedDimensionBeforeEncoding() {
		String brokenDimension = "minecraft:" + (char) 0xD800;
		var broken = new Chunk(brokenDimension, 0, 0);
		var header = header(1, Map.of(new History(brokenDimension, OVERWORLD_ID),
			frontier(3, 41, Map.of(broken, new Boundary(9, 2)))), Set.of());
		assertThrows(IllegalArgumentException.class, () -> codec.encode(header, Map.<Target, Change>of()));
	}

	@Test
	void rejectsAmbiguousChunkOwnershipInAReceivedHeader() {
		byte[] first = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] second = history(OVERWORLD.dimension(), new UUID(0, 6), 4, 42, A.x(), A.z(), 10, 2).encoded();
		byte[] payload = new Raw().i64(6).i32(2).bytes(first).bytes(second).i32(0).encoded();
		assertThrows(IllegalArgumentException.class,
			() -> codec.decode(Raw.envelope(Raw.frame(FRAME_HEADER, payload),
				Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded()))));
	}

	@Test
	void acceptsGenerousLimitsWithoutOverflow() {
		var generous = new CycleEnvelopeCodec(new Limits(Integer.MAX_VALUE, 8, 8, 8, 8,
			Integer.MAX_VALUE, Integer.MAX_VALUE));
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		var decoded = generous.decode(generous.encode(header,
			Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1))));
		assertEquals(41, decoded.header().frontiers().get(OVERWORLD).tick());
		assertEquals(codec.headerFrameBytes(header), decoded.header().accountedBytes());
	}

	@Test
	void rejectsZeroHistoriesInAReceivedHeader() {
		byte[] payload = new Raw().i64(6).i32(0).i32(0).encoded();
		assertEquals("invalid history count", refusal(() -> codec.decode(Raw.envelope(
			Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())))),
			"a zero history count was refused as a count the frame cannot hold instead of a zero count");
	}

	@Test
	void rejectsHeaderThatCannotFitTheEnvelopeLimit() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of());
		int headerAndMarker = PREFIX_BYTES + codec.headerFrameBytes(header) + MARKER_BYTES;
		var limited = new CycleEnvelopeCodec(new Limits(headerAndMarker - 1, 8, 8, 8, 8, 64, 1_000));
		assertThrows(IllegalArgumentException.class, () -> limited.headerFrameBytes(header));
		assertThrows(IllegalArgumentException.class, () -> limited.encode(header, Map.<Target, Change>of()));
	}

	@Test
	void rejectsHistoryCountBeyondTheFrame() {
		byte[] payload = new Raw().i64(6).i32(64).i32(0).encoded();
		assertThrows(IllegalArgumentException.class,
			() -> codec.decode(Raw.envelope(Raw.frame(FRAME_HEADER, payload),
				Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded()))));
	}

	@Test
	void derivesAccountedBytesFromTheReceivedHeaderFrame() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		var decoded = codec.decode(codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1))));
		assertEquals(codec.headerFrameBytes(header), decoded.header().accountedBytes());
		assertTrue(decoded.header().accountedBytes() > 1);
	}

	@Test
	void encodesCanonicallyRegardlessOfRecordOrder() {
		var header = header(4, Map.of(OVERWORLD, frontier(5, 12, Map.of(A, new Boundary(1, 0)), GROUP_ID)),
			Set.of(A, GROUP));
		var first = new LinkedHashMap<Target, Change>();
		first.put(A, chunkChange(A, 5, 12, 1, 4));
		first.put(GROUP, groupChange(GROUP, 5, 12, 5));
		var second = new LinkedHashMap<Target, Change>();
		second.put(GROUP, groupChange(GROUP, 5, 12, 5));
		second.put(A, chunkChange(A, 5, 12, 1, 4));
		assertArrayEquals(codec.encode(header, first), codec.encode(header, second));
	}

	/**
	 * The header's own bytes, pinned. Every history, its chunks, its entity groups and the inventory are written in one
	 * canonical order, and nothing proved it: the maps and sets a header holds are immutable copies whose iteration order
	 * is whatever those copies produce, so a codec that wrote them in that order gave two different byte strings for the
	 * same content and every round-trip test still passed. The layout below is the preamble, the header frame, one record
	 * frame per target in the inventory's order, then the marker frame.
	 */
	@Test
	void writesTheHeaderInOneCanonicalOrder() {
		var frontiers = new LinkedHashMap<History, Frontier>();
		frontiers.put(NETHER, frontier(8, 7, Map.of(C, new Boundary(2, 0))));
		frontiers.put(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2), D, new Boundary(4, 0)),
			GROUP_ID, SECOND_GROUP_ID));
		var records = new LinkedHashMap<Target, Change>();
		records.put(GROUP, groupChange(GROUP, 3, 41, 5));
		records.put(D, chunkChange(D, 3, 41, 4, 2));
		records.put(A, chunkChange(A, 3, 41, 9, 1));
		var header = new Header(3, frontiers, Set.of(A, D, GROUP), 1);

		// The overworld history first: its name sorts before the nether's. Its chunks by x then z, its groups by id.
		var overworldHistory = new Raw().utf(OVERWORLD.dimension()).uuid(OVERWORLD_ID).i64(3).i64(41)
			.i32(2).i32(0).i32(0).i64(9).i64(2).i32(0).i32(1).i64(4).i64(0)
			.i32(2).uuid(GROUP_ID).uuid(SECOND_GROUP_ID);
		var netherHistory = new Raw().utf(NETHER.dimension()).uuid(NETHER_ID).i64(8).i64(7)
			.i32(1).i32(0).i32(0).i64(2).i64(0).i32(0);
		// Two chunks before the one group: the inventory orders by kind before dimension and identity.
		var headerPayload = new Raw().i64(3).i32(2)
			.bytes(overworldHistory.encoded()).bytes(netherHistory.encoded())
			.i32(3).bytes(chunkTarget(A).encoded()).bytes(chunkTarget(D).encoded())
			.bytes(groupTarget(GROUP).encoded()).encoded();

		assertArrayEquals(new Raw().i32(MAGIC).u8(FORMAT_VERSION)
				.bytes(Raw.frame(FRAME_HEADER, headerPayload))
				.bytes(Raw.frame(FRAME_RECORD, recordPayload(A, 3, 41, 9, new byte[]{1})))
				.bytes(Raw.frame(FRAME_RECORD, recordPayload(D, 3, 41, 4, new byte[]{2})))
				.bytes(Raw.frame(FRAME_RECORD, groupRecordPayload(GROUP, 3, 41, new byte[]{5})))
				.bytes(Raw.frame(FRAME_MARKER, new Raw().i64(3).encoded())).encoded(),
			codec.encode(header, records));
	}

	@Test
	void rejectsRecordKeyThatDoesNotMatchItsTarget() {
		var header = header(1, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		var records = Map.<Target, Change>of(A, chunkChange(B, 3, 41, 9, 1));
		assertThrows(IllegalArgumentException.class, () -> codec.encode(header, records));
	}

	@Test
	void rejectsRecordsThatDoNotMatchTheInventory() {
		var header = header(1, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2), B, new Boundary(4, 0)))), Set.of(A));
		var records = Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1), B, chunkChange(B, 3, 41, 4, 2));
		assertThrows(IllegalArgumentException.class, () -> codec.encode(header, records));
	}

	@Test
	void rejectsOversizedRecordPayload() {
		var limited = new CycleEnvelopeCodec(new Limits(100_000, 8, 8, 8, 8, 64, 4));
		var header = header(1, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		var change = new Change(A, 3, 41, 9, new byte[]{1, 2, 3, 4, 5});
		assertThrows(IllegalArgumentException.class, () -> limited.encode(header, Map.<Target, Change>of(A, change)));
	}

	@Test
	void rejectsDuplicateRecordFrame() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		byte[] encoded = codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1)));
		int headerBytes = codec.headerFrameBytes(header);
		int recordBytes = encoded.length - PREFIX_BYTES - headerBytes - MARKER_BYTES;
		var spliced = new byte[encoded.length + recordBytes];
		System.arraycopy(encoded, 0, spliced, 0, encoded.length - MARKER_BYTES);
		System.arraycopy(encoded, PREFIX_BYTES + headerBytes, spliced, encoded.length - MARKER_BYTES, recordBytes);
		System.arraycopy(encoded, encoded.length - MARKER_BYTES, spliced, encoded.length, MARKER_BYTES);
		assertThrows(IllegalArgumentException.class, () -> codec.decode(spliced));
	}

	@Test
	void rejectsTrailingBytesAfterMarker() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		byte[] encoded = codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1)));
		var padded = new byte[encoded.length + 1];
		System.arraycopy(encoded, 0, padded, 0, encoded.length);
		assertThrows(IllegalArgumentException.class, () -> codec.decode(padded));
	}

	@Test
	void rejectsMissingFinalMarker() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		byte[] encoded = codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1)));
		byte[] withoutMarker = java.util.Arrays.copyOf(encoded, encoded.length - MARKER_BYTES);
		assertThrows(IllegalArgumentException.class, () -> codec.decode(withoutMarker));
	}

	@Test
	void rejectsTruncatedEnvelope() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		byte[] encoded = codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1)));
		byte[] truncated = java.util.Arrays.copyOf(encoded, encoded.length - 2);
		assertThrows(IllegalArgumentException.class, () -> codec.decode(truncated));
	}

	@Test
	void rejectsMarkerThatDoesNotMatchTheHeader() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		byte[] encoded = codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1)));
		byte[] tampered = encoded.clone();
		tampered[tampered.length - 1] ^= 1;
		assertThrows(IllegalArgumentException.class, () -> codec.decode(tampered));
	}

	@Test
	void rejectsUnknownFrameType() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		byte[] encoded = codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1)));
		byte[] tampered = encoded.clone();
		tampered[PREFIX_BYTES] = 9;
		assertThrows(IllegalArgumentException.class, () -> codec.decode(tampered));
	}

	@Test
	void acceptsHandBuiltEnvelope() {
		byte[] payload = new Raw().i64(6).i32(1)
			.bytes(history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded())
			.i32(1).bytes(chunkTarget(A).encoded()).encoded();
		var decoded = codec.decode(Raw.envelope(Raw.frame(FRAME_HEADER, payload),
			Raw.frame(FRAME_RECORD, recordPayload(A, 3, 41, 9, new byte[]{1})),
			Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded())));
		assertEquals(6, decoded.header().sequence());
		assertEquals(41, decoded.header().frontiers().get(OVERWORLD).tick());
		assertEquals(FRAME_OVERHEAD + payload.length, decoded.header().accountedBytes());
	}

	@Test
	void rejectsDuplicateHistoryInAReceivedHeader() {
		byte[] history = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] payload = new Raw().i64(6).i32(2).bytes(history).bytes(history).i32(0).encoded();
		assertThrows(IllegalArgumentException.class,
			() -> codec.decode(Raw.envelope(Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded()))));
	}

	@Test
	void rejectsDuplicateInventoryTargetInAReceivedHeader() {
		byte[] history = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] payload = new Raw().i64(6).i32(1).bytes(history).i32(2)
			.bytes(chunkTarget(A).encoded()).bytes(chunkTarget(A).encoded()).encoded();
		assertThrows(IllegalArgumentException.class,
			() -> codec.decode(Raw.envelope(Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded()))));
	}

	@Test
	void rejectsInventoryTargetThatNoHistoryOwns() {
		byte[] history = history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded();
		byte[] payload = new Raw().i64(6).i32(1).bytes(history).i32(1).bytes(chunkTarget(B).encoded()).encoded();
		assertThrows(IllegalArgumentException.class,
			() -> codec.decode(Raw.envelope(Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded()))));
	}

	@Test
	void rejectsRecordBeforeHeader() {
		byte[] payload = new Raw().i64(6).i32(1)
			.bytes(history(OVERWORLD.dimension(), OVERWORLD_ID, 3, 41, A.x(), A.z(), 9, 2).encoded())
			.i32(1).bytes(chunkTarget(A).encoded()).encoded();
		assertThrows(IllegalArgumentException.class,
			() -> codec.decode(Raw.envelope(Raw.frame(FRAME_RECORD, recordPayload(A, 3, 41, 9, new byte[]{1})),
				Raw.frame(FRAME_HEADER, payload), Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded()))));
	}

	@Test
	void rejectsMissingHeader() {
		assertThrows(IllegalArgumentException.class,
			() -> codec.decode(Raw.envelope(Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded()))));
	}

	/**
	 * A name outside ASCII is a surrogate pair in UTF-16 and four bytes in UTF-8: the size preflight has to count the
	 * pair once and skip the low half, or the envelope it measures is not the envelope it writes.
	 */
	@Test
	void aDimensionNameWithASurrogatePairRoundTrips() {
		var emoji = "minecraft:\uD83D\uDE00";
		var history = new History(emoji, OVERWORLD_ID);
		var chunk = new Chunk(emoji, 0, 0);
		var header = header(6, Map.of(history, frontier(3, 41, Map.of(chunk, new Boundary(9, 2)))), Set.of(chunk));

		var decoded = codec.decode(codec.encode(header, Map.<Target, Change>of(chunk, chunkChange(chunk, 3, 41, 9, 1))));

		assertEquals(emoji, decoded.header().frontiers().keySet().iterator().next().dimension());
		assertEquals(emoji, decoded.records().keySet().iterator().next() instanceof Chunk read ? read.dimension() : null);
	}

	/** A high surrogate with nothing after it is not a name, and the preflight refuses it before anything is measured. */
	@Test
	void refusesADimensionNameEndingInALoneHighSurrogate() {
		var broken = "minecraft:\uD83D";
		var chunk = new Chunk(broken, 0, 0);
		var header = header(6, Map.of(new History(broken, OVERWORLD_ID), frontier(3, 41, Map.of(chunk, new Boundary(9, 2)))),
			Set.of(chunk));

		assertThrows(IllegalArgumentException.class,
			() -> codec.encode(header, Map.<Target, Change>of(chunk, chunkChange(chunk, 3, 41, 9, 1))));
	}

	/** A low surrogate without the high half is not a name either. */
	@Test
	void refusesADimensionNameWithALoneLowSurrogate() {
		var broken = "minecraft:\uDE00";
		var chunk = new Chunk(broken, 0, 0);
		var header = header(6, Map.of(new History(broken, OVERWORLD_ID), frontier(3, 41, Map.of(chunk, new Boundary(9, 2)))),
			Set.of(chunk));

		assertThrows(IllegalArgumentException.class,
			() -> codec.encode(header, Map.<Target, Change>of(chunk, chunkChange(chunk, 3, 41, 9, 1))));
	}

	/**
	 * Two peers that hold the same cycle have to produce the same bytes, so the record order is the canonical one and
	 * never the order the caller's map happens to iterate in.
	 */
	@Test
	void recordsAreWrittenInCanonicalOrderWhateverOrderTheMapHolds() {
		var low = new Group("minecraft:overworld", new UUID(0, 1));
		var high = new Group("minecraft:overworld", new UUID(0, 9));
		var header = header(4, Map.of(OVERWORLD, frontier(5, 12, Map.of(), new UUID(0, 1), new UUID(0, 9))),
			Set.of(high, low));
		var ascending = new LinkedHashMap<Target, Change>();
		ascending.put(low, groupChange(low, 5, 12, 5));
		ascending.put(high, groupChange(high, 5, 12, 6));
		var descending = new LinkedHashMap<Target, Change>();
		descending.put(high, groupChange(high, 5, 12, 6));
		descending.put(low, groupChange(low, 5, 12, 5));

		assertArrayEquals(codec.encode(header, ascending), codec.encode(header, descending));
	}

	/** A sequence is a long, so every one of its 64 bits crosses the wire and comes back. */
	@Test
	void aSequenceAboveTheIntRangeRoundTrips() {
		long sequence = 0x0123_4567_89AB_CDEFL;
		var header = header(sequence, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));

		var decoded = codec.decode(codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1))));

		assertEquals(sequence, decoded.header().sequence());
	}

	private static Header header(long sequence, Map<History, Frontier> frontiers, Set<? extends Target> inventory) {
		return new Header(sequence, frontiers, inventory, 1);
	}

	private static Frontier frontier(long generation, long tick, Map<Chunk, Boundary> chunks, UUID... groups) {
		return new Frontier(generation, tick, chunks, Set.of(groups));
	}

	private static Change chunkChange(Chunk chunk, long generation, long tick, long baseVersion, int payload) {
		return new Change(chunk, generation, tick, baseVersion, new byte[]{(byte) payload});
	}

	private static Change groupChange(Group group, long generation, long tick, int payload) {
		return Change.group(group, generation, tick, new byte[]{(byte) payload});
	}

	private static Raw history(String dimension, UUID id, long generation, long tick, int x, int z,
							   long version, long lastAppliedInput) {
		return new Raw().utf(dimension).uuid(id).i64(generation).i64(tick)
			.i32(1).i32(x).i32(z).i64(version).i64(lastAppliedInput).i32(0);
	}

	private static Raw chunkTarget(Chunk chunk) {
		return new Raw().u8(CHUNK_TARGET).utf(chunk.dimension()).i32(chunk.x()).i32(chunk.z());
	}

	private static Raw groupTarget(Group group) {
		return new Raw().u8(GROUP_TARGET).utf(group.dimension()).uuid(group.id());
	}

	private static byte[] groupRecordPayload(Group group, long generation, long tick, byte[] opaque) {
		return groupTarget(group).i64(generation).i64(tick).u8(0)
			.i32(opaque.length).bytes(opaque).encoded();
	}

	private static byte[] recordPayload(Chunk chunk, long generation, long tick, long baseVersion, byte[] opaque) {
		return chunkTarget(chunk).i64(generation).i64(tick).u8(1).i64(baseVersion)
			.i32(opaque.length).bytes(opaque).encoded();
	}

	/** Ids whose hash order is not their natural order, so an unsorted map cannot pass for a sorted one. */
	private static History history(int i) {
		return new History("minecraft:overworld",
			new UUID(0x1000000000000000L + ((long) i << 40), 0xC2B2AE3D27D4EB4FL * i));
	}

	private static UUID group(int i) {
		return new UUID(0x2000000000000000L + ((long) i << 40), 0xA5A3564E27F8862FL * i);
	}

	private static byte[] uuidBytes(UUID id) {
		return new Raw().uuid(id).encoded();
	}

	private static int indexOf(byte[] haystack, byte[] needle) {
		for (int i = 0; i + needle.length <= haystack.length; i++) {
			if (java.util.Arrays.equals(haystack, i, i + needle.length, needle, 0, needle.length)) return i;
		}
		return -1;
	}

	/** The message of the refusal an envelope or header earns, which distinguishes one guard from another. */
	private static String refusal(org.junit.jupiter.api.function.Executable action) {
		return assertThrows(IllegalArgumentException.class, action).getMessage();
	}

	/** Minimal byte builder for received envelopes that production encoding cannot produce. */
	private static final class Raw {
		private final ByteArrayOutputStream out = new ByteArrayOutputStream();

		Raw u8(int value) {
			out.write(value);
			return this;
		}

		Raw i32(int value) {
			out.write(value >>> 24);
			out.write(value >>> 16);
			out.write(value >>> 8);
			out.write(value);
			return this;
		}

		Raw i64(long value) {
			return i32((int) (value >>> 32)).i32((int) value);
		}

		Raw uuid(UUID id) {
			return i64(id.getMostSignificantBits()).i64(id.getLeastSignificantBits());
		}

		Raw utf(String value) {
			byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
			return i32(bytes.length).bytes(bytes);
		}

		Raw bytes(byte[] value) {
			out.writeBytes(value);
			return this;
		}

		byte[] encoded() {
			return out.toByteArray();
		}

		static byte[] frame(int type, byte[] payload) {
			return new Raw().u8(type).i32(payload.length).bytes(payload).encoded();
		}

		static byte[] envelope(byte[]... frames) {
			var envelope = new Raw().i32(MAGIC).u8(FORMAT_VERSION);
			for (byte[] frame : frames) envelope.bytes(frame);
			return envelope.encoded();
		}
	}
}
