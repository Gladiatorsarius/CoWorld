package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import gladiatorsarius.coworld.gametest.support.SnapshotTails;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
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
 * <p>Both cases open their step through {@link SnapshotTails}, because the capture is a read the level can refuse: it
 * refuses while the level is handling a tick, it refuses a tick other than the completed one it is given, and it
 * declines - an empty answer rather than a throw - at a tail where the light engine is publishing. One attempt is not
 * a verdict, so a case that read the first tail it saw failed on a busy runner rather than on the capture.
 */
public final class SnapshotRealSeedGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);

	/** How long a case may take: the retries a busy batch asks for, with room for the chunk to load on the first one. */
	private static final int VERDICT_TICKS = 60;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theProductionSeedProviderCapturesTheFinishedTick(GameTestHelper helper) {
		var result = new AtomicReference<String>("not run");
		var probe = SnapshotTails.open(helper.getLevel(), VERDICT_TICKS - 20, level -> {
			try {
				var captured = capture(helper, level, 0L);
				if (captured.bytes().isEmpty()) {
					// A capture that read nothing is a tail this case cannot read, not a capture that found nothing:
					// the next quiet tail asks again.
					result.set("declined " + (captured.spent() ? "after reading the sections" : "before reading")
						+ " at tick " + level.getGameTime() + ": " + GameTestCapture.whyDeclined(captured));
					return false;
				}
				result.set("captured " + captured.bytes().get().length);
				return true;
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
				return true;
			}
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(result.get().startsWith("captured "),
				"the production seed provider must let the capture finish at a completed tick, got " + result.get());
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aCaptureOutsideTheFinishedTickIsRefused(GameTestHelper helper) {
		var result = new AtomicReference<String>("not run");
		var probe = SnapshotTails.open(helper.getLevel(), VERDICT_TICKS - 20, level -> {
			try {
				var captured = capture(helper, level, -1L);
				if (captured.bytes().isEmpty()) {
					// The capture declined before it reached its own boundary check, so this tail says nothing about
					// the refusal the case is about: ask again at the next quiet one.
					result.set("declined at tick " + level.getGameTime() + ": "
						+ GameTestCapture.whyDeclined(captured));
					return false;
				}
				result.set("captured");
				return true;
			} catch (IllegalStateException refused) {
				result.set("refused");
				return true;
			} catch (RuntimeException other) {
				result.set("other: " + other);
				return true;
			}
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("refused".equals(result.get()),
				"a snapshot may only be taken at the completed tick it names, got " + result.get());
		});
	}

	/**
	 * One capture of the test structure's own chunk, against the boundary this case names: the completed tick, or one
	 * before it for the case that asks for the refusal. A capture that read nothing comes back with no bytes.
	 */
	private static ChunkSnapshotSender.Captures.Captured capture(GameTestHelper helper, ServerLevel level,
			long boundaryOffset) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunkPos = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		level.getChunk(chunkPos.x(), chunkPos.z());
		var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos);
		var randoms = new ServerChunkRandoms(new ServerChunkSeeds(level.getRandom()));
		var captures = new ServerChunkCaptures(dimension -> level, (at, pos) -> List.of(), randoms, LIMITS);
		return captures.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime() + boundaryOffset, 1L, 0L));
	}
}
