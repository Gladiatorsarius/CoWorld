package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.AdapterManifest;
import gladiatorsarius.coworld.common.hash.BlockCapture;
import gladiatorsarius.coworld.common.hash.CanonicalWriter;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * In-game checks of the snapshot adapter and the block section of a format-1 root against the real
 * 26.3 runtime and a live server chunk. A unit test cannot reach either: the adapter resolves native
 * accessors at runtime, and block capture reads a loaded chunk.
 */
public final class SnapshotCaptureGameTest {
	/** The nine roots a format-1 snapshot carries, per adapter.md. */
	private static final List<String> SNAPSHOT_ROOTS = List.of("blocks", "block_entities", "entities",
		"block_ticks", "fluid_ticks", "redstone", "random", "mod_data", "extra");

	@GameTest
	public void adapterManifestLoadsOnTheRunningServer(GameTestHelper helper) {
		SnapshotAdapter adapter = SnapshotAdapter.load().orElseThrow(() -> helper.assertionException(
			"the snapshot adapter did not load, so every handshake would be declined"));

		helper.assertFalse(adapter.schemaId() == null || adapter.schemaId().isBlank(),
			"the loaded adapter has no schema id");
		helper.assertTrue(adapter.schemaVersion() >= 1, "the loaded adapter has no schema version");

		Set<String> roots = new HashSet<>();
		for (AdapterManifest.Entry entry : adapter.manifest().entries()) {
			if ("root".equals(entry.kind())) roots.add(entry.target());
		}
		for (String root : SNAPSHOT_ROOTS) {
			helper.assertTrue(roots.contains(root), "the adapter manifest has no root entry for " + root);
		}
		helper.succeed();
	}

	@GameTest
	public void blockCaptureReadsTheLiveChunk(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos absolute = helper.absolutePos(new BlockPos(0, 1, 0));
		LevelChunk chunk = level.getChunk(absolute.getX() >> 4, absolute.getZ() >> 4);

		byte[] before = captureBlocks(chunk);
		helper.assertTrue(java.util.Arrays.equals(before, captureBlocks(chunk)),
			"two captures of an unchanged chunk must produce the same bytes");

		level.setBlockAndUpdate(absolute, Blocks.GOLD_BLOCK.defaultBlockState());
		byte[] after = captureBlocks(chunk);
		helper.assertFalse(java.util.Arrays.equals(before, after),
			"placing a block must change the captured block section");
		helper.succeed();
	}

	private static byte[] captureBlocks(LevelChunk chunk) {
		CanonicalWriter writer = new CanonicalWriter().rootCompound()
			.putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT)
			.putString("dimension", chunk.getLevel().dimension().identifier().toString())
			.putInt("chunk_x", chunk.getPos().x())
			.putInt("chunk_z", chunk.getPos().z());
		BlockCapture.capture(chunk, writer);
		return writer.end().toByteArray();
	}
}
