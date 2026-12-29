package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The real server's own chunk capture, at a completed tick, against a live level.
 *
 * <p>A unit test cannot reach this: the capture reads a loaded chunk, and it refuses while the level is handling a tick,
 * so every case runs inside the end-of-tick event.
 */
public final class ChunkSnapshotCaptureGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);

	private static RngCapture.PartitionState seed(long value) {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", value);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return RngCapture.PartitionState.read(draws);
	}

	@GameTest
	public void twoCapturesAtTheSameTickAreIdentical(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunkPos = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos);
				var randoms = new ServerChunkRandoms(ignored -> seed(9L));
				var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
				var boundary = new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L);
				byte[] first = captures.capture(chunk, boundary).bytes().orElseThrow();
				byte[] second = captures.capture(chunk, boundary).bytes().orElseThrow();
				result.set(java.util.Arrays.equals(first, second) ? "same" : "different");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("same".equals(result.get()), "capture was not repeatable: " + result.get());
			helper.succeed();
		});
	}

	@GameTest
	public void anUnloadedChunkIsNotCaptured(GameTestHelper helper) {
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), new ChunkPos(9_000, 9_000));
				var randoms = new ServerChunkRandoms(ignored -> seed(9L));
				var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
				result.set(captures.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L))
					.bytes().isEmpty() ? "empty" : "captured");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("empty".equals(result.get()), "an unloaded chunk was captured: " + result.get());
			helper.succeed();
		});
	}
}
