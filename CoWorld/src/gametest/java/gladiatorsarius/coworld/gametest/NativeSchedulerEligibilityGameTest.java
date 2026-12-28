package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.simulation.NativeSchedulerEligibility;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The scheduler observation adapter.md lists as manual runtime checks, run against a real server.
 *
 * <p>The check answers one question about the pinned vanilla schedulers: whether this exact resident chunk is
 * presently eligible for native dispatch. It is not a pause and not a tick grant. Two of its table rows are
 * deterministic from inside a game test, so they stop being a manual check: an inspection off the server thread, and
 * a resident chunk inspected on it.
 */
public final class NativeSchedulerEligibilityGameTest {
	@GameTest
	public void inspectionOffTheServerThreadIsRefused(GameTestHelper helper) {
		var level = helper.getLevel();
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunk = level.getChunk(position.getX() >> 4, position.getZ() >> 4);
		var answer = new AtomicReference<NativeSchedulerEligibility>();
		var thread = new Thread(() -> answer.set(NativeSchedulerEligibility.inspect(level, chunk)),
			"coworld-gametest-eligibility");
		thread.start();
		try {
			thread.join();
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("the inspection thread was interrupted", interrupted);
		}

		helper.assertTrue(answer.get() == NativeSchedulerEligibility.WRONG_THREAD,
			"an inspection from another thread answered " + answer.get());
		helper.succeed();
	}

	@GameTest
	public void aResidentChunkIsNotReportedMissing(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var answer = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(answer.get())) return;
			try {
				var level = helper.getLevel();
				var chunk = level.getChunk(position.getX() >> 4, position.getZ() >> 4);
				answer.set(NativeSchedulerEligibility.inspect(level, chunk).name());
			} catch (RuntimeException failed) {
				answer.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			String value = answer.get();
			helper.assertTrue(!NativeSchedulerEligibility.WRONG_THREAD.name().equals(value)
					&& !NativeSchedulerEligibility.NOT_RESIDENT.name().equals(value),
				"a resident chunk on the server thread was reported as " + value);
			helper.succeed();
		});
	}
}
