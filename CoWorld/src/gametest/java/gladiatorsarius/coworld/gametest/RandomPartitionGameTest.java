package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

/**
 * The {@code random} root of a captured chunk, filled from the partition the production seed provider creates.
 *
 * <p>adapter.md fixes the model: one partition per chunk keyed by dimension and chunk coordinates, created once from a
 * server-provided seed and then evolving, and a snapshot carries it in the {@code random} root. This runs that whole
 * path on a live server, which a unit test cannot: the seed provider draws from a real random source, the capture
 * refuses while the level is handling a tick, and the restore has to produce the same continuation.
 */
public final class RandomPartitionGameTest {
	/** How many draws the restored stream has to repeat, per the continuation check in adapter.md. */
	private static final int DRAWS = 8;

	@GameTest
	public void theRandomRootCarriesTheServerSeededPartition(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		GameTestCapture.onceAtServerTail(helper, "random partition", level -> {
			var position = GameTestCapture.chunkOf(target);
			var key = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position);
			var state = new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL)).seedFor(key);
			if (state.draws().seed() < 0 || state.draws().seed() >= (1L << 48)) {
				return "the server seed provider handed out " + state.draws().seed()
					+ ", which no legacy random state can hold";
			}
			var partitions = new RngCapture.Partitions();
			partitions.install(position, state);
			var live = partitions.drawsAt(target);
			var root = GameTestCapture.rootAt(level, position);
			var captured = RngCapture.PartitionState.read(root.getCompound("random").orElseThrow());
			if (captured.draws().seed() != state.draws().seed()) {
				return "the root carries seed " + captured.draws().seed() + " instead of " + state.draws().seed();
			}
			if (captured.positionState() != state.positionState()) {
				return "the root carries position state " + captured.positionState() + " instead of "
					+ state.positionState();
			}
			var restoredPartitions = new RngCapture.Partitions();
			restoredPartitions.install(position, captured);
			var restored = restoredPartitions.drawsAt(target);
			for (int draw = 0; draw < DRAWS; draw++) {
				int fromLive = live.nextInt();
				int fromRestored = restored.nextInt();
				if (fromLive != fromRestored) {
					return "draw " + draw + " came back " + fromRestored + " instead of " + fromLive;
				}
			}
			return "ok";
		});
	}
}
