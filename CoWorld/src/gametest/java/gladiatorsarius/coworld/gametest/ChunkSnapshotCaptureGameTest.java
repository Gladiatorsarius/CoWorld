package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.gametest.support.SnapshotTails;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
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
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/**
	 * The window a case waits in for a tail its captures are readable at. A quiet tail is what the case needs and the
	 * batch decides how often one comes, so the window is the case's own rather than the framework's default.
	 */
	private static final int WINDOW_TICKS = 200;

	private static RngCapture.PartitionState seed(long value) {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", value);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return RngCapture.PartitionState.read(draws);
	}

	@GameTest(maxTicks = WINDOW_TICKS)
	public void twoCapturesAtTheSameTickAreIdentical(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunkPos = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var result = new AtomicReference<String>("no quiet tail was reached");
		// A capture may decline for a reason that has nothing to do with this test: the neighbor-update queue is
		// level-global, the light engine publishes on its own thread, and every case in a batch shares the level. So the
		// step opens at a tail those two guards are clear at (SnapshotTails), and a capture that still declines there -
		// a chunk the level is done with, a boundary that no longer matches - is one it answers by asking again, the way
		// a live sender does, and names if it never finds a tail where both are readable.
		var probe = SnapshotTails.open(helper.getLevel(), WINDOW_TICKS, level -> {
			try {
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos);
				var randoms = new ServerChunkRandoms(ignored -> seed(9L));
				var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
				var boundary = new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L);
				var first = captures.capture(chunk, boundary);
				if (first.bytes().isEmpty()) {
					result.set("the first capture declined at tick " + boundary.completedTick());
					return false;
				}
				var second = captures.capture(chunk, boundary);
				if (second.bytes().isEmpty()) {
					result.set("the second capture declined at tick " + boundary.completedTick());
					return false;
				}
				result.set(java.util.Arrays.equals(first.bytes().orElseThrow(), second.bytes().orElseThrow())
					? "same" : "different");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("same".equals(result.get()),
				"capture was not repeatable: " + result.get());
		});
	}

	@GameTest(maxTicks = WINDOW_TICKS)
	public void anUnloadedChunkIsNotCaptured(GameTestHelper helper) {
		var result = new AtomicReference<String>("no quiet tail was reached");
		var probe = SnapshotTails.open(helper.getLevel(), WINDOW_TICKS, level -> {
			try {
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), new ChunkPos(9_000, 9_000));
				var randoms = new ServerChunkRandoms(ignored -> seed(9L));
				var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
				result.set(captures.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L))
					.bytes().isEmpty() ? "empty" : "captured");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("empty".equals(result.get()),
				"an unloaded chunk was captured: " + result.get());
		});
	}
}
