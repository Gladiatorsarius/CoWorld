package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.NativeSingletonPause.Attempt;
import gladiatorsarius.coworld.common.hash.NativeSingletonPause.Status;
import gladiatorsarius.coworld.common.simulation.NativeSchedulerEligibility;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Installs non-cancelling observers on first use; requests for a level are used only on its server thread. */
final class NativeSingletonPauseHook {
	private static final Map<ServerLevel, Pending> pending = new ConcurrentHashMap<>();

	static {
		ServerTickEvents.END_LEVEL_TICK.register(NativeSingletonPauseHook::onTail);
		ServerLevelEvents.UNLOAD.register((server, level) -> {
			var request = pending.remove(level);
			if (request != null) request.attempt().finish(Status.LEVEL_UNLOADED);
		});
	}

	private NativeSingletonPauseHook() {}

	static void arm(ServerLevel level, LevelChunk chunk, Attempt attempt) {
		if (pending.putIfAbsent(level, new Pending(chunk, attempt)) != null) {
			throw new IllegalStateException("native singleton pause diagnostic is already armed for this level");
		}
	}

	static boolean cancel(ServerLevel level, Attempt attempt) {
		var request = pending.get(level);
		if (request == null || request.attempt() != attempt || !pending.remove(level, request)) return false;
		attempt.finish(Status.CANCELLED);
		return true;
	}

	private static void onTail(ServerLevel level) {
		var request = pending.remove(level);
		if (request == null) return;
		try {
			request.attempt().finish(observe(level, request));
		} catch (RuntimeException failure) {
			// A diagnostic cannot interrupt vanilla's tick or leave a request pending forever.
			request.attempt().finish(Status.REFUSED_OBSERVATION_FAILED);
		}
	}

	private static Status observe(ServerLevel level, Pending request) {
		if (level.isHandlingTick() || level.getGameTime() != request.attempt().expectedGameTime()) {
			return Status.REFUSED_NOT_NEXT_COMPLETED_TICK;
		}
		if (NativeSchedulerEligibility.inspect(level, request.chunk()) != NativeSchedulerEligibility.ELIGIBLE_FOR_SCHEDULED_DISPATCH) {
			return Status.REFUSED_INELIGIBLE;
		}
		// Same queue identity, due-index and transient dispatch guard as snapshot capture.
		if (SnapshotAdapter.load().isEmpty()) return Status.REFUSED_SCHEDULE_CAPTURE_BOUNDARY;
		try {
			NativeScheduledTickBoundary.requireScheduledTickBoundary(level, request.chunk());
		} catch (IllegalStateException inconsistent) {
			return Status.REFUSED_SCHEDULE_CAPTURE_BOUNDARY;
		}
		// Neither this read nor a light publication gate can exclude in-flight work or own arrivals.
		return Status.REFUSED_UNSUPPORTED_CARRIERS;
	}

	private record Pending(LevelChunk chunk, Attempt attempt) {}
}
