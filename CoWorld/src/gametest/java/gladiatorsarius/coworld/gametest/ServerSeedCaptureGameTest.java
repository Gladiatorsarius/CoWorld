package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The capture path with the seed draw the running server really uses.
 *
 * <p>Every other capture game test hands {@link ServerChunkRandoms} a fixed seed provider, so none of them exercises
 * {@link ServerChunkSeeds}, which is what {@code CoWorldServer} builds at start from a fresh {@code RandomSource}. A
 * seed outside the legacy range makes {@code RngCapture} refuse the partition, and an injected seed can never show
 * that. This builds the same three objects the server builds, with the real draw, and captures a chunk of the live
 * level at a completed tick.
 */
public final class ServerSeedCaptureGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(SnapshotPackets.SNAPSHOT_LIMIT, 32, 4_000_000);

	@GameTest
	public void theServersOwnSeedDrawCapturesALoadedChunk(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunkPos = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos);
				var randoms = new ServerChunkRandoms(new ServerChunkSeeds(RandomSource.create()));
				var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
				var boundary = new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L);
				byte[] payload = captures.capture(chunk, boundary).bytes().orElseThrow();
				CanonicalReader.decodeRoot(payload, LIMITS);
				result.set(payload.length > 0 ? "captured" : "empty payload");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("captured".equals(result.get()),
				"the server's own seed draw did not produce a readable chunk snapshot: " + result.get());
			helper.succeed();
		});
	}

	@GameTest
	public void twoCapturesThroughTheServersOwnSeedAgree(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunkPos = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var result = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null) return;
			try {
				var level = helper.getLevel();
				var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos);
				var randoms = new ServerChunkRandoms(new ServerChunkSeeds(RandomSource.create()));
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
			helper.assertTrue("same".equals(result.get()),
				"two captures of an unchanged chunk disagreed: " + result.get());
			helper.succeed();
		});
	}
}
