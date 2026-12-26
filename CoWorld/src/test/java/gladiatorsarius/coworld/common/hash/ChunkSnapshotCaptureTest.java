package gladiatorsarius.coworld.common.hash;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChunkSnapshotCaptureTest {
	private static final Identifier DIMENSION = Identifier.tryParse("test:simulated");
	private static final ChunkPos CHUNK = new ChunkPos(-3, 5);
	private static final RngCapture.PartitionState PARTITION = new RngCapture.PartitionState(
		new RngCapture.State(RngCapture.State.LEGACY, 42, true, -0.0), -7);

	@Test
	void writesExactFormatOneRootWithSuppliedPartition() {
		byte[] actual = ChunkSnapshotCapture.encodeRoot(DIMENSION, CHUNK, PARTITION, writer -> {
			writer.beginList("blocks").addString("sentinel").end();
			writer.beginList("block_entities").end();
			writer.beginList("entities").end();
			writer.beginList("block_ticks").end();
			writer.beginList("fluid_ticks").end();
			writer.beginCompound("extra").putLong("sub_tick_count", 13).end();
		});

		// The sentinels exercise only composition. They are not valid native sections.
		var expected = new CanonicalWriter().rootCompound().putInt("hash_format", 1)
			.putString("dimension", "test:simulated").putInt("chunk_x", -3).putInt("chunk_z", 5);
		expected.beginList("blocks").addString("sentinel").end();
		expected.beginList("block_entities").end();
		expected.beginList("entities").end();
		expected.beginList("block_ticks").end();
		expected.beginList("fluid_ticks").end();
		expected.beginCompound("extra").putLong("sub_tick_count", 13).end();
		expected.beginCompound("redstone").end();
		expected.beginCompound("mod_data").end();
		expected.beginCompound("random").putString("kind", "legacy").putLong("seed", 42)
			.putByte("have_next_next_gaussian", (byte) 1).putDouble("next_next_gaussian", -0.0)
			.putInt("position_state", -7).end();
		assertArrayEquals(expected.end().toByteArray(), actual);
	}

	@Test
	void neverReturnsBytesWhenASectionDeclines() {
		var decline = new IllegalStateException("unsupported chunk state");
		assertSame(decline, assertThrows(IllegalStateException.class, () ->
			ChunkSnapshotCapture.encodeRoot(DIMENSION, CHUNK, PARTITION, writer -> {
				writer.beginList("blocks").end();
				throw decline;
			})));
	}
}
