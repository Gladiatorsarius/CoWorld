package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.ExtraCapture;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The shared sub-tick counter: captured per transfer unit, restored as {@code max(current, captured)}.
 *
 * <p>adapter.md makes the counter level-global, so every chunk in one unit has to carry the same value, and the
 * destination may only move forward: a restored order that reached below a live one would let newly created
 * {@code subTickOrder} values collide with restored ones. The counter has no public getter, so the test reads it back
 * through a second capture, which is what a real destination does.
 */
public final class SubTickCountRestoreGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final long RAISE = 1_000L;

	@GameTest
	public void aCapturedSubTickCountRaisesTheDestinationCounter(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
				long captured = subTickCount(level, position);
				var unit = new CompoundTag();
				unit.putLong("sub_tick_count", captured + RAISE);
				ExtraCapture.restoreSubTickCount(level, List.of(unit));
				long after = subTickCount(level, position);
				result.set(after >= captured + RAISE ? "ok" : "the counter stayed at " + after + " instead of "
					+ (captured + RAISE));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "sub tick count: " + result.get());
			helper.succeed();
		});
	}

	@GameTest
	public void aUnitWhoseChunksDisagreeIsRefused(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
				long captured = subTickCount(level, position);
				var first = new CompoundTag();
				first.putLong("sub_tick_count", captured + 1);
				var second = new CompoundTag();
				second.putLong("sub_tick_count", captured + 2);
				try {
					ExtraCapture.restoreSubTickCount(level, List.of(first, second));
					result.set("a unit whose chunks disagree was accepted");
				} catch (IllegalArgumentException refused) {
					result.set("refused");
				}
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("refused".equals(result.get()), "inconsistent unit: " + result.get());
			helper.succeed();
		});
	}

	@GameTest
	public void anExhaustedCounterIsRefused(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var exhausted = new CompoundTag();
				exhausted.putLong("sub_tick_count", Long.MAX_VALUE);
				try {
					ExtraCapture.restoreSubTickCount(helper.getLevel(), List.of(exhausted));
					result.set("an exhausted counter was accepted");
				} catch (IllegalArgumentException refused) {
					result.set("refused");
				}
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("refused".equals(result.get()), "exhausted counter: " + result.get());
			helper.succeed();
		});
	}

	private static long subTickCount(ServerLevel level, ChunkPos position) {
		byte[] bytes = capture(level, position);
		var root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
		return root.getCompound("extra").orElseThrow().getLong("sub_tick_count").orElse(Long.MIN_VALUE);
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
	}
}
