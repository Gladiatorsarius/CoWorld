package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResidentChangeRecordTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkPos CHUNK = new ChunkPos(3, -4);
	private static final UUID BASELINE = new UUID(0L, 111L);
	private static final String DIGEST = "a".repeat(64);
	private static final BlockPos SELECTED = new BlockPos(CHUNK.getMinBlockX() + 2, 70, CHUNK.getMinBlockZ() + 3);

	private static final PlainSlotState STONE = new PlainSlotState("minecraft:stone");
	private static final PlainSlotState ANDESITE = new PlainSlotState("minecraft:andesite");

	private static ResidentChangeRecord.Payload payload() {
		return new ResidentChangeRecord.Payload(SELECTED, STONE, ANDESITE, DIGEST);
	}

	private static ResidentChunkDeltaInstall.Change change(long baseVersion, long resultVersion, long tick) {
		var scope = new ChunkCatchUp.Scope(BASELINE, DIMENSION, CHUNK, 5L);
		var delta = new ChunkCatchUp.Delta(scope, baseVersion, new ChunkCatchUp.Boundary(tick, resultVersion));
		return new ResidentChunkDeltaInstall.Change(delta, SELECTED, ResidentChunkDeltaInstall.SlotState.STONE,
			ResidentChunkDeltaInstall.SlotState.ANDESITE, DIGEST);
	}

	@Test
	void aPayloadRoundTripsThroughItsBytes() {
		byte[] bytes = ResidentChangeRecord.encode(payload());

		var decoded = ResidentChangeRecord.decode(bytes);

		assertEquals(payload(), decoded.orElseThrow());
	}

	@Test
	void anotherVersionIsRefused() {
		byte[] bytes = ResidentChangeRecord.encode(payload());
		bytes[3] = 3;

		assertTrue(ResidentChangeRecord.decode(bytes).isEmpty(), "an unknown version is refused");
		bytes[3] = 1;
		assertTrue(ResidentChangeRecord.decode(bytes).isEmpty(), "the one-slot version this format replaced is refused");
	}

	@Test
	void aStateAtTheLengthBoundIsAcceptedAndOneCharacterMoreIsRefused() throws java.io.IOException {
		var atBound = "minecraft:" + "a".repeat(ResidentChangeRecord.MAX_STATE_CHARS - "minecraft:".length());

		assertEquals(atBound, ResidentChangeRecord.decode(raw(atBound)).orElseThrow().from().id(),
			"the longest state the format allows still decodes");
		assertTrue(ResidentChangeRecord.decode(raw(atBound + "a")).isEmpty(), "one character more is refused");
	}

	/** A payload written by hand, so a state the record type itself would refuse can still be put on the wire. */
	private static byte[] raw(String fromId) throws java.io.IOException {
		var bytes = new java.io.ByteArrayOutputStream();
		try (var out = new java.io.DataOutputStream(bytes)) {
			out.writeInt(ResidentChangeRecord.VERSION);
			out.writeInt(1);
			out.writeInt(SELECTED.getX());
			out.writeInt(SELECTED.getY());
			out.writeInt(SELECTED.getZ());
			out.writeUTF(fromId);
			out.writeUTF("minecraft:andesite");
			out.writeUTF(DIGEST);
		}
		return bytes.toByteArray();
	}

	@Test
	void aTruncatedBodyOrTrailingBytesAreRefused() {
		byte[] bytes = ResidentChangeRecord.encode(payload());
		byte[] truncated = new byte[bytes.length - 1];
		System.arraycopy(bytes, 0, truncated, 0, truncated.length);
		byte[] extended = new byte[bytes.length + 1];
		System.arraycopy(bytes, 0, extended, 0, bytes.length);

		assertTrue(ResidentChangeRecord.decode(truncated).isEmpty());
		assertTrue(ResidentChangeRecord.decode(extended).isEmpty());
		assertTrue(ResidentChangeRecord.decode(null).isEmpty());
		assertTrue(ResidentChangeRecord.decode(new byte[0]).isEmpty());
	}

	@Test
	void anUnsupportedStateOrADigestThatIsNotHexIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new ResidentChangeRecord.Payload(SELECTED,
			STONE, new PlainSlotState("minecraft:stone"), DIGEST));
		assertThrows(IllegalArgumentException.class, () -> new ResidentChangeRecord.Payload(SELECTED,
			STONE, ANDESITE, "A".repeat(64)));
		assertThrows(NullPointerException.class, () -> new ResidentChangeRecord.Payload(SELECTED, null,
			ANDESITE, DIGEST));
	}

	@Test
	void theRecordCarriesTheChangesOwnBoundary() {
		CompletedCycles.Change record = ResidentChangeRecord.record(change(7L, 8L, 42L));

		assertEquals(new CompletedCycles.Chunk("minecraft:overworld", 3, -4), record.target());
		assertEquals(5L, record.generation());
		assertEquals(42L, record.tick());
		assertEquals(7L, record.baseVersion().getAsLong());
		assertArrayEquals(ResidentChangeRecord.encode(payload()), record.encoded());
		assertEquals(payload(), ResidentChangeRecord.decode(record.encoded()).orElseThrow());
	}

	@Test
	void aCanonicalStateStringThatIsNotOneOfTheResidentIdsRoundTrips() {
		var payload = new ResidentChangeRecord.Payload(SELECTED, new PlainSlotState("minecraft:dirt"),
			new PlainSlotState("minecraft:andesite"), DIGEST);

		assertEquals(payload, ResidentChangeRecord.decode(ResidentChangeRecord.encode(payload)).orElseThrow(),
			"the payload carries a state, not the resident path's pair of ids");
	}

	@Test
	void oneRecordCarriesEverySlotChangeOfATick() {
		var slots = new java.util.ArrayList<ResidentChangeRecord.Slot>();
		for (int index = 0; index < 22; index++) {
			slots.add(new ResidentChangeRecord.Slot(SELECTED.offset(index, 0, 0), STONE, ANDESITE));
		}
		var payload = new ResidentChangeRecord.Payload(slots, DIGEST);

		var decoded = ResidentChangeRecord.decode(ResidentChangeRecord.encode(payload)).orElseThrow();

		assertEquals(payload, decoded);
		assertEquals(22, decoded.slots().size(), "a redstone tick that moved 22 slots travels as one record");
	}

	@Test
	void aPayloadAtTheSlotBoundRoundTrips() {
		var slots = new java.util.ArrayList<ResidentChangeRecord.Slot>();
		for (int index = 0; index < ResidentChangeRecord.MAX_SLOTS; index++) {
			slots.add(new ResidentChangeRecord.Slot(SELECTED.offset(index, 0, 0), STONE, ANDESITE));
		}
		var payload = new ResidentChangeRecord.Payload(slots, DIGEST);

		assertEquals(Optional.of(payload), ResidentChangeRecord.decode(ResidentChangeRecord.encode(payload)),
			"the bound is a maximum: a record carrying every slot it allows is one this version reads");
	}

	@Test
	void aSlotCountAboveTheBoundIsRefusedOnDecodeAndOnConstruction() throws java.io.IOException {
		var bytes = new java.io.ByteArrayOutputStream();
		try (var out = new java.io.DataOutputStream(bytes)) {
			out.writeInt(ResidentChangeRecord.VERSION);
			out.writeInt(ResidentChangeRecord.MAX_SLOTS + 1);
		}

		assertTrue(ResidentChangeRecord.decode(bytes.toByteArray()).isEmpty(),
			"a count the format does not allow is refused before any slot body is read");

		var slots = new java.util.ArrayList<ResidentChangeRecord.Slot>();
		for (int index = 0; index <= ResidentChangeRecord.MAX_SLOTS; index++) {
			slots.add(new ResidentChangeRecord.Slot(SELECTED.offset(index, 0, 0), STONE, ANDESITE));
		}
		assertThrows(IllegalArgumentException.class, () -> new ResidentChangeRecord.Payload(slots, DIGEST));
	}

	@Test
	void aPayloadThatNamesOnePositionTwiceOrNoSlotAtAllIsRefused() {
		var twice = java.util.List.of(new ResidentChangeRecord.Slot(SELECTED, STONE, ANDESITE),
			new ResidentChangeRecord.Slot(SELECTED, ANDESITE, STONE));

		assertThrows(IllegalArgumentException.class, () -> new ResidentChangeRecord.Payload(twice, DIGEST));
		assertThrows(IllegalArgumentException.class,
			() -> new ResidentChangeRecord.Payload(java.util.List.of(), DIGEST));
	}

	@Test
	void theSingleSlotAccessorsRefuseAPayloadThatCarriesMore() {
		var payload = new ResidentChangeRecord.Payload(java.util.List.of(
			new ResidentChangeRecord.Slot(SELECTED, STONE, ANDESITE),
			new ResidentChangeRecord.Slot(SELECTED.offset(1, 0, 0), ANDESITE, STONE)), DIGEST);

		assertThrows(IllegalStateException.class, payload::selected);
	}

	@Test
	void theSlotStateIdsAreTheCanonicalBlockIds() {
		assertEquals("minecraft:stone", ResidentChunkDeltaInstall.SlotState.STONE.id());
		assertEquals("minecraft:andesite", ResidentChunkDeltaInstall.SlotState.ANDESITE.id());
		assertEquals(Optional.of(ResidentChunkDeltaInstall.SlotState.STONE),
			ResidentChunkDeltaInstall.SlotState.byId("minecraft:stone"));
		assertTrue(ResidentChunkDeltaInstall.SlotState.byId("minecraft:dirt").isEmpty());
	}

	@Test
	void refusesToEncodeNothing() {
		assertThrows(NullPointerException.class, () -> ResidentChangeRecord.encode(null));
		assertThrows(NullPointerException.class, () -> ResidentChangeRecord.record(null));
	}
}
