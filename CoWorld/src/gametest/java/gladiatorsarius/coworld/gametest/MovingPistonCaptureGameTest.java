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
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A piston that is moving when the capture runs, with the transient state vanilla does not save.
 *
 * <p>adapter.md captures {@code progress}, {@code progressO}, {@code lastTicked} and {@code deathTicks} from
 * {@code PistonMovingBlockEntity}, because the moving state is not fully saved. Only a real piston mid-extension has
 * those values, and the moving block entity exists for a couple of ticks, so the test powers a piston and captures at
 * each level tail until one capture catches it.
 */
public final class MovingPistonCaptureGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	/** How many tails the moving block entity may be caught in before the fixture is called broken. */
	private static final int TAILS = 12;
	private static final List<String> OVERLAY = List.of("progress", "progress_o", "last_ticked", "death_ticks");

	@GameTest(maxTicks = 60)
	public void aMovingPistonCarriesItsTransientState(GameTestHelper helper) {
		var base = helper.absolutePos(new BlockPos(6, 3, 6));
		var pushed = base.east();
		var power = base.west();
		var level = helper.getLevel();
		level.setBlockAndUpdate(base, Blocks.PISTON.defaultBlockState().setValue(DirectionalBlock.FACING,
			Direction.EAST));
		level.setBlockAndUpdate(pushed, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(power, Blocks.REDSTONE_BLOCK.defaultBlockState());

		var result = new AtomicReference<String>("not run");
		var tails = new int[1];
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			if (tails[0]++ > TAILS) {
				result.set("no moving piston appeared in " + TAILS + " tails");
				return;
			}
			try {
				var position = new ChunkPos(base.getX() >> 4, base.getZ() >> 4);
				byte[] bytes = capture(level, position);
				var root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
				String found = problem(root);
				if (found != null) result.set(found);
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(TAILS + 4, () -> {
			helper.assertTrue("ok".equals(result.get()), "moving piston: " + result.get());
			helper.succeed();
		});
	}

	/** Null while the piston has not been caught moving yet, or the reason a caught one is wrong. */
	private static String problem(CompoundTag root) {
		for (Tag tag : root.getList("block_entities").orElseThrow()) {
			var entry = (CompoundTag) tag;
			var data = entry.getCompound("data").orElseThrow();
			if (!"minecraft:piston".equals(data.getString("id").orElse(""))) continue;
			for (String key : OVERLAY) {
				if (!data.contains(key)) return "the captured moving piston carries no " + key;
			}
			return "ok";
		}
		return null;
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
	}
}
