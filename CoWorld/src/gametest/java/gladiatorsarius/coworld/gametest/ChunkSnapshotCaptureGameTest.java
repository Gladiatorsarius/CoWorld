package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.gametest.support.TickProbe;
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
		var result = new AtomicReference<String>("no tail was tried");
		// A capture may decline for a reason that has nothing to do with this test: the neighbor-update queue is
		// level-global, and the light engine publishes on its own thread, so one arbitrary tail can be one this capture
		// refuses - the same refusal a live sender answers by asking again on a later tick. Taking the first tail as
		// the verdict made that a flake ("No value present on tick 22"): the step now keeps its two captures for a
		// tail where both are readable, and says how many tails declined if it never finds one.
		var probe = TickProbe.open(80, server -> {
			try {
				var level = helper.getLevel();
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

	@GameTest
	public void anUnloadedChunkIsNotCaptured(GameTestHelper helper) {
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(server -> {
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
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("empty".equals(result.get()),
				"an unloaded chunk was captured: " + result.get());
		});
	}
}
