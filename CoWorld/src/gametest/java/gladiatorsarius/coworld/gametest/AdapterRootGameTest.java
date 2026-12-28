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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A format-1 root captured from a live chunk at the completed tick tail, checked by the adapter's own envelope
 * validation.
 *
 * <p>The capture reads a loaded chunk and refuses while the level is handling a tick, so the work runs inside the
 * end-of-tick event. The random partition comes from the production seed provider: a test that invents its own seed
 * cannot fail the way a real server does, which is exactly how a seed outside the legacy range survived in game.
 */
public final class AdapterRootGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final List<String> ROOT_LISTS =
		List.of("blocks", "block_entities", "entities", "block_ticks", "fluid_ticks");

	@GameTest
	public void aCapturedRootPassesTheAdapterEnvelopeCheck(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
				byte[] bytes = capture(level, position, List.of());
				// decodeRoot runs the envelope check: the identity fields, every root list, the empty redstone and
				// mod_data compounds, the extra metadata envelope and the random state.
				CompoundTag root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(),
					position);
				result.set(problem(root));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "adapter root: " + result.get());
			helper.succeed();
		});
	}

	private static String problem(CompoundTag root) {
		for (String section : ROOT_LISTS) {
			if (root.getList(section).isEmpty()) return "the root has no " + section + " list";
		}
		if (root.getCompound("random").isEmpty()) return "the root has no random compound";
		if (!root.getCompound("redstone").orElseThrow().isEmpty()) return "the redstone root is not empty";
		if (!root.getCompound("mod_data").orElseThrow().isEmpty()) return "the mod_data root is not empty";
		return "ok";
	}

	private static byte[] capture(ServerLevel level, ChunkPos position, List<? extends Entity> entities) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), entities, partitions);
	}
}
