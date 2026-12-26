package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.simulation.NativeSchedulerEligibility;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/** Diagnostic refusal boundary for a scoped native pause. No result authorizes a stop or continuation. */
public final class NativeSingletonPause {
	private NativeSingletonPause() {}

	public enum Status {
		PENDING,
		CANCELLED,
		LEVEL_UNLOADED,
		REFUSED_NOT_NEXT_COMPLETED_TICK,
		REFUSED_INELIGIBLE,
		REFUSED_SCHEDULE_CAPTURE_BOUNDARY,
		REFUSED_OBSERVATION_FAILED,
		REFUSED_UNSUPPORTED_CARRIERS
	}

	/** An opaque, single-use request identity. Its status can be read from any thread. */
	public static final class Attempt {
		private final TransferUnit scope;
		private final long expectedGameTime;
		private volatile Status status = Status.PENDING;

		Attempt(TransferUnit scope, long expectedGameTime) {
			this.scope = scope;
			this.expectedGameTime = expectedGameTime;
		}

		public TransferUnit scope() { return scope; }
		public long expectedGameTime() { return expectedGameTime; }
		public Status status() { return status; }

		void finish(Status status) { this.status = status; }
	}

	/**
	 * Arm once between level ticks on the level's server thread for the exact resident singleton.
	 * Only this level's first subsequent Fabric tail can consume the request, and only the next
	 * native game time can yield the unsupported-carriers refusal. There is no retry or logical M
	 * acknowledgement. The caller must not reuse the request for a new handover attempt.
	 * Reject ineligible targets and overlapping requests before installing a request.
	 */
	public static Attempt arm(ServerLevel level, LevelChunk chunk, TransferUnit scope) {
		requireThread(level);
		if (level.isHandlingTick() || !scope.dimension().equals(level.dimension().identifier())
				|| scope.chunks().size() != 1 || !scope.chunks().contains(chunk.getPos())
				|| NativeSchedulerEligibility.inspect(level, chunk) != NativeSchedulerEligibility.ELIGIBLE_FOR_SCHEDULED_DISPATCH) {
			throw new IllegalArgumentException("expected a scheduled-eligible exact resident singleton between level ticks");
		}
		var attempt = new Attempt(scope, Math.addExact(level.getGameTime(), 1));
		NativeSingletonPauseHook.arm(level, chunk, attempt);
		return attempt;
	}

	/** Retract this exact pending diagnostic, not an ownership abort. Can never resume native work. */
	public static boolean cancel(ServerLevel level, Attempt attempt) {
		requireThread(level);
		return NativeSingletonPauseHook.cancel(level, attempt);
	}

	private static void requireThread(ServerLevel level) {
		if (!level.getServer().isSameThread()) throw new IllegalStateException("not the native level's server thread");
	}
}
