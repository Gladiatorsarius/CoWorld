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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * The capture a game test needs, and the one place it runs.
 *
 * <p>A capture reads a loaded chunk and refuses while the level is handling a tick, so every test that reads a live
 * chunk root runs its work at the end-of-tick event and reports one outcome: {@code ok}, or what was wrong. The random
 * partition comes from the production seed provider with a fixed seed, so the fixture is deterministic while the
 * provider path itself is the one under test. The decode limits are the protocol's own snapshot budget.
 *
 * <p>One listener drains every tail task, however many tests queue one, so the game-test mod registers a single tick
 * hook rather than one per test.
 *
 * <p>This class lives in the {@code support} package, which the game-test scan leaves out, so it registers no test.
 */
public final class GameTestCapture {
	/**
	 * The bytes one capture produced, or a failure that names why it declined. A test that only reads the optional
	 * reports "No value present", which hides the one thing the answer carried: a chunk that was not loaded, a level
	 * handling a tick, light the engine has not published, or a capture that threw.
	 */
	public static byte[] bytesOrDecline(
			gladiatorsarius.coworld.server.sync.ChunkSnapshotSender.Captures.Captured captured) {
		return captured.bytes().orElseThrow(() -> new IllegalStateException(
			"the capture declined: " + captured.declinedBecause().orElse("no reason recorded")));
	}

	/** Why one capture declined, for a test that reports the answer instead of failing on it. */
	public static String whyDeclined(
			gladiatorsarius.coworld.server.sync.ChunkSnapshotSender.Captures.Captured captured) {
		return captured.declinedBecause().orElse("no reason recorded");
	}

	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	private static final long SEED = 0x5EEDL;
	/** Work waiting for the next server tail. */
	private static final List<Runnable> AT_TAIL = new CopyOnWriteArrayList<>();
	private static volatile boolean listening;

	private GameTestCapture() {
	}

	/** The chunk a position falls in. */
	public static ChunkPos chunkOf(BlockPos position) {
		return new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
	}

	/** The partition this fixture captures on, created by the production seed provider from a fixed seed. */
	public static RngCapture.Partitions partitionsAt(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(SEED))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		return partitions;
	}

	public static CompoundTag rootAt(ServerLevel level, ChunkPos position) {
		return rootAt(level, position, List.of());
	}

	/** The adapter-checked root of the live chunk at {@code position}, with the entities the caller supplies. */
	public static CompoundTag rootAt(ServerLevel level, ChunkPos position, List<? extends Entity> entities) {
		return rootAtWithPartitions(level, position, entities, partitionsAt(level, position));
	}

	/**
	 * The adapter-checked root of the live chunk on a partition the caller owns and may already have advanced, which is
	 * what a continuation check needs.
	 */
	public static CompoundTag rootAtWithPartitions(ServerLevel level, ChunkPos position,
			List<? extends Entity> entities, RngCapture.Partitions partitions) {
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		byte[] bytes = ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), entities,
			partitions);
		return SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
	}

	/**
	 * Runs {@code body} once at a server tick tail and asserts that it answered {@code ok}, so a test states only what
	 * it checks and where it checks it.
	 */
	public static void onceAtServerTail(GameTestHelper helper, String label, Function<ServerLevel, String> body) {
		var outcome = new AtomicReference<String>("not run");
		var finished = new AtomicBoolean();
		atServerTail(() -> {
			if (finished.get() || !"not run".equals(outcome.get())) return;
			try {
				outcome.set(body.apply(helper.getLevel()));
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			finished.set(true);
			helper.assertTrue("ok".equals(outcome.get()), label + ": " + outcome.get());
			helper.succeed();
		});
	}

	/** Queues {@code task} for the next server tail. */
	public static void atServerTail(Runnable task) {
		AT_TAIL.add(task);
		if (listening) return;
		synchronized (GameTestCapture.class) {
			if (listening) return;
			listening = true;
			ServerTickEvents.END_SERVER_TICK.register(server -> {
				for (Runnable next : List.copyOf(AT_TAIL)) {
					AT_TAIL.remove(next);
					try {
						next.run();
					} catch (RuntimeException failed) {
						// A task reports its own failure; one throw must not stop the rest of the queue.
					}
				}
			});
		}
	}
}
