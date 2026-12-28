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

	private static ResidentChangeRecord.Payload payload() {
		return new ResidentChangeRecord.Payload(SELECTED, ResidentChunkDeltaInstall.SlotState.STONE,
			ResidentChunkDeltaInstall.SlotState.ANDESITE, DIGEST);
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
		bytes[3] = 2;

		assertTrue(ResidentChangeRecord.decode(bytes).isEmpty());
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
			ResidentChunkDeltaInstall.SlotState.STONE, ResidentChunkDeltaInstall.SlotState.STONE, DIGEST));
		assertThrows(IllegalArgumentException.class, () -> new ResidentChangeRecord.Payload(SELECTED,
			ResidentChunkDeltaInstall.SlotState.STONE, ResidentChunkDeltaInstall.SlotState.ANDESITE, "A".repeat(64)));
		assertThrows(NullPointerException.class, () -> new ResidentChangeRecord.Payload(SELECTED, null,
			ResidentChunkDeltaInstall.SlotState.ANDESITE, DIGEST));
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
