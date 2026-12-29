package gladiatorsarius.coworld.gametest;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.gametest.support.TickProbe;
import gladiatorsarius.coworld.server.handover.HandBackMemberInstall;
import gladiatorsarius.coworld.server.handover.HandBackSnapshotAssembly;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkEntities;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A hand-back member really lands on the real server: a chunk is captured at a completed tick, a block is changed
 * after the capture, and the captured state is installed back over it through {@link HandBackMemberInstall}.
 *
 * <p>Only a real level can prove this. The capture and the install both refuse while the level is handling a tick, the
 * install verifies by recapturing the chunk, and the light it queues is published by the engine on its own worker, so
 * every step runs inside the end-of-tick event and a pending verification is retried at a later tail. The publish time
 * is not fixed, so the test waits for the verdict with {@code succeedWhen} instead of counting ticks, and its bound is
 * the production verdict bound rather than the framework's default of 20 ticks, which a loaded runner can exhaust.
 */
public final class HandBackInstallGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/** Twice the production verdict bound, so a slow light publish cannot fail the test on a loaded runner. */
	private static final int VERDICT_TICKS = 200;
	/** One fixed seed, so the captured random state is comparable with the one the install writes back. */
	private static final long SEED = 4711L;

	private static RngCapture.PartitionState seed() {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", SEED);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return RngCapture.PartitionState.read(draws);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aHandBackMemberIsInstalledOnTheRealServer(GameTestHelper helper) {
		var level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var chunkPos = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var dimension = level.dimension().identifier();
		var chunk = new ChunkHashComparer.ChunkKey(dimension, chunkPos);
		var target = new BlockPos(chunkPos.getMinBlockX() + 2, origin.getY(), chunkPos.getMinBlockZ() + 2);
		var captured = new AtomicReference<HandBackSnapshotAssembly.Assembled>();
		// The installed state, read at the verdict tail rather than ticks later.
		var atVerdict = new AtomicReference<BlockState>();
		var before = new AtomicReference<BlockState>();
		var result = new AtomicReference<HandBackMemberInstall.Result>();
		var written = new AtomicReference<Boolean>();
		var problem = new AtomicReference<String>();
		var step = new AtomicInteger();
		var probe = TickProbe.open(VERDICT_TICKS, server -> {
			if (problem.get() != null || (result.get() != null && result.get().installed())) return true;
			try {
				var tick = step.getAndIncrement();
				if (captured.get() == null) {
					var bytes = new ServerChunkCaptures(
						d -> server.getLevel(ResourceKey.create(Registries.DIMENSION, d)),
						new ServerChunkEntities(), new ServerChunkRandoms(ignored -> seed()), LIMITS)
						.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime(), 0L, 0L))
						.bytes().orElse(null);
					// A column whose light the engine has not published declines the capture: this tick stages
					// nothing and the next one asks again, rather than failing the fixture over a busy engine.
					if (bytes == null) return false;
					before.set(level.getBlockState(target));
					captured.set(new HandBackSnapshotAssembly.Assembled(1L, dimension, chunkPos, level.getGameTime(),
						0L, 0L, bytes));
					// A write the install has to undo, so the test proves a real write and not a no-op.
					level.setBlock(target, before.get().isAir()
						? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
					return false;
				}
				if (tick < 2) return false;
				var state = captured.get();
				if (written.get() == null) {
					var installed = HandBackMemberInstall.install(level, state, LIMITS,
						new ServerChunkEntities().entities(level, chunkPos));
					result.set(installed);
					written.set(Boolean.TRUE);
					// The install's own tail is already the verdict when it does not defer.
					if (installed.installed()) atVerdict.set(level.getBlockState(target));
					return false;
				}
				if (result.get() != null && result.get().pending()) {
					var verdict = HandBackMemberInstall.verify(level, state, LIMITS,
						new ServerChunkEntities().entities(level, chunkPos));
					result.set(verdict);
					// What the install produced, read at the tail that produced the verdict: the level keeps ticking
					// after it, so a later read says what the world did next, not what was installed.
					if (verdict.installed()) atVerdict.set(level.getBlockState(target));
				}
			} catch (Throwable thrown) {
				problem.set(thrown.getClass().getName() + ": " + thrown.getMessage());
			}
			return false;
		});

		// The light worker's publish time is not fixed, so the test waits for the verdict rather than counting ticks.
		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var outcome = result.get();
			helper.assertTrue(outcome != null, "the install never ran");
			helper.assertTrue(outcome.installed(), "the member did not install: " + outcome.outcome() + " "
				+ outcome.reason());
			// Checked at the verdict tail, where the install was true. A read here is a read of a chunk the level has
			// kept ticking, which is what made this assertion flaky.
			helper.assertTrue(atVerdict.get() != null, "the verdict never recorded the installed block");
			helper.assertTrue(atVerdict.get() == before.get(), "the chunk did not hold the installed state at the"
				+ " changed block at the verdict tail: " + atVerdict.get() + " instead of " + before.get());
		});
	}
}
