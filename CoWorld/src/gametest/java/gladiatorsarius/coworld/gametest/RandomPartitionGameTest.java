package gladiatorsarius.coworld.gametest;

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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The {@code random} root of a captured chunk, filled from the partition the production seed provider creates.
 *
 * <p>adapter.md fixes the model: one partition per chunk keyed by dimension and chunk coordinates, created once from a
 * server-provided seed and then evolving, and a snapshot carries it in the {@code random} root. This runs that whole
 * path on a live server, which a unit test cannot: the seed provider draws from a real random source, the capture
 * refuses while the level is handling a tick, and the restore has to produce the same continuation.
 */
public final class RandomPartitionGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	/** How many draws the restored stream has to repeat, per the continuation check in adapter.md. */
	private static final int DRAWS = 8;

	@GameTest
	public void theRandomRootCarriesTheServerSeededPartition(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
				var key = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position);
				var state = new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL)).seedFor(key);
				if (state.draws().seed() < 0 || state.draws().seed() >= (1L << 48)) {
					result.set("the server seed provider handed out " + state.draws().seed()
						+ ", which no legacy random state can hold");
					return;
				}
				var partitions = new RngCapture.Partitions();
				partitions.install(position, state);
				var live = partitions.drawsAt(target);
				byte[] bytes = ChunkSnapshotCapture.captureAtTickTail(level,
					level.getChunk(position.x(), position.z()), level.getGameTime(), List.of(), partitions);
				var root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
				var captured = RngCapture.PartitionState.read(root.getCompound("random").orElseThrow());
				if (captured.draws().seed() != state.draws().seed()) {
					result.set("the root carries seed " + captured.draws().seed() + " instead of "
						+ state.draws().seed());
					return;
				}
				if (captured.positionState() != state.positionState()) {
					result.set("the root carries position state " + captured.positionState() + " instead of "
						+ state.positionState());
					return;
				}
				var restoredPartitions = new RngCapture.Partitions();
				restoredPartitions.install(position, captured);
				var restored = restoredPartitions.drawsAt(target);
				for (int draw = 0; draw < DRAWS; draw++) {
					int fromLive = live.nextInt();
					int fromRestored = restored.nextInt();
					if (fromLive != fromRestored) {
						result.set("draw " + draw + " came back " + fromRestored + " instead of " + fromLive);
						return;
					}
				}
				result.set("ok");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "random partition: " + result.get());
			helper.succeed();
		});
	}
}
