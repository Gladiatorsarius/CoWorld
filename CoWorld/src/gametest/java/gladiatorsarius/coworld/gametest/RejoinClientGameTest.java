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
 * of those, on every connection, and never a declaration without an ask. A first connection may ask and get nothing
 * back - the child's world holds no chunks of this world until that child has run - so a declaration is only required
 * where a child really had a session before it, which is the rejoin.
 *
 * <p>The rejoin is the link this test exists for, and it is asserted end to end: the second join launches a child from
 * the cache it declared, that child produces the chunks the session before it left on disk, the client declares them,
 * and the real server settles the declaration. A chunk the server reuses is never sent again, so its answer is the only
 * evidence the rejoin kept what the client already held.
 */
@SuppressWarnings("UnstableApiUsage")
public final class RejoinClientGameTest implements FabricClientGameTest {
	/**
	 * How many chunks of this world the first session's child has to hold before it leaves for the declaration to be
	 * worth measuring, and how long it is given to keep taking them.
	 *
	 * <p>The set it leaves behind is what a rejoin can declare, and the plan sends the chunks around the player first:
	 * a declaration of those is a declaration of exactly the chunks the server ticks and legitimately changes, so the
	 * session waits until the child stops taking chunks rather than for a fixed number the relay may not reach in the
	 * time one join is given. Ten is the floor a declaration has to reach at all.
	 */
	private static final int DECLARED_CHUNKS_FLOOR = 10;
	/** How long the child may go on taking chunks without the count moving before the session stops waiting. */
	private static final int TAKING_SETTLED_TICKS = 200;
	/** The whole budget for that wait, which is the child's boot plus the streaming after it. */
	private static final int TAKING_TIMEOUT_TICKS = 3_600;

