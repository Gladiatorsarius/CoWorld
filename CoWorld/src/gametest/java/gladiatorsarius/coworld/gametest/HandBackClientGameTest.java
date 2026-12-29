package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The hand-back link: when the connection ends, the child has to go away and the verified revision has to stay, so the
 * next join can reuse it instead of syncing in full.
 *
 * <p>What is deliberately not asserted is when the child goes away. The clean shutdown in {@code docs/disconnect.md}
 * keeps it running through the disconnect grace until the real server confirms the hand-back, so a child that is still
 * up right after the disconnect is correct, not broken. This test therefore asserts only what holds either way: the
 * child process ends, and the record and the published revision are still on disk afterwards. The ordering (readiness,
 * stop, commit, and only then the close) is what #309 adds, and it can be asserted once that is on main.
 */
@SuppressWarnings("UnstableApiUsage")
public final class HandBackClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		ClientChain.begin("HandBackClientGameTest");
		try (ClientChain.Capture capture = ClientChain.Capture.install()) {
			ClientChain.joinAndSync(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"hand-back: the client never brought a child up, so there is no child to hand back");
			ClientChain.disconnect(context);
			ClientChain.await(context, capture, List.of(ClientChain.CHILD_EXITED), List.of(),
				ClientChain.HAND_BACK_TIMEOUT_TICKS,
				"hand-back: the connection ended and the child process was still running after the grace and a hand-back"
					+ " window; a child that outlives its connection is one nothing drives any more");
			if (!ClientChain.verifiedCacheKept()) {
				throw new AssertionError("hand-back: the child ended but the verified cache is gone. Expected a record"
					+ " and a published revision under " + ClientChain.sessionCacheDirectory() + ", because the next join"
					+ " reuses them instead of syncing in full");
			}
			ClientChain.backToTitle(context);
		}
	}
}
