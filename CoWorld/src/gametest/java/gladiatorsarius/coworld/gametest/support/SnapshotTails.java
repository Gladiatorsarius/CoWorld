package gladiatorsarius.coworld.gametest.support;

import java.util.Objects;

import gladiatorsarius.coworld.common.hash.NeighborUpdateBoundary;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import net.minecraft.server.level.ServerLevel;

/**
 * The tail a snapshot case may capture at.
 *
 * <p>A chunk capture refuses at a tail where the level's neighbor-update queue is not empty or where the light engine
 * is publishing, and both of those guards belong to the level rather than to the structure a test stands in. Every
 * game test in a batch shares that one level, and the batch runs its steps one after another in the same tick, so a
 * case that captured at the first tail it saw was reading a guard another case had just tripped: that is why the
 * snapshot cases failed in the early window of a batch ("not captured directly on tick 22", "No value present on tick
 * 22"), not because anything about tick 22 is special.
 *
 * <p>So a case opens its step here instead of on {@link TickProbe} directly: the step runs only at a tail whose guards
 * are clear, and a tail that is not is one it tries again, which is exactly what a live sender does with a declined
 * capture. The two guards are the only ones this checks, because they are the two the whole level shares; everything
 * else a capture refuses for (an unloaded chunk, a level handling a tick, a chunk the level no longer holds) belongs to
 * the case that asked.
 */
public final class SnapshotTails {
	/** The budget a case gets when it does not name one: the framework's own default plus room for a few retries. */
	private static final int DEFAULT_BUDGET_TICKS = 40;

	/** A case's work at a tail the level's capture guards are clear at. Returns true once the case has its answer. */
	public interface Step {
		boolean at(ServerLevel level);
	}

	private SnapshotTails() {
	}

	/** Opens a step for a case that keeps {@link #DEFAULT_BUDGET_TICKS}. */
	public static TickProbe open(ServerLevel level, Step step) {
		return open(level, DEFAULT_BUDGET_TICKS, step);
	}

	/**
	 * Opens a step that only runs at a quiet tail. A tail that is not quiet costs the step nothing but the tick: the
	 * step is not called, and the probe asks again at the next one.
	 */
	public static TickProbe open(ServerLevel level, int budgetTicks, Step step) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(step, "step");
		return TickProbe.open(budgetTicks, server -> quiet(level) && step.at(level));
	}

	/**
	 * Opens a step that runs on every tail, for a case whose claim is about what a refusal does rather than about what a
	 * capture contains.
	 *
	 * <p>A case that holds a chunk it deliberately kept unloaded and waits for the capture to come back is asking for
	 * ticks, not for a clean capture: the refusal it provokes is the subject, and a tail another case dirtied only makes
	 * the capture refuse again, which the case already tolerates. Gating such a case on a quiet tail takes away the
	 * ticks it needs - a batch that keeps the level's queue busy can leave a handful of quiet tails in the whole verdict
	 * window, and a chunk that has to generate and load needs many more than that to come back. So this variant keeps
	 * the shared listener and the budget, and leaves the quiet condition out.
	 */
	public static TickProbe openEveryTail(ServerLevel level, int budgetTicks, Step step) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(step, "step");
		return TickProbe.open(budgetTicks, server -> step.at(level));
	}

	/**
	 * Whether a capture can read this level at this tail: its neighbor-update queue is empty and its light engine is not
	 * inside a publication pass. Both are the level's own state, so this answers for the batch and not for one
	 * structure.
	 */
	public static boolean quiet(ServerLevel level) {
		Objects.requireNonNull(level, "level");
		if (!NeighborUpdateBoundary.counts(level).empty()) return false;
		var engine = level.getLightEngine();
		if (engine instanceof PublishedLightGate.Access access) {
			try {
				access.coworld$lightPublicationGate().read(() -> null);
			} catch (PublishedLightGate.Busy busy) {
				return false;
			}
		}
		return true;
	}
}
