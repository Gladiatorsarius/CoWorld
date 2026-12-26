package gladiatorsarius.coworld.common.simulation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/** Simulation-state observation for the pinned vanilla block and fluid schedulers. */
public enum NativeSchedulerEligibility {
	WRONG_THREAD,
	NOT_RESIDENT,
	LEVEL_NOT_RUNNING_SCHEDULED_TICKS,
	CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED,
	ELIGIBLE_FOR_SCHEDULED_DISPATCH;

	/**
	 * Observe whether the exact resident chunk is presently eligible for native scheduled dispatch.
	 * Does not check whether a row is due or will win the native dispatch budget. This observation is
	 * not a completed-tail proof, quiescence test, pause or tick authorization. The resident lookup
	 * does not load a chunk or mutate simulation state, but it may update vanilla bookkeeping
	 * (profiler and chunk lookup cache). Do not retain the observation as permission to act.
	 */
	public static NativeSchedulerEligibility inspect(ServerLevel level, LevelChunk chunk) {
		var server = level.getServer();
		if (!server.isSameThread()) return WRONG_THREAD;
		var position = chunk.getPos();
		if (chunk.getLevel() != level || server.getLevel(level.dimension()) != level
				|| level.getChunkSource().getChunkNow(position.x(), position.z()) != chunk) {
			return NOT_RESIDENT;
		}
		if (level.isDebug() || !level.tickRateManager().runsNormally()) return LEVEL_NOT_RUNNING_SCHEDULED_TICKS;
		return level.isPositionTickingWithEntitiesLoaded(position.pack())
			? ELIGIBLE_FOR_SCHEDULED_DISPATCH : CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED;
	}
}
