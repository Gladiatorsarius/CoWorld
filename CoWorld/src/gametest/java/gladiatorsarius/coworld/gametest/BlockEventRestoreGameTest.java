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

/**
 * A captured block event comes back: the snapshot carries the level's ordered block event queue for the chunk, and an
 * install that dropped it would leave a chunk that is not the state it was captured in.
 *
 * <p>The queue empties itself: an event queued at the capture tick fires on the next tick, so by the time the install
 * runs the destination has no such event. Only the restore can put it back, and the install's own verification compares
 * {@code extra.block_events}, so the verdict is the proof. It needs a real level at a paused tick tail.
 */
public final class BlockEventRestoreGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	/** Twice the production verdict bound, so a slow light publish cannot fail the test on a loaded runner. */
	private static final int VERDICT_TICKS = 200;

	private static RngCapture.PartitionState seed() {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", 4711L);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return RngCapture.PartitionState.read(draws);
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aCapturedBlockEventIsInstalledBack(GameTestHelper helper) {
		var level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var chunkPos = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var dimension = level.dimension().identifier();
		var chunk = new ChunkHashComparer.ChunkKey(dimension, chunkPos);
		var eventPos = new BlockPos(chunkPos.getMinBlockX() + 4, origin.getY(), chunkPos.getMinBlockZ() + 4);
		var captured = new AtomicReference<HandBackSnapshotAssembly.Assembled>();
		var result = new AtomicReference<HandBackMemberInstall.Result>();
		var problem = new AtomicReference<String>();
		var step = new AtomicInteger();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (problem.get() != null || (result.get() != null && result.get().installed())) return;
			try {
				var tick = step.getAndIncrement();
				if (captured.get() == null) {
					// One event in the boundary queue at the capture tick: it fires on the next tick, so only a
					// restore can have it in the destination at the install.
					level.blockEvent(eventPos, Blocks.NOTE_BLOCK, 0, 0);
					var bytes = new ServerChunkCaptures(
						d -> server.getLevel(ResourceKey.create(Registries.DIMENSION, d)),
						new ServerChunkEntities(), new ServerChunkRandoms(ignored -> seed()), LIMITS)
						.capture(chunk, new ChunkSnapshotSender.Boundary(level.getGameTime(), 0L, 0L))
						.orElseThrow(() -> new IllegalStateException("the chunk was not captured"));
					captured.set(new HandBackSnapshotAssembly.Assembled(1L, dimension, chunkPos, level.getGameTime(),
						0L, 0L, bytes));
					return;
				}
				// The event has fired by now and the queue is empty again; the install has to bring it back.
				if (tick < 3) return;
				var state = captured.get();
				if (result.get() == null) {
					result.set(HandBackMemberInstall.install(level, state, LIMITS,
						new ServerChunkEntities().entities(level, chunkPos)));
					return;
				}
				if (result.get().pending()) {
					result.set(HandBackMemberInstall.verify(level, state, LIMITS,
						new ServerChunkEntities().entities(level, chunkPos)));
				}
			} catch (Throwable thrown) {
				problem.set(thrown.getClass().getName() + ": " + thrown.getMessage());
			}
		});

		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var outcome = result.get();
			helper.assertTrue(outcome != null, "the install never ran");
			helper.assertTrue(outcome.installed(), "the member did not install: " + outcome.outcome() + " "
				+ outcome.reason());
		});
	}
}
