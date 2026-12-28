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
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The boundary block-event queue as a live server holds it, in insertion order.
 *
 * <p>adapter.md captures {@code extra.block_events} from {@code ServerLevel.blockEvents}, an insertion-ordered set, and
 * only events whose position is in the transfer unit. The queue only exists on a server level, and events raised at
 * the end of a tick are still pending for the next one, so the fixture adds them inside the end-of-tick event and the
 * capture reads the same tail.
 */
public final class BlockEventBoundaryGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);

	@GameTest
	public void blockEventsAreCapturedInInsertionOrder(GameTestHelper helper) {
		var first = helper.absolutePos(new BlockPos(2, 1, 2));
		var second = helper.absolutePos(new BlockPos(3, 1, 2));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = new ChunkPos(first.getX() >> 4, first.getZ() >> 4);
				level.blockEvent(first, Blocks.STONE, 7, 9);
				level.blockEvent(second, Blocks.STONE, 1, 2);
				byte[] bytes = capture(level, position);
				var root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
				result.set(problem(root.getCompound("extra").orElseThrow().getList("block_events")
					.orElseThrow(), first, second));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "block events: " + result.get());
			helper.succeed();
		});
	}

	private static String problem(net.minecraft.nbt.ListTag events, BlockPos first, BlockPos second) {
		var atFirst = new java.util.ArrayList<int[]>();
		var order = new java.util.ArrayList<String>();
		for (Tag tag : events) {
			var entry = (CompoundTag) tag;
			var pos = new BlockPos(entry.getInt("x").orElse(Integer.MIN_VALUE),
				entry.getInt("y").orElse(Integer.MIN_VALUE), entry.getInt("z").orElse(Integer.MIN_VALUE));
			if (!pos.equals(first) && !pos.equals(second)) continue;
			if (!"minecraft:stone".equals(entry.getString("block").orElse(""))) {
				return "an event at " + pos + " names block " + entry.getString("block").orElse("<none>");
			}
			order.add(pos.equals(first) ? "first" : "second");
			atFirst.add(new int[]{entry.getInt("param_a").orElse(Integer.MIN_VALUE),
				entry.getInt("param_b").orElse(Integer.MIN_VALUE)});
		}
		if (order.size() != 2) return "the capture carries " + order.size() + " of the 2 raised events";
		if (!order.equals(List.of("first", "second"))) return "the events were captured in the order " + order;
		if (atFirst.get(0)[0] != 7 || atFirst.get(0)[1] != 9) {
			return "the first event carries params " + atFirst.get(0)[0] + "," + atFirst.get(0)[1];
		}
		if (atFirst.get(1)[0] != 1 || atFirst.get(1)[1] != 2) {
			return "the second event carries params " + atFirst.get(1)[0] + "," + atFirst.get(1)[1];
		}
		return "ok";
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
	}
}
