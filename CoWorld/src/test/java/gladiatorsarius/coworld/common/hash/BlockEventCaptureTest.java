package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockEventData;
import org.junit.jupiter.api.Test;

import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockEventCaptureTest {
	@Test
	void writesEmptyList() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		BlockEventCapture.write(List.of(), 0, 0, event -> "minecraft:chest", writer);
		writer.end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a000000010000000c626c6f636b5f6576656e74730900000000"), writer.toByteArray());
	}

	@Test
	void writesEventInInsertionOrderAndGoldenBytes() {
		BlockEventData in = new BlockEventData(new BlockPos(1, -2, 3), null, 4, 5);
		BlockEventData out = new BlockEventData(new BlockPos(16, 0, 0), null, 0, 0);
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		BlockEventCapture.write(List.of(in, out), 0, 0, event -> "minecraft:chest", writer);
		writer.end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a000000010000000c626c6f636b5f6576656e747309000000010a0000000600000005626c6f636b080000000f6d696e6563726166743a636865737400000007706172616d5f61030000000400000007706172616d5f62030000000500000001780300000001000000017903fffffffe000000017a0300000003"),
			writer.toByteArray());
	}

	@Test
	void matchesNegativeChunkCoordinates() {
		assertTrue(BlockEventCapture.inChunk(new BlockPos(-1, 0, -16), -1, -1));
		assertTrue(BlockEventCapture.inChunk(new BlockPos(-16, 0, -1), -1, -1));
		assertFalse(BlockEventCapture.inChunk(new BlockPos(0, 0, 0), -1, -1));
	}
}