	@Override
	public void runTest(ClientGameTestContext context) {
		ClientChain.begin("RejoinClientGameTest");
		try (ClientChain.Capture capture = ClientChain.Capture.install()) {
			ClientChain.joinAndSync(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the client never brought a child up, so there is no child that could hold a cached chunk");
			requireDecision(context, capture, "the first connection");
			// The session this test ends has to leave something behind, and the only thing a rejoin can reuse is the child's
			// own world: a child whose link came up but whose server never started holds no chunk of this world, saves
			// none, and leaves the next session a level directory with nothing in it. So the first connection waits for
			// the child to run and to take a chunk before it disconnects.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_FINISHED_STARTING),
				ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the first connection's child never finished starting, so it never held a chunk of this world and a"
					+ " rejoin after it has nothing to reuse");
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_SNAPSHOT_RECEIVED),
				ClientChain.SNAPSHOT_TIMEOUT_TICKS,
				"rejoin: the first connection's child never received a chunk of this world, so the session it ends leaves"
					+ " nothing on disk for a rejoin to reuse");
			// One chunk is a declaration of one chunk, and the first chunks the plan sends are the ones around the player,
			// which the server ticks and legitimately changes. A reuse needs a chunk it did not simulate, and the plan
			// reaches those further out later, so the first session waits until the child has stopped taking chunks
			// instead of leaving with the first one. The job runs the server two chunks of simulation distance, so the
			// square this leaves behind reaches past its ticking radius.
			int taken = 0;
			for (int waited = 0, settled = 0; waited <= TAKING_TIMEOUT_TICKS; waited += 10) {
				int now = capture.countContaining(ClientChain.CHILD_SNAPSHOT_RECEIVED);
				settled = now >= DECLARED_CHUNKS_FLOOR && now == taken ? settled + 10 : 0;
				taken = now;
				if (settled >= TAKING_SETTLED_TICKS) break;
				context.waitTicks(10);
			}
			if (taken < DECLARED_CHUNKS_FLOOR) {
				throw new AssertionError("rejoin: the first connection's child took " + taken + " chunks of this world,"
					+ " fewer than the " + DECLARED_CHUNKS_FLOOR + " a declaration needs to be worth measuring, so the"
					+ " rejoin has nothing to declare and no reuse to expect");
			}
			// A chunk in memory is not a chunk on disk: the child writes its world while it runs, and only then does the
			// level directory hold anything the next session can read. Leaving before that line is leaving before the
			// session has left anything at all, which is exactly what every earlier run of this chain did.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_WORLD_SAVED),
				ClientChain.SNAPSHOT_TIMEOUT_TICKS,
				"rejoin: the first connection's child never wrote its world, so the session it ends left nothing on disk"
					+ " for a rejoin to reuse");
			int published = capture.count(ClientChain.REVISION_PUBLISHED);
			ClientChain.leave(context);

			// A link the connection before this one also wrote stays in the capture, so each of them is read from the count
			// it had before the rejoin: the first matching line may be the previous child's, and it says nothing about this
			// session's child.
			int answeredBefore = capture.count(ClientChain.REJOIN_ANSWERED);
			int declaredBefore = capture.count(ClientChain.REJOIN_DECLARED);
			ClientChain.join(context, capture);
			// The child this join runs is the only thing that still holds the chunks of the session before it, and it is
			// launched from the cache the rejoin declared. A rejoin that launches no child has nothing to ask, so a
			// failed launch is the rejoin's own failure here rather than the refusal branch the first connection may take.
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the second join never brought a child up, so no cached chunk could be asked for or declared");
			if (capture.count(ClientChain.REVISION_PUBLISHED) != published) {
				throw new AssertionError("rejoin: the second join to the same address published a revision again, so the"
					+ " cache declaration in its Hello did not let it reuse what it holds. Recorded lines: "
					+ capture.count(ClientChain.REVISION_PUBLISHED) + " after two joins, expected " + published);
			}
			ClientChain.requireNone(capture, ClientChain.CACHE_NOT_DECLARED,
				"rejoin: the client found its cached record and could not stand behind it, so the join synced in full");
			// The rejoin link in the order docs/rejoin.md walks it: ask the child, declare what it names, and be answered.
			ClientChain.await(context, capture, List.of(ClientChain.REJOIN_ASKED), List.of(),
				ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the rejoin never asked its child which cached chunks it can still produce, so nothing it holds"
					+ " could be declared and every chunk is sent again");
			ClientChain.awaitCount(context, capture, ClientChain.REJOIN_ANSWERED, answeredBefore + 1,
				ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the child never answered which cached chunks it can still produce");
			String answered = capture.lastContaining(ClientChain.REJOIN_ANSWERED);
			int answeredChunks = count(answered, "chunks");
			if (answeredChunks <= 0) {
				throw new AssertionError("rejoin: the child produced none of the chunks the session before it held ("
					+ answered + "), so a rejoin after it can reuse nothing and the real server sends every chunk again."
					+ " The child's own log is " + ClientChain.childLog());
			}
			ClientChain.awaitCount(context, capture, ClientChain.REJOIN_DECLARED, declaredBefore + 1,
				ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the client was told which cached chunks its child still holds and declared none of them");
			String declared = capture.lastContaining(ClientChain.REJOIN_DECLARED);
			int declaredChunks = count(declared, "count");
			if (declaredChunks <= 0) {
				throw new AssertionError("rejoin: the client declared no cached chunk (" + declared + "), so the rejoin"
					+ " asked the server to skip nothing");
			}
			// The real server answers a declared chunk when its own capture of that chunk comes up in this session's
			// plan, one chunk per message, so a whole declaration settles over a pass of the plan instead of in one
			// message. Reading a single answer line reads the first verdict and calls the rest unsettled, which is how
			// a rejoin that settled every declared chunk was reported as one that settled none of them.
			int declaredAt = capture.indexOf(declared);
			int settled = 0;
			int reused = 0;
			for (int waited = 0; waited <= ClientChain.CLAIM_TIMEOUT_TICKS; waited += 10) {
				settled = 0;
				reused = 0;
				for (String answers : capture.allContainingFrom(ClientChain.REJOIN_ANSWERS, declaredAt)) {
					reused += count(answers, "reuse");
					settled += count(answers, "reuse") + count(answers, "replacement") + count(answers, "missing");
				}
				if (settled >= declaredChunks) break;
				context.waitTicks(10);
			}
			if (settled < declaredChunks) {
				throw new AssertionError("rejoin: the real server settled " + settled + " of the " + declaredChunks
					+ " chunks this client declared, so the client cannot tell a chunk it kept from one that is being"
					+ " replaced. CoWorld lines seen: " + capture.summary());
			}
			if (reused <= 0) {
				throw new AssertionError("rejoin: the real server reused none of the " + declaredChunks
					+ " declared chunks it settled, so the rejoin sent chunks the client already held. CoWorld lines"
					+ " seen: " + capture.summary());
			}
			ClientChain.leave(context);
		}
	}

	/**
	 * The cached-chunk question for one connection: it was either refused for a generated world, in which case nothing
	 * was asked and nothing was declared, or it was asked, in which case nothing is declared without it. What the child
	 * answers is not asserted here: a first connection's child has no chunks of this world to produce yet.
	 */
	private static void requireDecision(ClientGameTestContext context, ClientChain.Capture capture, String which) {
		String decision = ClientChain.await(context, capture,
			List.of(ClientChain.REJOIN_GENERATED_WORLD, ClientChain.REJOIN_ASKED), List.of(),
			ClientChain.CHILD_TIMEOUT_TICKS,
			"rejoin: " + which + " neither asked its child for cached chunks nor refused to, so the question was never"
				+ " decided for it");
		if (!decision.startsWith(ClientChain.REJOIN_GENERATED_WORLD)) return;
		if (capture.count(ClientChain.REJOIN_ASKED) != 0) {
			throw new AssertionError("rejoin: " + which + " asked the child for cached chunks although the child runs a"
				+ " world this client generated, so terrain the real server never had could be declared as its own."
				+ " CoWorld lines seen: " + capture.summary());
		}
	}

	/** One {@code key=value} count of a line, or 0 when the line does not carry it. */
	private static int count(String line, String key) {
		String value = ClientChain.field(line, key);
		return value == null ? 0 : Integer.parseInt(value);
	}
}
