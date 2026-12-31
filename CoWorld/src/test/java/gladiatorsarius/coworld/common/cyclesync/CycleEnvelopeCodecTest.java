package gladiatorsarius.coworld.common.cyclesync;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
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
		assertThrows(IllegalArgumentException.class,
			() -> codec.decode(Raw.envelope(Raw.frame(FRAME_HEADER, payload),
				Raw.frame(FRAME_MARKER, new Raw().i64(6).encoded()))));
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

	/** Every limit is refused below its own minimum, so the smallest one each may take has to be accepted. */
	@Test
	void acceptsTheSmallestLimitEachFieldMayTake() {
		var smallest = new Limits(CycleEnvelopeCodec.FRAME_OVERHEAD, 1, 0, 0, 0, 1, 1);

		assertEquals(CycleEnvelopeCodec.FRAME_OVERHEAD, smallest.maxEnvelopeBytes());
		assertEquals(0, smallest.maxChunksPerHistory());
		assertEquals(0, smallest.maxEntityGroupsPerHistory());
		assertEquals(0, smallest.maxInventoryTargets());
		assertEquals(1, smallest.maxDimensionBytes());
		assertEquals(1, smallest.maxRecordBytes());
	}

	/** A dimension's byte length is counted in the encoding it travels in, not in UTF-16 units. */
	@Test
	void countsATwoByteCharacterAsTwoBytes() {
		var narrow = new CycleEnvelopeCodec(new Limits(100_000, 8, 8, 8, 8, 2, 1_000));
		var header = header(3, Map.of(new History("a\u0080", OVERWORLD_ID),
			frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of());

		assertThrows(IllegalArgumentException.class, () -> narrow.encode(header, Map.of()));
	}

	@Test
	void countsAThreeByteCharacterAsThreeBytes() {
		var narrow = new CycleEnvelopeCodec(new Limits(100_000, 8, 8, 8, 8, 3, 1_000));
		var header = header(3, Map.of(new History("a\u0800", OVERWORLD_ID),
			frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of());

		assertThrows(IllegalArgumentException.class, () -> narrow.encode(header, Map.of()));
	}

	/** A dimension that is exactly as long as its bound allows still travels. */
	@Test
	void acceptsADimensionExactlyAtItsByteBound() {
		var exact = new CycleEnvelopeCodec(new Limits(100_000, 8, 8, 8, 8, "minecraft:overworld".length(), 1_000));
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of());

		assertEquals(header.frontiers(), exact.decode(exact.encode(header, Map.of())).header().frontiers());
	}

	@Test
	void acceptsAOneByteDimension() {
		var single = new Chunk("x", 0, 0);
		var header = header(3, Map.of(new History("x", OVERWORLD_ID), frontier(3, 41, Map.of(single,
			new Boundary(9, 2)))), Set.of());

		assertEquals(header.frontiers(), codec.decode(codec.encode(header, Map.of())).header().frontiers());
	}

	/** The last history a limit allows still travels: the bound is refused above it, not at it. */
	@Test
	void acceptsTheLastHistoryItsBoundAllows() {
		var two = new CycleEnvelopeCodec(new Limits(100_000, 2, 8, 8, 8, 64, 1_000));
		var header = header(3, Map.of(
			OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2))),
			NETHER, frontier(4, 12, Map.of(C, new Boundary(1, 0)))), Set.of());

		assertEquals(header.frontiers(), two.decode(two.encode(header, Map.of())).header().frontiers());
	}

	/** The header frame's own size is exactly the bytes the writer puts on the wire for it. */
	@Test
	void theHeaderFrameSizeIsTheBytesTheWriterWrites() {
		var header = header(7, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of());
		int written = codec.encode(header, Map.<Target, Change>of()).length - PREFIX_BYTES - MARKER_BYTES;

		assertEquals(written, codec.headerFrameBytes(header));
	}

	/** An envelope exactly at the byte bound still travels both ways; one byte over is refused both ways. */
	@Test
	void acceptsAnEnvelopeExactlyAtItsByteBoundAndRefusesOneByteOver() {
		var header = header(7, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		byte[] encoded = codec.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1)));

		var exact = new CycleEnvelopeCodec(new Limits(encoded.length, 8, 8, 8, 8, 64, 1_000));
		assertArrayEquals(encoded, exact.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1))));
		assertEquals(1, exact.decode(encoded).records().size());

		var oneShort = new CycleEnvelopeCodec(new Limits(encoded.length - 1, 8, 8, 8, 8, 64, 1_000));
		assertThrows(IllegalArgumentException.class,
			() -> oneShort.encode(header, Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1))));
		assertThrows(IllegalArgumentException.class, () -> oneShort.decode(encoded));
	}

	/** A record exactly at its payload bound still travels; one byte over is refused. */
	@Test
	void acceptsARecordExactlyAtItsPayloadBoundAndRefusesOneByteOver() {
		var header = header(7, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)))), Set.of(A));
		Change change = new Change(A, 3, 41, 9, new byte[]{1, 2, 3, 4});

		var exact = new CycleEnvelopeCodec(new Limits(100_000, 8, 8, 8, 8, 64, 4));
		assertEquals(1, exact.decode(exact.encode(header, Map.of(A, change))).records().size());

		var oneShort = new CycleEnvelopeCodec(new Limits(100_000, 8, 8, 8, 8, 64, 3));
		assertThrows(IllegalArgumentException.class, () -> oneShort.encode(header, Map.of(A, change)));
	}

	/** The last chunk, entity group and inventory target each bound allows still travel. */
	@Test
	void acceptsTheLastChunkGroupAndInventoryTargetItsBoundAllows() {
		var header = header(3, Map.of(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2)), GROUP_ID)), Set.of(A, GROUP));
		var tight = new CycleEnvelopeCodec(new Limits(100_000, 8, 1, 1, 2, 64, 1_000));

		var records = Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1), GROUP, groupChange(GROUP, 3, 41, 1));

		assertEquals(header.frontiers(), tight.decode(tight.encode(header, records)).header().frontiers());
		assertEquals(Set.of(A, GROUP), tight.decode(tight.encode(header, records)).header().inventory());
	}

	/** The wire bytes do not depend on the order the maps and sets happen to hold their entries in. */
	@Test
	void theEnvelopeIsCanonicalWhateverOrderTheMapsAndSetsHold() {
		var chunksForward = new LinkedHashMap<Chunk, Boundary>();
		chunksForward.put(A, new Boundary(9, 2));
		chunksForward.put(D, new Boundary(4, 1));
		var chunksReverse = new LinkedHashMap<Chunk, Boundary>();
		chunksReverse.put(D, new Boundary(4, 1));
		chunksReverse.put(A, new Boundary(9, 2));

		var historiesForward = new LinkedHashMap<History, Frontier>();
		historiesForward.put(OVERWORLD, frontier(3, 41, chunksForward, GROUP_ID));
		historiesForward.put(NETHER, frontier(4, 12, Map.of(C, new Boundary(1, 0))));
		var historiesReverse = new LinkedHashMap<History, Frontier>();
		historiesReverse.put(NETHER, frontier(4, 12, Map.of(C, new Boundary(1, 0))));
		historiesReverse.put(OVERWORLD, frontier(3, 41, chunksReverse, GROUP_ID));

		var inventoryForward = new LinkedHashSet<Target>();
		inventoryForward.add(A);
		inventoryForward.add(GROUP);
		var inventoryReverse = new LinkedHashSet<Target>();
		inventoryReverse.add(GROUP);
		inventoryReverse.add(A);

		var forward = header(5, historiesForward, inventoryForward);
		var reverse = header(5, historiesReverse, inventoryReverse);
		var records = Map.<Target, Change>of(A, chunkChange(A, 3, 41, 9, 1), GROUP, groupChange(GROUP, 3, 41, 1));

		assertArrayEquals(codec.encode(forward, records), codec.encode(reverse, records));
	}

	/** The canonical chunk order is by x, then by z, and equal chunks compare equal. */
	@Test
	void theChunkOrderIsByXThenZ() {
		assertEquals(0, CycleEnvelopeCodec.compareChunks(A, A));
		assertTrue(CycleEnvelopeCodec.compareChunks(A, B) < 0);
		assertTrue(CycleEnvelopeCodec.compareChunks(A, D) < 0);
		assertTrue(CycleEnvelopeCodec.compareChunks(D, A) > 0);
	}

	/** The canonical history order is by dimension name, then by id. */
	@Test
	void theHistoryOrderIsByDimensionThenId() {
		assertEquals(0, CycleEnvelopeCodec.compareHistories(OVERWORLD, OVERWORLD));
		assertTrue(CycleEnvelopeCodec.compareHistories(OVERWORLD, NETHER) < 0);
		assertTrue(CycleEnvelopeCodec.compareHistories(NETHER, OVERWORLD) > 0);
		assertTrue(CycleEnvelopeCodec.compareHistories(OVERWORLD,
			new History("minecraft:overworld", new UUID(0, 99))) < 0);
	}

	/** A chunk sorts before a group, and groups sort by their id. */
	@Test
	void aChunkSortsBeforeAGroupAndGroupsByTheirId() {
		assertTrue(CycleEnvelopeCodec.compareTargets(A, GROUP) < 0);
		assertTrue(CycleEnvelopeCodec.compareTargets(GROUP, A) > 0);
		assertTrue(CycleEnvelopeCodec.compareTargets(GROUP, new Group("minecraft:overworld", SECOND_GROUP_ID)) < 0);
		assertTrue(CycleEnvelopeCodec.compareTargets(B, A) > 0);
		assertTrue(CycleEnvelopeCodec.compareTargets(A, C) < 0);
		assertTrue(CycleEnvelopeCodec.compareTargets(C, A) > 0);
		assertEquals(CHUNK_TARGET, CycleEnvelopeCodec.targetKind(A));
		assertEquals(GROUP_TARGET, CycleEnvelopeCodec.targetKind(GROUP));
	}

	/** The history rows are sorted whatever order the map holds them in. */
	@Test
	void theHistoryRowsAreSortedWhateverOrderTheMapHoldsThem() {
		var frontiers = new LinkedHashMap<History, Frontier>();
		frontiers.put(NETHER, frontier(4, 12, Map.of(C, new Boundary(1, 0))));
		frontiers.put(OVERWORLD, frontier(3, 41, Map.of(A, new Boundary(9, 2))));

		assertEquals(List.of(OVERWORLD, NETHER),
			CycleEnvelopeCodec.sortedHistories(frontiers).stream().map(Map.Entry::getKey).toList());
	}

	/** The rows are sorted whatever order the map holds them in. */
	@Test
	void theChunkRowsAreSortedWhateverOrderTheMapHoldsThem() {
		var chunks = new LinkedHashMap<Chunk, Boundary>();
		chunks.put(D, new Boundary(4, 1));
		chunks.put(B, new Boundary(5, 1));
		chunks.put(A, new Boundary(9, 2));

		assertEquals(List.of(A, D, B),
			CycleEnvelopeCodec.sortedChunks(chunks).stream().map(Map.Entry::getKey).toList());
	}
}
