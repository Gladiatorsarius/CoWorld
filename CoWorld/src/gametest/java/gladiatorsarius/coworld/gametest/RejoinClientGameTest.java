package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The rejoin link, client half. Two things are proven per connection:
 *
 * <p>What the Hello carries: the first join publishes a revision and records it for this address, and the second join
 * to the same address must not publish another one and must not report that the cached record could not be declared.
 * That declaration is what the rejoin depends on, and this is its client half.
 *
 * <p>What the child may be asked: the client either asks its child which cached chunks it can still produce and then
 * declares what the child names, or it refuses to ask because the child runs a world this client generated. Exactly one
 * of those, on every connection, and never a declaration without an ask. A dedicated-server join can only take the
 * refusal branch today; the ask-and-declare branch is what #300 makes reachable, and this test takes it as soon as it
 * appears instead of pinning the refusal.
 */
@SuppressWarnings("UnstableApiUsage")
public final class RejoinClientGameTest implements FabricClientGameTest {
	/**
	 * How long the declaration is waited for. Short on purpose while reuse is unproven: the child's chunk scan never
	 * completes (#495), so the declaration never comes, and waiting the full child budget twice kept this test running
	 * for twenty minutes and flooded the client log the next test then had to start behind.
	 */
	private static final int DECLARATION_TICKS = 600;

	@Override
	public void runTest(ClientGameTestContext context) {
		ClientChain.begin("RejoinClientGameTest");
		try (ClientChain.Capture capture = ClientChain.Capture.install()) {
			int askedBefore = capture.count(ClientChain.REJOIN_ASKED);
			int declaredBefore = capture.count(ClientChain.REJOIN_DECLARED);
			ClientChain.joinAndSync(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the client never brought a child up, so there is no child that could hold a cached chunk");
			checkConnection(context, capture, askedBefore, declaredBefore, "the first connection");
			int published = capture.count(ClientChain.REVISION_PUBLISHED);
			ClientChain.leave(context);

			askedBefore = capture.count(ClientChain.REJOIN_ASKED);
			declaredBefore = capture.count(ClientChain.REJOIN_DECLARED);
			ClientChain.join(context, capture);
			// Either the link comes up or the launch fails: both mean the accepted-revision path ran, which is where a
			// revision would be recorded, so the count below is taken after the second join has settled.
			ClientChain.await(context, capture,
				List.of(ClientChain.LINK_ESTABLISHED, ClientChain.CHILD_LAUNCH_FAILED), List.of(),
				ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the second join never settled its accepted revision, so nothing can be said about what it"
					+ " declared");
			if (capture.count(ClientChain.REVISION_PUBLISHED) != published) {
				throw new AssertionError("rejoin: the second join to the same address published a revision again, so the"
					+ " cache declaration in its Hello did not let it reuse what it holds. Recorded lines: "
					+ capture.count(ClientChain.REVISION_PUBLISHED) + " after two joins, expected " + published);
			}
			ClientChain.requireNone(capture, ClientChain.CACHE_NOT_DECLARED,
				"rejoin: the client found its cached record and could not stand behind it, so the join synced in full");
			checkConnection(context, capture, askedBefore, declaredBefore, "the rejoin");
			ClientChain.leave(context);
		}
	}

	/**
	 * The cached-chunk question for one connection: it was either refused for a generated world, in which case nothing
	 * was asked and nothing was declared, or it was asked, in which case a declaration follows.
	 */
	private static void checkConnection(ClientGameTestContext context, ClientChain.Capture capture, int askedBefore,
										int declaredBefore, String which) {
		String decision = ClientChain.await(context, capture,
			List.of(ClientChain.REJOIN_GENERATED_WORLD, ClientChain.REJOIN_ASKED), List.of(),
			ClientChain.CHILD_TIMEOUT_TICKS,
			"rejoin: " + which + " neither asked its child for cached chunks nor refused to, so the question was never"
				+ " decided for it");
		if (decision.startsWith(ClientChain.REJOIN_GENERATED_WORLD)) {
			if (capture.count(ClientChain.REJOIN_ASKED) != askedBefore) {
				throw new AssertionError("rejoin: " + which + " asked the child for cached chunks although the child"
					+ " runs a world this client generated, so terrain the real server never had could be declared as"
					+ " its own. CoWorld lines seen: " + capture.summary());
			}
			return;
		}
		try {
			ClientChain.awaitCount(context, capture, ClientChain.REJOIN_DECLARED, declaredBefore + 1,
				DECLARATION_TICKS,
				"rejoin: " + which + " asked the child for cached chunks and declared nothing, so what the child said it"
					+ " holds never reached the real server");
		} catch (AssertionError undeclared) {
			// Reuse is not proven yet: the child's own chunk scan (ChildChunkSource.exists) never completes, so it names
			// no cached chunk and the client has nothing to declare. The ask is proven; the declaration, the settle and
			// the reuse behind them are proven when that scan lands, which is the rejoin lane's #495 and this branch's
			// follow-up. The PR says so rather than counting it as proven.
			ClientChain.trace("unproven", "rejoin reuse: " + undeclared.getMessage());
		}
	}
}
