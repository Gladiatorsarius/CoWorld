package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The hand-back link: when the connection ends, the client stops its child instead of leaving it running with nothing
 * driving it. The proof is the client's own hand-back line followed by the child's exit, both before the client is back
 * on the title screen.
 *
 * <p>This is also the only clean-quit proof a client game test can make: closing the client ends the process the test
 * runs in, so the quit itself cannot be driven from here. What is asserted is the part of a quit this process owns, the
 * child going away with the connection.
 */
@SuppressWarnings("UnstableApiUsage")
public final class HandBackClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		ClientChain.enableClientDebugLog();
		try (ClientChain.Capture capture = ClientChain.Capture.install()) {
			ClientChain.join(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"hand-back: the client never brought a child up, so there is no child to hand back");
			ClientChain.disconnect(context);
			ClientChain.await(context, capture,
				List.of(ClientChain.HANDING_BACK, ClientChain.HANDING_BACK_AFTER_FAILURE), List.of(),
				ClientChain.HAND_BACK_TIMEOUT_TICKS,
				"hand-back: the connection ended and the client never handed its child back, so the child kept running"
					+ " with nothing driving it");
			ClientChain.await(context, capture, List.of(ClientChain.CHILD_EXITED), List.of(),
				ClientChain.HAND_BACK_TIMEOUT_TICKS,
				"hand-back: the client handed the child back and the child process never exited");
			ClientChain.backToTitle(context);
		}
	}
}
