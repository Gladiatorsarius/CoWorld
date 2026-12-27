package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Group;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.common.protocol.CyclePackets.Cycle;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CyclePacketsTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final String NETHER = "minecraft:the_nether";
	private static final UUID HISTORY = new UUID(0L, 7L);
	private static final UUID GROUP = new UUID(0L, 9L);
	private static final Chunk WEST = new Chunk(OVERWORLD, -1, 4);
	private static final Chunk EAST = new Chunk(OVERWORLD, 0, 4);

	@Test
	void roundTripsAHeartbeatWithNoRecords() {
		var cycle = new Cycle(4, Map.of(new History(OVERWORLD, HISTORY),
			new Frontier(3, 120, Map.of(WEST, new Boundary(5, 2)), Set.of(GROUP))), Map.of());

		var decoded = decode(encode(cycle));

		assertEquals(cycle.sequence(), decoded.sequence());
		assertEquals(cycle.frontiers(), decoded.frontiers());
		assertTrue(decoded.records().isEmpty(), "a no-change cycle carries frontiers and no records");
		assertEquals(120, decoded.frontiers().get(new History(OVERWORLD, HISTORY)).tick());
	}

	@Test
	void roundTripsChunkAndGroupRecords() {
		var frontier = new Frontier(3, 121, Map.of(WEST, new Boundary(6, 2), EAST, new Boundary(1, 0)), Set.of(GROUP));
		var records = new LinkedHashMap<Target, Change>();
		records.put(WEST, new Change(WEST, 3, 121, 5, new byte[] {1, 2, 3}));
		records.put(new Group(OVERWORLD, GROUP), Change.group(new Group(OVERWORLD, GROUP), 3, 121, new byte[] {4}));
		var cycle = new Cycle(5, Map.of(new History(OVERWORLD, HISTORY), frontier), records);

		var decoded = decode(encode(cycle));

		assertEquals(cycle.sequence(), decoded.sequence());
		assertEquals(cycle.frontiers(), decoded.frontiers());
		assertEquals(cycle.records().keySet(), decoded.records().keySet());
		for (var target : cycle.records().keySet()) {
			var expected = cycle.records().get(target);
			var actual = decoded.records().get(target);
			assertEquals(expected.generation(), actual.generation());
			assertEquals(expected.tick(), actual.tick());
			assertEquals(expected.baseVersion(), actual.baseVersion());
			assertArrayEquals(expected.encoded(), actual.encoded());
		}
		assertEquals(OptionalLong.of(5), decoded.records().get(WEST).baseVersion());
		assertEquals(OptionalLong.empty(), decoded.records().get(new Group(OVERWORLD, GROUP)).baseVersion());
	}

	@Test
	void headerCarriesTheEnvelopeByteCountItIsGiven() {
		var cycle = new Cycle(2, Map.of(new History(OVERWORLD, HISTORY),
			new Frontier(0, 1, Map.of(WEST, new Boundary(0, 0)), Set.of())), Map.of());

		var header = cycle.header(4096);

		assertEquals(2, header.sequence());
		assertEquals(4096, header.accountedBytes());
		assertEquals(Set.of(), header.inventory());
	}

	@Test
	void rejectsASequenceBelowOne() {
		Check.rejects(() -> new Cycle(0, Map.of(), Map.of()));
	}

	@Test
	void rejectsARecordOutsideEveryFrontier() {
		var elsewhere = new Chunk(NETHER, 9, 9);
		Check.rejects(() -> new Cycle(1, Map.of(new History(OVERWORLD, HISTORY),
			new Frontier(0, 1, Map.of(WEST, new Boundary(0, 0)), Set.of())),
			Map.of(elsewhere, new Change(elsewhere, 0, 1, 0, new byte[] {1}))));
	}

	@Test
	void rejectsAGroupRecordNoFrontierAdvertises() {
		var group = new Group(OVERWORLD, new UUID(0L, 11L));
		Check.rejects(() -> new Cycle(1, Map.of(new History(OVERWORLD, HISTORY),
			new Frontier(0, 1, Map.of(WEST, new Boundary(0, 0)), Set.of(GROUP))),
			Map.of(group, Change.group(group, 0, 1, new byte[] {1}))));
	}

	@Test
	void rejectsAGroupRecordInAnotherDimension() {
		var elsewhere = new Group(NETHER, GROUP);
		Check.rejects(() -> new Cycle(1, Map.of(new History(OVERWORLD, HISTORY),
			new Frontier(0, 1, Map.of(WEST, new Boundary(0, 0)), Set.of(GROUP))),
			Map.of(elsewhere, Change.group(elsewhere, 0, 1, new byte[] {1}))));
	}

	@Test
	void rejectsAChunkRecordWithoutABaseVersion() {
		Check.rejects(() -> new Change(WEST, 0, 1, OptionalLong.empty(), new byte[] {1}));
	}

	@Test
	void rejectsAGroupRecordWithABaseVersion() {
		Check.rejects(() -> new Change(new Group(OVERWORLD, GROUP), 0, 1, OptionalLong.of(1), new byte[] {1}));
	}

	@Test
	void rejectsTrailingBytes() {
		FriendlyByteBuf buf = encode(new Cycle(1, Map.of(new History(OVERWORLD, HISTORY),
			new Frontier(0, 1, Map.of(WEST, new Boundary(0, 0)), Set.of())), Map.of()));
		buf.writeByte(0);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsHistoriesOutOfOrder() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(2);
		history(buf, NETHER, HISTORY, 0, 1, 0);
		history(buf, OVERWORLD, HISTORY, 0, 1, 0);
		buf.writeVarInt(0);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsARepeatedFrontierChunk() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(1);
		buf.writeUtf(OVERWORLD);
		buf.writeUUID(HISTORY);
		buf.writeVarLong(0);
		buf.writeVarLong(1);
		buf.writeVarInt(2);
		chunk(buf, WEST);
		chunk(buf, WEST);
		buf.writeVarInt(0);
		buf.writeVarInt(0);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsAnUnknownTargetKind() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(1);
		history(buf, OVERWORLD, HISTORY, 0, 1, 0);
		buf.writeVarInt(1);
		buf.writeByte(7);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsAnOversizedCount() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(CyclePackets.MAX_HISTORIES + 1);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsANegativeCount() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(-1);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsAnOversizedRecord() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(1);
		history(buf, OVERWORLD, HISTORY, 0, 1, 0);
		buf.writeVarInt(1);
		buf.writeByte(0);
		buf.writeUtf(OVERWORLD);
		buf.writeInt(0);
		buf.writeInt(0);
		buf.writeVarLong(0);
		buf.writeVarLong(1);
		buf.writeBoolean(true);
		buf.writeVarLong(0);
		buf.writeVarInt(CyclePackets.MAX_RECORD_BYTES + 1);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void typeReturnsTheCycleType() {
		assertEquals(Cycle.TYPE, new Cycle(1, Map.of(), Map.of()).type());
	}

	@Test
	void rejectsARepeatedHistory() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(2);
		history(buf, OVERWORLD, HISTORY, 0, 1, 0);
		history(buf, OVERWORLD, HISTORY, 0, 1, 0);
		buf.writeVarInt(0);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsARepeatedEntityGroup() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(1);
		buf.writeUtf(OVERWORLD);
		buf.writeUUID(HISTORY);
		buf.writeVarLong(0);
		buf.writeVarLong(1);
		buf.writeVarInt(0);
		buf.writeVarInt(2);
		buf.writeUUID(GROUP);
		buf.writeUUID(GROUP);
		buf.writeVarInt(0);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsARepeatedRecordTarget() {
		FriendlyByteBuf buf = recordCycle(WEST);
		record(buf, WEST);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsFrontierChunksOutOfOrder() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(1);
		buf.writeUtf(OVERWORLD);
		buf.writeUUID(HISTORY);
		buf.writeVarLong(0);
		buf.writeVarLong(1);
		buf.writeVarInt(2);
		chunk(buf, EAST);
		chunk(buf, WEST);
		buf.writeVarInt(0);
		buf.writeVarInt(0);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsEntityGroupsOutOfOrder() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(1);
		buf.writeUtf(OVERWORLD);
		buf.writeUUID(HISTORY);
		buf.writeVarLong(0);
		buf.writeVarLong(1);
		buf.writeVarInt(0);
		buf.writeVarInt(2);
		buf.writeUUID(new UUID(0L, 9L));
		buf.writeUUID(new UUID(0L, 8L));
		buf.writeVarInt(0);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void rejectsRecordsOutOfOrder() {
		FriendlyByteBuf buf = recordCycle(EAST);
		record(buf, WEST);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	@Test
	void roundTripsGroupsInTheDefinedOrder() {
		// Two pairs: one differing only in the low bits, one only in the high bits, so both halves of the
		// comparator decide an order that the decoder then has to accept.
		var groups = Set.of(new UUID(0L, 1L), new UUID(0L, 2L), new UUID(1L, 0L), new UUID(2L, 0L));
		var cycle = new Cycle(6, Map.of(new History(OVERWORLD, HISTORY),
			new Frontier(1, 4, Map.of(WEST, new Boundary(1, 1)), groups)), Map.of());

		var decoded = decode(encode(cycle));

		assertEquals(groups, decoded.frontiers().get(new History(OVERWORLD, HISTORY)).entityGroups());
	}

	@Test
	void roundTripsRecordsInTheDefinedOrderAcrossBothTargetKinds() {
		var lowGroup = new Group(OVERWORLD, new UUID(0L, 1L));
		var highGroup = new Group(OVERWORLD, new UUID(0L, 2L));
		var records = new LinkedHashMap<Target, Change>();
		records.put(EAST, new Change(EAST, 3, 121, 5, new byte[] {2}));
		records.put(WEST, new Change(WEST, 3, 121, 5, new byte[] {1}));
		records.put(highGroup, Change.group(highGroup, 3, 121, new byte[] {4}));
		records.put(lowGroup, Change.group(lowGroup, 3, 121, new byte[] {3}));
		var frontier = new Frontier(3, 121, Map.of(WEST, new Boundary(6, 2), EAST, new Boundary(1, 0)),
			Set.of(lowGroup.id(), highGroup.id()));
		var cycle = new Cycle(8, Map.of(new History(OVERWORLD, HISTORY), frontier), records);

		var decoded = decode(encode(cycle));

		assertEquals(Set.of(WEST, EAST, lowGroup, highGroup), decoded.records().keySet());
	}

	@Test
	void rejectsARecordListWithAGroupBeforeAChunk() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(1);
		buf.writeUtf(OVERWORLD);
		buf.writeUUID(HISTORY);
		buf.writeVarLong(0);
		buf.writeVarLong(1);
		buf.writeVarInt(1);
		chunk(buf, WEST);
		buf.writeVarInt(1);
		buf.writeUUID(GROUP);
		buf.writeVarInt(2);
		groupRecord(buf, GROUP);
		record(buf, WEST);

		Check.rejects(() -> Cycle.CODEC.decode(buf));
	}

	private static void groupRecord(FriendlyByteBuf buf, UUID id) {
		buf.writeByte(1);
		buf.writeUtf(OVERWORLD);
		buf.writeUUID(id);
		buf.writeVarLong(0);
		buf.writeVarLong(1);
		buf.writeBoolean(false);
		buf.writeByteArray(new byte[] {1});
	}

	@Test
	void acceptsACountExactlyAtTheBound() {
		var groups = new java.util.LinkedHashSet<UUID>();
		for (long index = 0; index < CyclePackets.MAX_GROUPS; index++) {
			groups.add(new UUID(0L, index));
		}
		var cycle = new Cycle(7, Map.of(new History(OVERWORLD, HISTORY),
			new Frontier(1, 4, Map.of(WEST, new Boundary(1, 1)), groups)), Map.of());

		var decoded = decode(encode(cycle));

		assertEquals(CyclePackets.MAX_GROUPS, decoded.frontiers().get(new History(OVERWORLD, HISTORY)).entityGroups().size());
	}

	/** A cycle whose frontier advertises one chunk, with a record section the caller fills. */
	private static FriendlyByteBuf recordCycle(Chunk advertised) {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarLong(1);
		buf.writeVarInt(1);
		buf.writeUtf(OVERWORLD);
		buf.writeUUID(HISTORY);
		buf.writeVarLong(0);
		buf.writeVarLong(1);
		buf.writeVarInt(2);
		chunk(buf, WEST);
		chunk(buf, EAST);
		buf.writeVarInt(0);
		buf.writeVarInt(2);
		record(buf, advertised);
		return buf;
	}

	private static void record(FriendlyByteBuf buf, Chunk chunk) {
		buf.writeByte(0);
		buf.writeUtf(chunk.dimension());
		buf.writeInt(chunk.x());
		buf.writeInt(chunk.z());
		buf.writeVarLong(0);
		buf.writeVarLong(1);
		buf.writeBoolean(true);
		buf.writeVarLong(0);
		buf.writeByteArray(new byte[] {1});
	}

	private static void history(FriendlyByteBuf buf, String dimension, UUID id, long generation, long tick,
								int chunks) {
		buf.writeUtf(dimension);
		buf.writeUUID(id);
		buf.writeVarLong(generation);
		buf.writeVarLong(tick);
		buf.writeVarInt(chunks);
		buf.writeVarInt(0);
	}

	private static void chunk(FriendlyByteBuf buf, Chunk chunk) {
		buf.writeUtf(chunk.dimension());
		buf.writeInt(chunk.x());
		buf.writeInt(chunk.z());
		buf.writeVarLong(0);
		buf.writeVarLong(0);
	}

	private static FriendlyByteBuf encode(Cycle cycle) {
		FriendlyByteBuf buf = Wire.buffer();
		Cycle.CODEC.encode(buf, cycle);
		return buf;
	}

	private static Cycle decode(FriendlyByteBuf buf) {
		return Cycle.CODEC.decode(buf);
	}
}
