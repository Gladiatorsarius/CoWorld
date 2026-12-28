package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.BlockSnapshotRestore;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The blocks restore staging against a live chunk's own build height.
 *
 * <p>adapter.md stages the complete {@code blocks} list into detached native palettes before anything is installed,
 * and it refuses a list that does not match the destination's build height, order or registry. The captured list is
 * the only real one there is, and the capture refuses while the level is handling a tick, so the work runs inside the
 * end-of-tick event.
 */
public final class BlocksRestoreStagingGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);

	@GameTest
	public void aCapturedBlockListStagesIntoPalettes(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
				ListTag blocks = blocksOf(level, position);
				int sections = BlockSnapshotRestore.stage(blocks, level).size();
				result.set(sections == level.getHeight() >> 4 ? "ok" : "the stage produced " + sections
					+ " sections for a height of " + level.getHeight());
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "blocks staging: " + result.get());
			helper.succeed();
		});
	}

	@GameTest
	public void anUnknownBlockIdIsRefused(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
				ListTag blocks = blocksOf(level, position);
				((CompoundTag) blocks.get(0)).putString("state", "coworld:not_a_block");
				try {
					BlockSnapshotRestore.stage(blocks, level);
					result.set("a block list naming an unknown block was staged");
				} catch (IllegalArgumentException refused) {
					result.set("refused");
				}
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("refused".equals(result.get()), "unknown block: " + result.get());
			helper.succeed();
		});
	}

	private static ListTag blocksOf(ServerLevel level, ChunkPos position) {
		byte[] bytes = capture(level, position);
		var root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
		return root.getList("blocks").orElseThrow();
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
	}
}
