package gladiatorsarius.coworld.gametest;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.server.handover.HandBackMemberInstall;
import gladiatorsarius.coworld.server.handover.HandBackSnapshotAssembly;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkEntities;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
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
		// The installed state, read at the tail that wrote it. The install proves the chunk's content there, before it
		// queues the light; the verdict that follows is the light's alone, and the level keeps ticking between the two,
		// so a block read at the verdict tail says what the chunk did next, not what the install produced.
		var atInstall = new AtomicReference<BlockState>();
		// Kept for the failure message: if the two tails disagree, this says what the chunk did after the install.
		var atVerdict = new AtomicReference<BlockState>();
		var before = new AtomicReference<BlockState>();
		var result = new AtomicReference<HandBackMemberInstall.Result>();
		var written = new AtomicReference<Boolean>();
		var problem = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (problem.get() != null || (result.get() != null && result.get().installed())) return;
			try {
				var tick = step.getAndIncrement();
				if (captured.get() == null) {
					var bytes = new ServerChunkCaptures(
						d -> server.getLevel(ResourceKey.create(Registries.DIMENSION, d)),
						new ServerChunkEntities(), new ServerChunkRandoms(ignored -> seed()), LIMITS)
						.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime(), 0L, 0L))
						.orElseThrow(() -> new IllegalStateException("the chunk was not captured"));
					before.set(level.getBlockState(target));
					captured.set(new HandBackSnapshotAssembly.Assembled(1L, dimension, chunkPos, level.getGameTime(),
						0L, 0L, bytes));
					// A write the install has to undo, so the test proves a real write and not a no-op.
					level.setBlock(target, before.get().isAir()
						? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
					return;
				}
				if (tick < 2) return;
				var state = captured.get();
				if (written.get() == null) {
					var installed = HandBackMemberInstall.install(level, state, LIMITS,
						new ServerChunkEntities().entities(level, chunkPos));
					result.set(installed);
					written.set(Boolean.TRUE);
					// Written and compared at this tail: whatever the verdict says later, this is the state the install
					// produced, and the only tail at which the chunk is still the snapshot's.
					if (installed.installed() || installed.pending()) atInstall.set(level.getBlockState(target));
					return;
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
		});

		// The light worker's publish time is not fixed, so the test waits for the verdict rather than counting ticks.
		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var outcome = result.get();
			helper.assertTrue(outcome != null, "the install never ran");
			helper.assertTrue(outcome.installed(), "the member did not install: " + outcome.outcome() + " "
				+ outcome.reason());
			// The install's content proof is the comparison it takes at the tail that wrote the chunk; the verdict only
			// adds the light the engine published afterwards. So the block is read there, where the install is the only
			// thing that has touched it, and the verdict tail's reading rides along in the message.
			helper.assertTrue(atInstall.get() != null, "the install tail never recorded the installed block");
			helper.assertTrue(atInstall.get() == before.get(), "the chunk did not hold the installed state at the"
				+ " changed block at the install tail: " + atInstall.get() + " instead of " + before.get()
				+ " (the verdict tail held " + atVerdict.get() + ")");
		});
	}
}
