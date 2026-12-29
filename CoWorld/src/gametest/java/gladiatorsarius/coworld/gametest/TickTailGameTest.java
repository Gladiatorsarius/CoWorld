package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.TickProbe;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Whether the end-of-tick event is a place a paused-tail install can run.
 *
 * <p>The resident snapshot install refuses while the level reports that it is handling a tick, so the child's only
 * candidate hook has to be checked rather than assumed. This records the flag at the event itself, from the event's
 * own callback, and answers once the event has fired.
 */
public final class TickTailGameTest {
	@GameTest
	public void theTickEndLeavesNoLevelHandlingATick(GameTestHelper helper) {
		var recorded = new AtomicBoolean();
		var handling = new AtomicBoolean(true);
		var level = helper.getLevel();
		var probe = TickProbe.open(server -> {
			recorded.set(true);
			handling.set(level.isHandlingTick());
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(recorded.get(), "the end-of-tick event never fired");
			helper.assertFalse(handling.get(),
				"the level still reports handling a tick at the end-of-tick event, so no paused-tail install can run there");
		});
	}
}
