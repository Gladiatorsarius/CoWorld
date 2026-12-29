package gladiatorsarius.coworld.gametest.support;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * The capture a game test needs, and the one place it runs.
 *
 * <p>A capture reads a loaded chunk and refuses while the level is handling a tick, so every test that reads a live
 * chunk root runs its work at the end-of-tick event and reports one outcome: {@code ok}, or what was wrong. The random
 * partition comes from the production seed provider, never from a seed the test invents, because a test that invents
 * its own seed cannot fail the way a real server does.
 *
 * <p>This class lives in the {@code support} package, which the game-test scan leaves out, so it registers no test.
 */
public final class GameTestCapture {
	public static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final long SEED = 0x5EEDL;

	private GameTestCapture() {
	}

	/** The chunk a position falls in. */
	public static ChunkPos chunkOf(BlockPos position) {
		return new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
	}

	public static byte[] captureAt(ServerLevel level, ChunkPos position) {
		return captureAt(level, position, List.of());
	}

	/** A capture of the live chunk at {@code position}, on the partition the production seed provider creates. */
	public static byte[] captureAt(ServerLevel level, ChunkPos position, List<? extends Entity> entities) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(SEED))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), entities, partitions);
	}

	public static CompoundTag rootAt(ServerLevel level, ChunkPos position) {
		return rootAt(level, position, List.of());
	}

	/** The adapter-checked root of the live chunk at {@code position}. */
	public static CompoundTag rootAt(ServerLevel level, ChunkPos position, List<? extends Entity> entities) {
		return SnapshotAdapter.decodeRoot(captureAt(level, position, entities), LIMITS,
			level.dimension().identifier(), position);
	}

	/**
	 * Runs {@code body} once at a server tick tail and asserts that it answered {@code ok}, so a test states only what
	 * it checks and where it checks it.
	 */
	public static void onceAtServerTail(GameTestHelper helper, String label, Function<ServerLevel, String> body) {
		var outcome = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(outcome.get())) return;
			try {
				outcome.set(body.apply(helper.getLevel()));
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(outcome.get()), label + ": " + outcome.get());
			helper.succeed();
		});
	}
}
