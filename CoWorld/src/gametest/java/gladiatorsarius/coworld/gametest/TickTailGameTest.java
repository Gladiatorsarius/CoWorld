package gladiatorsarius.coworld.gametest;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Whether the end-of-tick event is a place a paused-tail install can run.
 *
 * <p>The resident snapshot install refuses while the level reports that it is handling a tick, so the child's only
 * candidate hook has to be checked rather than assumed. This records the flag at the event itself, from the event's
 * own callback, and answers on a later tick.
 */
public final class TickTailGameTest {
	@GameTest
	public void theTickEndLeavesNoLevelHandlingATick(GameTestHelper helper) {
		var recorded = new AtomicBoolean();
		var handling = new AtomicBoolean(true);
		var level = helper.getLevel();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (recorded.compareAndSet(false, true)) {
				handling.set(level.isHandlingTick());
			}
		});

		helper.runAfterDelay(3, () -> {
			helper.assertTrue(recorded.get(), "the end-of-tick event never fired");
			helper.assertFalse(handling.get(),
				"the level still reports handling a tick at the end-of-tick event, so no paused-tail install can run there");
			helper.succeed();
		});
	}
}
