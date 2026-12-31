package gladiatorsarius.coworld.common.hash;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Replaces just the native scheduled queues of a paused, resident singleton chunk. */
public final class NativeScheduledQueueRestore {
	private NativeScheduledQueueRestore() {}

	/**
	 * The caller must own the destination simulation pause, current attempt, and actual completed tail.
	 * Both levels use the same logical tick in this slice. Keep the pause through any follow-on restore;
	 * this does not install terrain, block entities, light, block events, entity state, or RNG, and does not
	 * grant authority to tick. Do not resume on a failed replacement or failed rollback.
	 */
	@SuppressWarnings("unchecked")
	public static void replaceAtPausedTickTail(ServerLevel level, LevelChunk target, SnapshotEnvelopeBatch batch) {
		var position = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick()
			|| target.getLevel() != level || level.getChunkSource().getChunkNow(position.x(), position.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused boundary");
		}
		if (!batch.unit().dimension().equals(level.dimension().identifier()) || !batch.unit().chunks().equals(Set.of(position))) {
			throw new IllegalArgumentException("native scheduled restore requires the exact singleton unit");
		}
		var snapshot = batch.copyTickRows(position);
		if (snapshot.completedTick() != level.getGameTime()) throw new IllegalArgumentException("native scheduled restore tick mismatch");
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		NativeScheduledTickBoundary.requireScheduledTickBoundary(level, target);
		var liveBlocks = (LevelChunkTicks<Block>) target.getBlockTicks();
		var liveFluids = (LevelChunkTicks<Fluid>) target.getFluidTicks();
		// A chunk the server has not ticked yet still carries its save's ticks packed, and the dedup index below only
		// describes live rows: unpack first, at the same paused tail vanilla would have unpacked them on, so the
		// replacement is proved against the rows it actually replaces instead of refusing a chunk it could restore.
		ScheduledTickCapture.unpackLive(liveBlocks, level.getGameTime());
		ScheduledTickCapture.unpackLive(liveFluids, level.getGameTime());
		ScheduledTickCapture.requireNoPending(liveBlocks);
		ScheduledTickCapture.requireNoPending(liveFluids);
		var oldBlocks = liveBlocks.getAll().toList();
		var oldFluids = liveFluids.getAll().toList();
		ScheduledTickCapture.requireDedupIndex(liveBlocks, oldBlocks);
		ScheduledTickCapture.requireDedupIndex(liveFluids, oldFluids);
		long capturedCount = snapshot.subTickCount();
		long oldCount = ExtraCapture.currentSubTickCount(level);
		long newCount = checkedNextOrder(oldCount, capturedCount);
		var blocks = ScheduledTickCapture.restoreBlockTicks(position, snapshot.blocks()).getAll().toList();
		var fluids = ScheduledTickCapture.restoreFluidTicks(position, snapshot.fluids()).getAll().toList();
		requireUnambiguousOrder(blocks, capturedCount);
		requireUnambiguousOrder(fluids, capturedCount);
		// Rebuilding the old queues on rollback must not choose a new ordering for equal native keys either.
		requireDistinctKeys(oldBlocks);
		requireDistinctKeys(oldFluids);
		try {
			applyLive(level, target, liveBlocks, liveFluids, newCount, blocks, fluids);
		} catch (RuntimeException failure) {
			try {
				applyLive(level, target, liveBlocks, liveFluids, oldCount, oldBlocks, oldFluids);
			} catch (RuntimeException rollback) {
				failure.addSuppressed(rollback);
				throw new IllegalStateException("native scheduled queue rollback failed; keep the destination paused", failure);
			}
			throw new IllegalStateException("native scheduled queue replacement failed and was rolled back", failure);
		}
	}

	private static void applyLive(ServerLevel level, LevelChunk chunk, LevelChunkTicks<Block> liveBlocks,
			LevelChunkTicks<Fluid> liveFluids, long subTickCount, List<ScheduledTick<Block>> blocks,
			List<ScheduledTick<Fluid>> fluids) {
		ExtraCapture.setSubTickCount(level, subTickCount);
		chunk.unregisterTickContainerFromLevel(level);
		liveBlocks.removeIf(ignored -> true);
		liveFluids.removeIf(ignored -> true);
		blocks.forEach(liveBlocks::schedule);
		fluids.forEach(liveFluids::schedule);
		chunk.registerTickContainerInLevel(level);
		NativeScheduledTickBoundary.requireScheduledTickBoundary(level, chunk);
		requireInstalledRows(liveBlocks, blocks);
		requireInstalledRows(liveFluids, fluids);
	}

	private static <T> void requireInstalledRows(LevelChunkTicks<T> live, List<ScheduledTick<T>> expected) {
		var actual = live.getAll().toList();
		var remaining = new HashSet<>(expected);
		for (var tick : actual) {
			if (!remaining.remove(tick)) throw new IllegalStateException("native scheduled queue contains an unexpected row");
		}
		if (!remaining.isEmpty()) throw new IllegalStateException("native scheduled queue lost a staged row");
		ScheduledTickCapture.requireDedupIndex(live, actual);
	}

	static long checkedNextOrder(long current, long captured) {
		if (current < 0 || captured < 0) throw new IllegalArgumentException("negative native sub-tick counter");
		long next = Math.max(current, captured);
		if (next == Long.MAX_VALUE) throw new IllegalArgumentException("exhausted native sub-tick counter");
		return next;
	}

	static void requireUnambiguousOrder(List<? extends ScheduledTick<?>> ticks, long capturedCount) {
		for (var tick : ticks) {
			if (tick.subTickOrder() >= capturedCount) throw new IllegalArgumentException("native scheduled order reaches the captured next order");
		}
		requireDistinctKeys(ticks);
	}

	private record OrderKey(long due, TickPriority priority, long order) {}

	private static void requireDistinctKeys(List<? extends ScheduledTick<?>> ticks) {
		var keys = new HashSet<OrderKey>();
		for (var tick : ticks) {
			if (!keys.add(new OrderKey(tick.triggerTick(), tick.priority(), tick.subTickOrder()))) {
				throw new IllegalArgumentException("native scheduled queue has ambiguous tie order");
			}
		}
	}
}
