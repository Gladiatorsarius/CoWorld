package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The rejoin link: a join asks the client's own child which cached chunks it can still produce, and only what the child
 * names may be declared to the real server. A child that generated its own world holds terrain the real server never
 * had, so the declaration is refused for it and the client says why. That refusal is what a dedicated-server join can
 * prove: it is the safety half of the link, and it has to be made again for every connection, because a rejoin starts a
 * new child.
 *
 * <p>The declaration half needs a child running a copy of this client's save, which a join to a dedicated server never
 * has, so it is not reachable from this job and is not asserted here. What is asserted is that the client neither asks
 * the child for cached chunks nor declares anything when the child's world is its own, on the first join and again on
 * the rejoin.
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
			ClientChain.await(context, capture, List.of(ClientChain.REJOIN_GENERATED_WORLD), List.of(),
				ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the client neither asked its child for cached chunks nor refused to, so the rejoin link never"
					+ " decided anything for this connection");
			ClientChain.requireNone(capture, ClientChain.REJOIN_ASKED,
				"rejoin: the client asked its child for cached chunks although the child runs a world this client"
					+ " generated, so terrain the real server never had could be declared as its own");
			int refused = capture.count(ClientChain.REJOIN_GENERATED_WORLD);
			ClientChain.leave(context);

			ClientChain.join(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the second join never brought a child up, so nothing could be asked about the cached chunks");
			ClientChain.awaitCount(context, capture, ClientChain.REJOIN_GENERATED_WORLD, refused + 1,
				ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the second connection did not decide the cached-chunk question for its own child, so the"
					+ " rejoin path never ran for it");
			ClientChain.requireNone(capture, ClientChain.REJOIN_ASKED,
				"rejoin: the client asked its child for cached chunks although the child runs a world this client"
					+ " generated, so terrain the real server never had could be declared as its own");
			ClientChain.leave(context);
		}
	}
}
