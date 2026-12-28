package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import gladiatorsarius.coworld.server.sync.ServerChunkTracking;
import gladiatorsarius.coworld.server.sync.ServerChunkVersions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * What one tracked chunk costs per tick, measured against a live chunk.
 *
 * <p>The tracking path captures a chunk every tick it is tracked, which is the cost the docs accept for the proof path
 * and the number a performance claim has to be measured against. A unit test cannot reach it: the capture reads a
 * loaded chunk and refuses while the level is handling a tick.
 */
public final class ChunkTrackingCostGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final int SAMPLES = 20;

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
	public void oneTrackedChunkPerTickIsMeasured(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunkPos = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var measured = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (measured.get() != null) return;
			try {
				var level = helper.getLevel();
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos);
				var randoms = new ServerChunkRandoms(ignored -> seed(9L));
				var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
				var versions = new ServerChunkVersions();
				var tracking = new ServerChunkTracking(versions,
					(captured, tick) -> captures.capture(captured,
						new ChunkSnapshotSender.Boundary(tick, 0L, 0L)), 8);
				long tick = level.getGameTime();
				helper.assertTrue(tracking.track(chunk, java.util.UUID.randomUUID(), tick),
					"the tracked chunk could not be captured");
				long started = System.nanoTime();
				int advanced = 0;
				for (int sample = 1; sample <= SAMPLES; sample++) {
					if (tracking.tick(chunk, tick + sample) != ServerChunkTracking.Outcome.UNCHANGED) advanced++;
				}
				long elapsed = System.nanoTime() - started;
				long perCapture = elapsed / SAMPLES;
				measured.set(perCapture + "ns average, " + advanced + " non-unchanged of " + SAMPLES);
				helper.assertTrue(advanced == 0, "an unchanged chunk reported a change: " + measured.get());
			} catch (RuntimeException failed) {
				measured.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			var result = measured.get();
			helper.assertTrue(result != null && !result.startsWith("failed"), "the measurement did not run: " + result);
			gladiatorsarius.coworld.client.log.CoWorldLog.info(
				"[gametest] tracked chunk capture cost per tick: {}", result);
			helper.succeed();
		});
	}
}
