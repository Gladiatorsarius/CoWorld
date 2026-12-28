package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The server's own snapshot capture with the production seed provider, at a finished tick.
 *
 * <p>docs/handover.md makes a snapshot the complete state after a finished tick N, and adapter.md creates a chunk's
 * random partition once from a server-provided seed. The other capture game tests hand the capture a fixed seed,
 * which proves the capture path but not the provider the server really uses: a provider that draws a full-width long
 * makes every capture throw on the 48-bit legacy guard, and a test that substitutes it cannot see that. This one
 * passes {@link ServerChunkSeeds}, the production provider, so the seed path the server takes is the one under test.
 *
 * <p>Both cases run inside the end-of-tick event: the capture refuses while the level is handling a tick, and it
 * refuses a tick other than the completed one it is given.
 */
public final class SnapshotRealSeedGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);

	@GameTest
	public void theProductionSeedProviderCapturesTheFinishedTick(GameTestHelper helper) {
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var position = helper.absolutePos(new BlockPos(0, 1, 0));
				var chunkPos = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
				level.getChunk(chunkPos.x(), chunkPos.z());
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos);
				var randoms = new ServerChunkRandoms(new ServerChunkSeeds(level.getRandom()));
				var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
				var boundary = new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L);
				var captured = captures.capture(chunk, boundary);
				result.set(captured.isPresent() && captured.get().length > 0
					? "captured " + captured.get().length : "empty");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue(result.get() != null && result.get().startsWith("captured "),
				"the production seed provider must let the capture finish at a completed tick, got " + result.get());
			helper.succeed();
		});
	}

	@GameTest
	public void aCaptureOutsideTheFinishedTickIsRefused(GameTestHelper helper) {
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			var level = helper.getLevel();
			var position = helper.absolutePos(new BlockPos(0, 1, 0));
			var chunkPos = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
			level.getChunk(chunkPos.x(), chunkPos.z());
			var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos);
			var randoms = new ServerChunkRandoms(new ServerChunkSeeds(level.getRandom()));
			var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
			try {
				captures.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime() - 1, 1L, 0L));
				result.set("captured");
			} catch (IllegalStateException refused) {
				result.set("refused");
			} catch (RuntimeException other) {
				result.set("other: " + other);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("refused".equals(result.get()),
				"a snapshot may only be taken at the completed tick it names, got " + result.get());
			helper.succeed();
		});
	}
}
