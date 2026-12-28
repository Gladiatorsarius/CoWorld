package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The rejoin link: a second join asks the client's own child which cached chunks it can still produce, and only the
 * chunks the child names are declared to the real server. Nothing is declared on the strength of what the client
 * remembers holding, so the question and the answer come first and the declaration follows them.
 *
 * <p>The same three lines appear on a first join, where the child has nothing to offer yet, so this test counts them
 * before and after the rejoin and requires a new round for the second connection.
 */
@SuppressWarnings("UnstableApiUsage")
public final class RejoinClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		ClientChain.enableClientDebugLog();
		try (ClientChain.Capture capture = ClientChain.Capture.install()) {
			ClientChain.join(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the client never brought a child up, so there is no child that could hold a cached chunk");
			// The first join's round is waited out, so the count below is this connection's own and a late declaration
			// from the first one cannot be read as the rejoin's.
			ClientChain.await(context, capture, List.of(ClientChain.REJOIN_DECLARED), List.of(),
				ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the first join's child never answered the cached-chunk question, so a second join has nothing to"
					+ " be compared against");
			ClientChain.leave(context);
			int declaredBefore = capture.count(ClientChain.REJOIN_DECLARED);

			ClientChain.join(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the second join never brought a child up, so nothing could be asked about the cached chunks");
			ClientChain.await(context, capture, List.of(ClientChain.REJOIN_ASKED), List.of(),
				ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the client never asked its child which cached chunks it can still produce");
			ClientChain.await(context, capture, List.of(ClientChain.REJOIN_ANSWERED), List.of(),
				ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the child never answered the client's question about the chunks it holds");
			if (capture.count(ClientChain.REJOIN_DECLARED) <= declaredBefore) {
				throw new AssertionError("rejoin: the child answered and the client declared nothing new, so the rejoin"
					+ " did not declare what the child said it holds. CoWorld lines seen: " + capture.summary());
			}
			ClientChain.leave(context);
		}
	}
}
