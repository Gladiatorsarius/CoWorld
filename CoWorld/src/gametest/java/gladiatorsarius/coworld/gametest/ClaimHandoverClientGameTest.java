package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The claim and handover link: a claim round adopts a unit for this session, the real server stops it and sends its
 * state, and this client's child installs it. The proof is the child's own install line, which the client forwards into
 * its log and which also sits in the child's own log file.
 *
 * <p>Nothing about a committed unit is visible to the client itself: the commit is relayed to the child, and the
 * client only carries it. That is why the assertion reads the child's line rather than a client line, and why the
 * failure message names the log level when no child line exists at all.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ClaimHandoverClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		ClientChain.begin("ClaimHandoverClientGameTest");
		try (ClientChain.Capture capture = ClientChain.Capture.install()) {
			ClientChain.joinAndSync(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED,
					ClientChain.SNAPSHOT_RELAY_FAILED),
				List.of(ClientChain.SNAPSHOT_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"claim: the client never brought a child up, so there is nothing that could be given a chunk");
			ClientChain.awaitChildLine(context, capture,
				List.of(ClientChain.CHILD_SNAPSHOT_INSTALLED, ClientChain.CHILD_COMMIT), ClientChain.CLAIM_TIMEOUT_TICKS,
				"claim: no unit was ever committed to this client's child. Either the claim round adopted no offer for"
					+ " this session, or the child was stopped but never installed the state it was sent");
			ClientChain.leave(context);
		}
	}
}
