package gladiatorsarius.coworld.common.hash;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HexFormat;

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
		var expected = new CanonicalWriter().rootCompound().putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT)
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
	void writesTheDocumentedRootGoldenBytes() {
		// The root itself is the one capture site whose composition no vector pinned: every section writer has its own
		// golden bytes, and this pins the order and the three supplied fields the assembler adds around them.
		byte[] actual = ChunkSnapshotCapture.encodeRoot(DIMENSION, CHUNK, PARTITION, writer -> {
			writer.beginList("blocks").end();
			writer.beginList("block_entities").end();
			writer.beginList("entities").end();
			writer.beginList("block_ticks").end();
			writer.beginList("fluid_ticks").end();
			writer.beginCompound("extra").putLong("sub_tick_count", 13).end();
		});

		assertArrayEquals(HexFormat.of().parseHex("0a0000000d0000000e626c6f636b5f656e74697469657309000000000000000b626c6f636b5f7469636b73090000000000000006626c6f636b730900"
			+ "000000000000076368756e6b5f7803fffffffd000000076368756e6b5f7a03000000050000000964696d656e73696f6e080000000e746573743a7369"
			+ "6d756c6174656400000008656e74697469657309000000000000000565787472610a000000010000000e7375625f7469636b5f636f756e7404000000"
			+ "000000000d0000000b666c7569645f7469636b7309000000000000000b686173685f666f726d61740300000004000000086d6f645f646174610a0000"
			+ "00000000000672616e646f6d0a0000000500000017686176655f6e6578745f6e6578745f676175737369616e0101000000046b696e6408000000066c"
			+ "6567616379000000126e6578745f6e6578745f676175737369616e0680000000000000000000000e706f736974696f6e5f737461746503fffffff900"
			+ "0000047365656404000000000000002a0000000872656473746f6e650a00000000"), actual);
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
