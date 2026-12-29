package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.sync.ClientTransferStatus;
import gladiatorsarius.coworld.common.sync.WorldLaunchGate;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * The launch gate in the running game: a child starts only when the world transfer says so.
 *
 * <p>The gate is what stands between a client and a child ticking terrain the real server never gave it, so every case
 * is checked here as well as in the unit test: no manifest launches as before, an installed world launches, a transfer
 * still receiving waits, a complete one launches without waiting, one that outlasts the deadline is refused, and a
 * refused transfer stops the launch immediately.
 */
public final class WorldLaunchGateGameTest {
	private static final int DEADLINE = 100;

	@GameTest(maxTicks = 20)
	public void aChildStartsOnlyOnASettledWorld(GameTestHelper helper) {
		check(helper, ClientTransferStatus.NONE, false, 0, WorldLaunchGate.Decision.LAUNCH);
		check(helper, ClientTransferStatus.INSTALLED, true, 0, WorldLaunchGate.Decision.LAUNCH);
		check(helper, ClientTransferStatus.RECEIVING, false, 10, WorldLaunchGate.Decision.WAIT);
		check(helper, ClientTransferStatus.RECEIVING, true, 0, WorldLaunchGate.Decision.LAUNCH);
		check(helper, ClientTransferStatus.RECEIVING, false, DEADLINE, WorldLaunchGate.Decision.REFUSE);
		check(helper, ClientTransferStatus.REFUSED, false, 0, WorldLaunchGate.Decision.REFUSE);
		helper.succeed();
	}

	private static void check(GameTestHelper helper, ClientTransferStatus status, boolean complete, int waited,
							WorldLaunchGate.Decision expected) {
		WorldLaunchGate.Decision actual = WorldLaunchGate.decide(status, complete, waited, DEADLINE);
		if (actual != expected) {
			throw new AssertionError("status=" + status + " complete=" + complete + " waited=" + waited
				+ " expected=" + expected + " actual=" + actual);
		}
	}
}
