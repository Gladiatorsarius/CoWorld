package gladiatorsarius.coworld.gametest;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.gametest.support.HeldChunk;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A hand-back member really lands on the real server: a chunk is captured at a completed tick, a block is changed
 * after the capture, and the captured state is installed back over it through {@link HandBackMemberInstall}.
 *
 * <p>Only a real level can prove this. The capture and the install both refuse while the level is handling a tick, the
 * install verifies by recapturing the chunk, and the light it queues is published by the engine on its own worker, so
 * every step runs inside the end-of-tick event and a pending verification is retried at a later tail.
 *
 * <p>The chunk under test is taken from {@link HeldChunk}, which docs/testing.md asks of every fixture that installs
 * into a chunk: the gametest area lays its plots out in one grid that is not chunk aligned, so every chunk inside it
 * holds parts of up to four plots and a neighbouring plot's writes land in the chunk an install owns. That is what
 * failed this fixture once on CI: the install reported the member installed, and the block it had just written read as
 * the value the fixture itself had put there, because the read and the install were in a chunk another plot writes.
 * The hold also waits for the chunk's own scheduled work to have run, so a tick pending at the capture cannot fire
 * after the install and be blamed on it.
 *
 * <p>The publish time is not fixed, so the test waits for the verdict with {@code succeedWhen} instead of counting
 * ticks, and its bound is the production verdict bound rather than the framework's default of 20 ticks, which a loaded
 * runner can exhaust.
 */
public final class HandBackInstallGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/**
	 * How long the test may take: the hold's load budget (120) and settle budget (60), then the production verdict
	 * bound, which is 100 tails, so the verdict keeps its margin and the deadline stays inside the hold's own ticket
	 * timeout of 400 ticks.
	 */
	private static final int VERDICT_TICKS = 320;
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
		var held = HeldChunk.of(helper);
		var captured = new AtomicReference<HandBackSnapshotAssembly.Assembled>();
		// The installed state, read at the verdict tail rather than ticks later.
		var atVerdict = new AtomicReference<BlockState>();
		var before = new AtomicReference<BlockState>();
		var result = new AtomicReference<HandBackMemberInstall.Result>();
		var written = new AtomicReference<Boolean>();
		var problem = new AtomicReference<String>();
		var target = new AtomicReference<BlockPos>();
		var tails = new AtomicInteger();
		var probe = TickProbe.open(VERDICT_TICKS - 20, server -> {
			if (problem.get() != null) return true;
			try {
				var level = helper.getLevel();
				// The hold's prologue, once per tail and before anything else this tail does.
				var ready = held.at(level);
				if (ready.problem() != null) {
					problem.set(ready.problem());
					return true;
				}
				if (ready.chunk() == null) return false;
				var chunkPos = ready.chunk().getPos();
				var dimension = level.dimension().identifier();
				var chunk = new ChunkHashComparer.ChunkKey(dimension, chunkPos);
				var at = new BlockPos(chunkPos.getMinBlockX() + 3, held.ground(3, 3) + 1, chunkPos.getMinBlockZ() + 3);
				target.set(at);
				if (captured.get() == null) {
					var bytes = new ServerChunkCaptures(
						d -> server.getLevel(ResourceKey.create(Registries.DIMENSION, d)),
						new ServerChunkEntities(), new ServerChunkRandoms(ignored -> seed()), LIMITS)
						.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime(), 0L, 0L))
						.bytes().orElse(null);
					// A column whose light the engine has not published declines the capture: this tick stages
					// nothing and the next one asks again, rather than failing the fixture over a busy engine.
					if (bytes == null) return false;
					// The chunk's own scheduled work has to have run before the capture: the install restores those
					// rows, so a tick pending here fires after it and the verdict would blame a correct install.
					var settle = held.settle(bytes, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return false;
					}
					before.set(level.getBlockState(at));
					captured.set(new HandBackSnapshotAssembly.Assembled(1L, dimension, chunkPos, level.getGameTime(),
						0L, 0L, bytes));
					// A write the install has to undo, so the test proves a real write and not a no-op.
					level.setBlock(at, before.get().isAir()
						? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
					return false;
				}
				// One clear tail between the fixture's own write and the install, so the level has applied it.
				if (tails.incrementAndGet() < 2) return false;
				var state = captured.get();
				var entities = new ServerChunkEntities().entities(level, chunkPos);
				if (written.get() == null) {
					var installed = HandBackMemberInstall.install(level, state, LIMITS, entities);
					result.set(installed);
					written.set(Boolean.TRUE);
					// The install's own tail is already the verdict when it does not defer.
					if (installed.installed()) atVerdict.set(level.getBlockState(at));
					// Nothing is left to tick for once the verdict is in, so the probe ends on the tail that held it.
					return installed.installed();
				}
				var verdict = result.get();
				if (verdict != null && verdict.pending()) {
					verdict = HandBackMemberInstall.verify(level, state, LIMITS, entities);
					result.set(verdict);
					// What the install produced, read at the tail that produced the verdict: the level keeps ticking
					// after it, so a later read says what the world did next, not what was installed.
					if (verdict.installed()) atVerdict.set(level.getBlockState(at));
				}
				// The verdict is in, installed or refused: the assertions report which, on the tail it was reached.
				return verdict != null && !verdict.pending();
			} catch (Throwable thrown) {
				problem.set(thrown.getClass().getName() + ": " + thrown.getMessage());
			}
			return true;
		});

		// The light worker's publish time is not fixed, so the test waits for the verdict rather than counting ticks.
		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var outcome = result.get();
			helper.assertTrue(outcome != null, "the install never ran: held chunk " + held.position());
			helper.assertTrue(outcome.installed(), "the member did not install: " + outcome.outcome() + " "
				+ outcome.reason());
			// Checked at the verdict tail, where the install was true. A read here is a read of a chunk the level has
			// kept ticking, which is what made this assertion flaky before the fixture took a held chunk.
			helper.assertTrue(atVerdict.get() != null, "the verdict never recorded the installed block at "
				+ target.get());
			helper.assertTrue(atVerdict.get() == before.get(), "the chunk did not hold the installed state at the"
				+ " changed block at the verdict tail: " + atVerdict.get() + " instead of " + before.get()
				+ " at " + target.get());
		});
	}
}
