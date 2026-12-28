package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * The coordinated clean shutdown, end to end: a disconnect a player asks for is held while the real server is told the
 * client is leaving, the server answers that the session owns nothing, and only then does the close resume and the
 * child go away.
 *
 * <p>The disconnect is driven the way the pause menu drives it - {@code Minecraft.disconnect(screen, saving, progress)}
 * - so the client mixin on that call is the code under test. Three lines are required, in this order:
 *
 * <ol>
 *   <li>{@code [disconnect] holding the close until the real server answers}: the close was deferred, which is also the
 *       proof that the mixin applied;</li>
 *   <li>{@code [disconnect] left received}: the server answered this client. That line can only be logged while the
 *       connection is up, and the only window where it is up after a disconnect was requested is the hold, so this is
 *       the proof that the close resumed because of the reply and not because the wait ran out;</li>
 *   <li>{@code [subserver] child exited}: the held close resumed and handed the child back.</li>
 * </ol>
 *
 * <p>Quitting the game itself cannot be driven from here, because closing the client ends the process the test runs in.
 */
@SuppressWarnings("UnstableApiUsage")
public final class CleanShutdownClientGameTest implements FabricClientGameTest {
	private static final String HOLDING = "[disconnect] holding the close until the real server answers";
	private static final String LEFT = "[disconnect] left received";

	@Override
	public void runTest(ClientGameTestContext context) {
		ClientChain.enableClientDebugLog();
		try (ClientChain.Capture capture = ClientChain.Capture.install()) {
			ClientChain.join(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"clean shutdown: the client never brought a child up, so there is nothing to hold the close for");
			context.runOnClient(client -> client.disconnect(new TitleScreen(), false, false));
			ClientChain.await(context, capture, List.of(HOLDING), List.of(), ClientChain.HAND_BACK_TIMEOUT_TICKS,
				"clean shutdown: the client closed without holding for the real server, so the leaving marker was never"
					+ " sent and the coordinated path did not run");
			ClientChain.await(context, capture, List.of(LEFT), List.of(), ClientChain.HAND_BACK_TIMEOUT_TICKS,
				"clean shutdown: the close was held and the real server never answered that the session owns nothing, so"
					+ " the wait ran out instead of the reply ending it");
			ClientChain.await(context, capture, List.of(ClientChain.CHILD_EXITED), List.of(),
				ClientChain.HAND_BACK_TIMEOUT_TICKS,
				"clean shutdown: the held close never resumed, so the child kept running with nothing driving it");
			ClientChain.backToTitle(context);
		}
	}
}
