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
 * install verifies by recapturing the chunk, and the light it queues is published by the engine on its own thread, so
 * every step runs inside the end-of-tick event and a pending verification is retried at a later paused tail.
 */
public final class HandBackInstallGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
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

	@GameTest
	public void aHandBackMemberIsInstalledOnTheRealServer(GameTestHelper helper) {
		var level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var chunkPos = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var dimension = level.dimension().identifier();
		var chunk = new ChunkHashComparer.ChunkKey(dimension, chunkPos);
		var target = new BlockPos(chunkPos.getMinBlockX() + 2, origin.getY(), chunkPos.getMinBlockZ() + 2);
		var captured = new AtomicReference<HandBackSnapshotAssembly.Assembled>();
		var result = new AtomicReference<HandBackMemberInstall.Result>();
		var before = new AtomicReference<BlockState>();
		var step = new AtomicInteger();
		var failed = new AtomicReference<Throwable>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (failed.get() != null) return;
			try {
				switch (step.getAndIncrement()) {
					case 0 -> {
						var bytes = new ServerChunkCaptures(
							d -> server.getLevel(ResourceKey.create(Registries.DIMENSION, d)),
							new ServerChunkEntities(), new ServerChunkRandoms(ignored -> seed()), LIMITS)
							.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime(), 0L, 0L))
							.orElseThrow(() -> new IllegalStateException("the chunk was not captured"));
						before.set(level.getBlockState(target));
						captured.set(new HandBackSnapshotAssembly.Assembled(1L, dimension, chunkPos,
							level.getGameTime(), 0L, 0L, bytes));
						// A write the install has to undo, so the test proves a real write and not a no-op.
						level.setBlock(target, before.get().isAir()
							? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
					}
					case 1 -> {
						var state = captured.get();
						var entities = new ServerChunkEntities().entities(level, chunkPos);
						var installed = HandBackMemberInstall.install(level, state, LIMITS, entities);
						result.set(installed.pending()
							? HandBackMemberInstall.verify(level, state, LIMITS,
								new ServerChunkEntities().entities(level, chunkPos))
							: installed);
					}
					default -> { }
				}
			} catch (Throwable thrown) {
				failed.set(thrown);
			}
		});

		helper.runAfterDelay(8, () -> {
			helper.assertTrue(failed.get() == null, "the hand-back install failed: " + failed.get());
			helper.assertTrue(captured.get() != null, "the chunk was never captured");
			var outcome = result.get();
			helper.assertTrue(outcome != null && outcome.installed(),
				"the member did not install: " + (outcome == null ? "no attempt" : outcome.outcome() + " " + outcome.reason()));
			helper.assertTrue(level.getBlockState(target) == before.get(),
				"the chunk does not hold the installed state at the changed block");
			helper.succeed();
		});
	}
}
