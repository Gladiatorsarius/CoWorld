package gladiatorsarius.coworld.gametest;

import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.simulation.NativeSchedulerEligibility;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * The native eligibility observation answers what the pinned vanilla schedulers would answer, for the chunk it is given.
 *
 * <p>Only a real running level can prove this: the answer depends on the level's own tick-rate manager, its debug flag
 * and the native "ticking with entities loaded" predicate. The test computes the expected answer from those same public
 * predicates and requires the observation to agree, and it checks the one answer that does not depend on the level at
 * all - a call from another thread is refused rather than answered.
 */
public final class NativeSchedulerEligibilityGameTest {
	@GameTest(maxTicks = 40)
	public void theObservationAgreesWithTheNativePredicate(GameTestHelper helper) {
		var level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var chunk = level.getChunk(origin.getX() >> 4, origin.getZ() >> 4);
		var expected = level.isDebug() || !level.tickRateManager().runsNormally()
			? NativeSchedulerEligibility.LEVEL_NOT_RUNNING_SCHEDULED_TICKS
			: level.isPositionTickingWithEntitiesLoaded(chunk.getPos().pack())
				? NativeSchedulerEligibility.ELIGIBLE_FOR_SCHEDULED_DISPATCH
				: NativeSchedulerEligibility.CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED;

		helper.assertTrue(NativeSchedulerEligibility.inspect(level, chunk) == expected,
			"the observation disagrees with the native predicate: " + NativeSchedulerEligibility.inspect(level, chunk)
				+ " but the level says " + expected);
	}

	@GameTest(maxTicks = 40)
	public void anotherThreadIsRefusedRatherThanAnswered(GameTestHelper helper) {
		var level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var chunk = level.getChunk(origin.getX() >> 4, origin.getZ() >> 4);
		var answer = new AtomicReference<NativeSchedulerEligibility>();
		var problem = new AtomicReference<Throwable>();
		var thread = new Thread(() -> {
			try {
				answer.set(NativeSchedulerEligibility.inspect(level, chunk));
			} catch (Throwable thrown) {
				problem.set(thrown);
			}
		}, "coworld-eligibility-gametest");
		thread.start();
		try {
			thread.join(5_000L);
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			throw new AssertionError("interrupted while waiting for the observation thread", interrupted);
		}
		helper.assertTrue(!thread.isAlive(), "the observation thread did not finish");
		helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
		helper.assertTrue(answer.get() == NativeSchedulerEligibility.WRONG_THREAD,
			"a call from another thread was answered: " + answer.get());
	}
}
