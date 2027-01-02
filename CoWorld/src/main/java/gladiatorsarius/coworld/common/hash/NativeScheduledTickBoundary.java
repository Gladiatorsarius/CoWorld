package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;

import java.util.List;
import java.util.Queue;
import java.util.Set;

/** Site 5: read-only consistency check between native world tick schedulers and a loaded chunk. */
final class NativeScheduledTickBoundary {
	static final int SITE = 5;

	private static FieldAccessor allContainers;
	private static FieldAccessor nextTickForContainer;
	private static FieldAccessor containersToTick;
	private static FieldAccessor toRunThisTick;
	private static FieldAccessor alreadyRunThisTick;
	private static FieldAccessor toRunThisTickSet;
	private static volatile boolean verified;

	private NativeScheduledTickBoundary() {}

	/** Clears the resolved accessors so the next check resolves them again. */
	static void reset() {
		verified = false;
	}

	static synchronized void verify() throws AdapterAccessor.Mismatch {
		if (verified) return;
		allContainers = AdapterAccessor.field(SITE, LevelTicks.class, "allContainers", Long2ObjectMap.class);
		nextTickForContainer = AdapterAccessor.field(SITE, LevelTicks.class, "nextTickForContainer", Long2LongMap.class);
		containersToTick = AdapterAccessor.field(SITE, LevelTicks.class, "containersToTick", Queue.class);
		toRunThisTick = AdapterAccessor.field(SITE, LevelTicks.class, "toRunThisTick", Queue.class);
		alreadyRunThisTick = AdapterAccessor.field(SITE, LevelTicks.class, "alreadyRunThisTick", List.class);
		toRunThisTickSet = AdapterAccessor.field(SITE, LevelTicks.class, "toRunThisTickSet", Set.class);
		verified = true;
	}

	/** A dequeued callback needs its exact reschedule container, even while the scheduler is active. */
	static boolean hasRegisteredBlockContainer(ServerLevel level, LevelChunk chunk) {
		if (!verified) throw new IllegalStateException("scheduled tick boundary accessors unavailable");
		return ((Long2ObjectMap<?>) allContainers.get(level.getBlockTicks())).get(chunk.getPos().pack())
			== chunk.getBlockTicks();
	}

	/** Caller establishes the actual level tick tail; empty work queues do not prove a tail. */
	static void requireScheduledTickBoundary(ServerLevel level, LevelChunk chunk) {
		requireConsistent(chunk.getPos(), level.getBlockTicks(), (LevelChunkTicks<?>) chunk.getBlockTicks());
		requireConsistent(chunk.getPos(), level.getFluidTicks(), (LevelChunkTicks<?>) chunk.getFluidTicks());
	}

	static void requireConsistent(ChunkPos position, LevelTicks<?> scheduler, LevelChunkTicks<?> chunkQueue) {
		if (!verified) throw new IllegalStateException("scheduled tick boundary accessors unavailable");
		if (!((Queue<?>) containersToTick.get(scheduler)).isEmpty()
			|| !((Queue<?>) toRunThisTick.get(scheduler)).isEmpty()
			|| !((List<?>) alreadyRunThisTick.get(scheduler)).isEmpty()
			|| !((Set<?>) toRunThisTickSet.get(scheduler)).isEmpty()) {
			throw new IllegalStateException("native scheduler still has tick work in progress");
		}
		long key = position.pack();
		if (((Long2ObjectMap<?>) allContainers.get(scheduler)).get(key) != chunkQueue) {
			throw new IllegalStateException("native scheduler container does not match loaded chunk");
		}
		var next = (Long2LongMap) nextTickForContainer.get(scheduler);
		var first = chunkQueue.peek();
		if (first == null ? next.containsKey(key) : !next.containsKey(key) || next.get(key) != first.triggerTick()) {
			throw new IllegalStateException("native scheduler due index does not match chunk queue");
		}
	}
}
