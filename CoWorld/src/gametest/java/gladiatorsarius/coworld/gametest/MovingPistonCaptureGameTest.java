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
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A piston that is moving when the capture runs, with the transient state vanilla does not save.
 *
 * <p>adapter.md captures {@code progress}, {@code progressO}, {@code lastTicked} and {@code deathTicks} from
 * {@code PistonMovingBlockEntity}, because the moving state is not fully saved. Powering a real piston and hoping to
 * catch it mid-move depends on block-event timing, so the fixture builds the moving block entity the same way the
 * game does and captures it in the same tail, which is exactly the state the adapter has to read.
 */
public final class MovingPistonCaptureGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final List<String> OVERLAY = List.of("progress", "progress_o", "last_ticked", "death_ticks");

	@GameTest
	public void aMovingPistonCarriesItsTransientState(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(6, 3, 6));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
				// A moving piston is a block entity the game creates for the ticks a move takes; nothing about the
				// capture depends on how it got there, and building it here keeps the state present at this tail.
				level.setBlock(target, Blocks.MOVING_PISTON.defaultBlockState(), 3);
				level.setBlockEntity(new PistonMovingBlockEntity(target, Blocks.MOVING_PISTON.defaultBlockState(),
					Blocks.STONE.defaultBlockState(), Direction.EAST, true, true));
				byte[] bytes = capture(level, position);
				var root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
				result.set(problem(root, target));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "moving piston: " + result.get());
			helper.succeed();
		});
	}

	private static String problem(CompoundTag root, BlockPos target) {
		for (Tag tag : root.getList("block_entities").orElseThrow()) {
			var entry = (CompoundTag) tag;
			if (entry.getInt("x").orElse(Integer.MIN_VALUE) != target.getX()
				|| entry.getInt("y").orElse(Integer.MIN_VALUE) != target.getY()
				|| entry.getInt("z").orElse(Integer.MIN_VALUE) != target.getZ()) {
				continue;
			}
			var data = entry.getCompound("data").orElseThrow();
			if (!"minecraft:piston".equals(data.getString("id").orElse(""))) {
				return "the block entity at the moving piston is " + data.getString("id").orElse("<none>");
			}
			for (String key : OVERLAY) {
				if (!data.contains(key)) return "the captured moving piston carries no " + key;
			}
			return "ok";
		}
		return "no block entity entry at the moving piston position " + target;
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
	}
}
