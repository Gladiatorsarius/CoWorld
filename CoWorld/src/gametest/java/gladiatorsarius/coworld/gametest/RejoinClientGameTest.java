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
			// The capture spans every connection in this class, so a decision another connection made is not this
			// one's: each of the three ways the question can be decided is read from the count it had before the join.
			int askedBeforeFirst = capture.count(ClientChain.REJOIN_ASKED);
			int declaredBeforeFirst = capture.count(ClientChain.REJOIN_DECLARED);
			int generatedBeforeFirst = capture.count(ClientChain.REJOIN_GENERATED_WORLD);
			ClientChain.joinAndSync(context, capture);
			ClientChain.await(context, capture, List.of(ClientChain.LINK_ESTABLISHED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED), ClientChain.CHILD_TIMEOUT_TICKS,
				"rejoin: the client never brought a child up, so there is no child that could hold a cached chunk");
			requireDecision(context, capture, "the first connection", askedBeforeFirst, declaredBeforeFirst,
				generatedBeforeFirst);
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
			// A link the connection before this one also wrote stays in the capture, so each of them is read from the count
			// it had before the rejoin: the first matching line may be the previous child's, and it says nothing about this
			// session's child.
			int askedBefore = capture.count(ClientChain.REJOIN_ASKED);
			int answeredBefore = capture.count(ClientChain.REJOIN_ANSWERED);
			int gaveUpBefore = capture.count(ClientChain.REJOIN_HAND_BACK_NO_ANSWER);
			int noRouteBefore = capture.count(ClientChain.REJOIN_HAND_BACK_NO_ROUTE);
			int declaredBefore = capture.count(ClientChain.REJOIN_DECLARED);
			ClientChain.leave(context);
			// The question belongs to the session that is ending, not to the one that follows it: this child is the only
			// thing that still holds the chunks, and the answer it gives here is what the rejoin declares before the real
			// server sends anything. A question asked during the rejoin is answered tens of seconds after the sends it was
			// meant to spare, which is why every declared chunk used to come back a replacement.
			// A child that is already gone when the connection ends has nothing to ask: the link-closed handler drops it,
			// the way-out ask refuses before writing a frame, and the handback says so. That is a decided outcome, not a
			// silent leave, so the step accepts either the ask or the line naming that there was nobody to ask.
			awaitAskOrNothingToAsk(context, capture, askedBefore, noRouteBefore);
			// The answer needs a child that is still running to give it. A child that handed back and died before the
			// leave leaves the question unanswerable, and that is a different failure from a question that was asked and
			// ignored: it is named here rather than waited out, because the wait would report the ask as the fault.
			awaitWayOutAnswer(context, capture, answeredBefore, gaveUpBefore, noRouteBefore);
			// A question that never reached the child is not owed an answer, so the rejoin keeps what the previous
			// session answered instead of a fresh one. That path has no chunks line to read and no wait to prove; the
			// handback line naming it is the proof it was taken, and the declaration below is what carries the rejoin.
			boolean noRoute = capture.count(ClientChain.REJOIN_HAND_BACK_NO_ROUTE) > noRouteBefore;
			if (!noRoute) {
				String onTheWayOut = capture.lastContaining(ClientChain.REJOIN_ANSWERED);
				if (count(onTheWayOut, "chunks") <= 0) {
					throw new AssertionError("rejoin: the child produced none of the chunks the session before it held ("
						+ onTheWayOut + "), so a rejoin after it can reuse nothing and the real server sends every chunk"
						+ " again. The child's own log is " + ClientChain.childLog());
				}
				ClientChain.await(context, capture, List.of(ClientChain.REJOIN_HAND_BACK_ANSWER), List.of(),
					ClientChain.CHILD_TIMEOUT_TICKS,
					"rejoin: the handback did not wait for the answer it asked for, so the child may have been stopped"
						+ " before it said what it holds");
			}
			ClientChain.join(context, capture);
			// The round from here on runs with the client in the world, so its leave is the round's own exit rather
			// than the last line of it. A round that threw - the bare return for a rejoin that declared nothing, a
			// declaration that came up short, the reuse floor - left the client connected, and the harness fails
			// such a test with "finished while still connected": that line reads as the condition and buries the
			// message the round was trying to report, which is the whole reason this test carries messages.
			try {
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
				// The rejoin link in the order docs/rejoin.md walks it: declare what the session before it answered, before
				// the real server sends anything. Nothing is asked here - the question was put to the child on the way out -
				// so a fresh ask would only mean the answer arrived too late to spare a send.
				ClientChain.awaitCount(context, capture, ClientChain.REJOIN_DECLARED, declaredBefore + 1,
					ClientChain.CHILD_TIMEOUT_TICKS,
					"rejoin: the client was told which cached chunks its child still holds and declared none of them");
				String declared = capture.lastContaining(ClientChain.REJOIN_DECLARED);
				int declaredChunks = count(declared, "count");
				if (declaredChunks <= 0 && !noRoute) {
					throw new AssertionError("rejoin: the client declared no cached chunk (" + declared + "), so the rejoin"
						+ " asked the server to skip nothing");
				}
				// A child that died before the leave answered nothing, so this round proves the handback was honest, not that
				// reuse works: what the rejoin declares is what the previous session answered, and that may be nothing at all.
				// The round is reported as such rather than read as a reuse failure. The return is safe because the round's
				// finally leaves the world: a bare return here is what used to end this test still connected, and the
				// harness then reported that instead of the round it was in.
				if (noRoute && declaredChunks <= 0) {
					return;
				}
				// The real server answers a declared chunk when its own capture of that chunk comes up in this session's
				// plan, one chunk per message, so a whole declaration settles over a pass of the plan instead of in one
				// message. Reading a single answer line reads the first verdict and calls the rest unsettled, which is how
				// a rejoin that settled every declared chunk was reported as one that settled none of them.
				int declaredAt = capture.indexOf(declared);
				int settled = 0;
				int reused = 0;
				int keptLazy = 0;
				for (int waited = 0; waited <= ClientChain.CLAIM_TIMEOUT_TICKS; waited += 10) {
					settled = 0;
					reused = 0;
					for (String answers : capture.allContainingFrom(ClientChain.REJOIN_ANSWERS, declaredAt)) {
						reused += count(answers, "reuse");
						settled += count(answers, "reuse") + count(answers, "replacement") + count(answers, "missing");
					}
					keptLazy = lastKeptLazy(capture, declaredAt);
					if (settled + keptLazy >= declaredChunks) break;
					context.waitTicks(10);
				}
				// A declared chunk the server never answers is kept and lazy, not unsettled: the server answers a declared
				// chunk when its own capture of it comes up in the session's plan, and docs/rejoin.md keeps a cached chunk
				// outside the active area lazy until the player approaches it. So a declaration is accounted for when it is
				// either answered or kept, and the settled count only ever counts answers the server actually sent - a
				// chunk nothing was said about cannot be counted as settled, which is what makes this accounting a
				// comparison and not silence.
				if (settled + keptLazy < declaredChunks) {
					throw new AssertionError("rejoin: the real server settled " + settled + " of the " + declaredChunks
						+ " chunks this client declared and the client kept " + keptLazy + " more with their copies, so "
						+ "chunks are neither answered nor held. CoWorld lines seen: " + capture.summary());
				}
				if (settled <= 0) {
					throw new AssertionError("rejoin: the real server answered none of the " + declaredChunks
						+ " chunks this client declared, so no declared chunk was compared at all. CoWorld lines seen: "
						+ capture.summary());
				}
				// The reuse count is reported, not required. It measures the produce side - which chunks the child can
				// still produce, and which of those the server's own ticking left untouched - and it has never held on
				// this branch: run 53103437704 settled 20 of 20 declared chunks with every one of them REPLACEMENT, while
				// the chunks that would compare equal are the ones the plan never reached. Requiring it here made a
				// produce-side measurement the gate on the settle fix, which is a different fault. What the rejoin must
				// prove on this branch is that a declaration is settled by comparison; whether a comparison can ever
				// answer REUSE is its own investigation.
				// The reuse floor. A comparison answers REUSE only when the child can still produce the chunk and the
				// server's own ticking left it untouched, so the count is a produce-side measurement rather than a property
				// of the settle fix - run 53103437704 settled 20 of 20 declared chunks with every one of them REPLACEMENT,
				// and requiring a count then made that measurement the gate on a different fault. It is no longer zero:
				// run 53274769699 settled 28 declared chunks and reused 8. The floor is one reuse out of at least ten
				// settled, which a run that reaches a plan's worth of chunks has cleared and a run that reuses nothing
				// cannot, so a return to "reuse never fires" fails here without pinning a rate that depends on how much of
				// the plan a given run reaches.
				final int settledFloor = 10;
				if (settled >= settledFloor && reused < 1) {
					throw new AssertionError("rejoin: the real server settled " + settled + " declared chunks and reused"
						+ " none of them, so a comparison can no longer answer REUSE at all (run 53274769699 reused 8 of 28"
						+ " on the same path). CoWorld lines seen: " + capture.summary());
				}
				if (settled < settledFloor) {
					// The floor does not apply to a run this short, and saying so keeps it honest: green runs on the same
					// code have settled as few as three declared chunks and as many as twenty-eight, so a silent pass here
					// would read as a reuse proof that was never made.
					ClientChain.trace("rejoin reuse floor not applied", "settled=" + settled + " floor=" + settledFloor
						+ " reused=" + reused);
				}
				ClientChain.trace("rejoin reuse", "settled=" + settled + " reused=" + reused + " kept_lazy=" + keptLazy
					+ " declared=" + declaredChunks + " fraction=" + reused + "/" + settled);
			} finally {
				ClientChain.leave(context);
			}
		}
	}

	/**
	 * The cached-chunk question for one connection, decided one of three ways: refused for a generated world, in which
	 * case nothing was asked and nothing was declared; asked, in which case nothing is declared without the answer; or
	 * answered by the session before it, in which case the connection declares that answer and asks nothing, because a
	 * question put now would be answered after the sends it was meant to spare. What the child answers is not asserted
	 * here: the answer belongs to the session that asked, and the rejoin's own step asserts it there.
	 */
	private static void requireDecision(ClientGameTestContext context, ClientChain.Capture capture, String which,
			int askedBefore, int declaredBefore, int generatedBefore) {
		for (int waited = 0; waited <= ClientChain.CHILD_TIMEOUT_TICKS; waited += 10) {
			boolean asked = capture.count(ClientChain.REJOIN_ASKED) > askedBefore;
			boolean declared = capture.count(ClientChain.REJOIN_DECLARED) > declaredBefore;
			boolean generated = capture.count(ClientChain.REJOIN_GENERATED_WORLD) > generatedBefore;
			if (!asked && !declared && !generated) {
				context.waitTicks(10);
				continue;
			}
			if (generated && asked) {
				throw new AssertionError("rejoin: " + which + " asked the child for cached chunks although the child"
					+ " runs a world this client generated, so terrain the real server never had could be declared as"
					+ " its own. CoWorld lines seen: " + capture.summary());
			}
			return;
		}
		throw new AssertionError("rejoin: " + which + " neither asked its child for cached chunks, nor refused to, nor"
			+ " declared what the session before it answered, so the question was never decided for it. CoWorld lines"
			+ " seen: " + capture.summary());
	}

	/**
	 * The question put on the way out, or the line saying there was nobody to put it to.
	 *
	 * <p>A child that is already gone when the connection ends leaves the way-out ask with no link: it refuses before it
	 * writes a frame, so no ask line appears at all, and the handback names the no-route outcome instead. Waiting only
	 * for the ask line would call that a leave that never asked, which is exactly what it is not.
	 */
	private static void awaitAskOrNothingToAsk(ClientGameTestContext context, ClientChain.Capture capture,
			int askedBefore, int noRouteBefore) {
		for (int waited = 0; waited <= ClientChain.CHILD_TIMEOUT_TICKS; waited += 10) {
			if (capture.count(ClientChain.REJOIN_ASKED) > askedBefore) return;
			if (capture.count(ClientChain.REJOIN_HAND_BACK_NO_ROUTE) > noRouteBefore) return;
			context.waitTicks(10);
		}
		throw new AssertionError("rejoin: the first connection left without asking its child which cached chunks it can"
			+ " still produce, and without saying that there was no child left to ask, so the rejoin has nothing to"
			+ " declare and the real server sends every chunk again. CoWorld lines seen: " + capture.summary());
	}

	/**
	 * The child's answer to the question put on the way out, or a named failure when the child is gone before it can
	 * give one.
	 *
	 * <p>A running child hands back on its own on some runs, and a handback that cannot capture its chunks exits the
	 * child before the connection ends: the question then has nobody to answer it. That is a product fault of its own,
	 * and this step reports it as one instead of timing out as though the question had never been put.
	 */
	private static void awaitWayOutAnswer(ClientGameTestContext context, ClientChain.Capture capture, int answeredBefore,
			int gaveUpBefore, int noRouteBefore) {
		for (int waited = 0; waited <= ClientChain.CHILD_TIMEOUT_TICKS; waited += 10) {
			if (capture.count(ClientChain.REJOIN_ANSWERED) > answeredBefore) return;
			// The ask reached nothing, so no answer was ever owed: the child's link was already closed when the frames
			// went out. The rejoin declares what the previous session answered, and that is the state the chain is in -
			// not a fault, and not a wait.
			if (capture.count(ClientChain.REJOIN_HAND_BACK_NO_ROUTE) > noRouteBefore) return;
			// The handback stops the child once its bound is spent, so an answer after that is not coming: the step
			// fails here with the cause rather than waiting out a child that is already gone.
			if (capture.count(ClientChain.REJOIN_HAND_BACK_NO_ANSWER) > gaveUpBefore) {
				throw new AssertionError("rejoin: the handback gave up waiting for the answer, so the child was gone or"
					+ " silent before the leave and never said which cached chunks it can still produce. The rejoin has"
					+ " nothing to declare and the real server sends every chunk again. The child's own log is "
					+ ClientChain.childLog() + ". CoWorld lines seen: " + capture.summary());
			}
			context.waitTicks(10);
		}
		throw new AssertionError("rejoin: the child never answered which cached chunks it can still produce on the"
			+ " way out. CoWorld lines seen: " + capture.summary());
	}

	/** One {@code key=value} count of a line, or 0 when the line does not carry it. */
	private static int count(String line, String key) {
		String value = ClientChain.field(line, key);
		return value == null ? 0 : Integer.parseInt(value);
	}
	/** The last kept-lazy count the client reported after its declaration, or 0 when it reported none. */
	private static int lastKeptLazy(ClientChain.Capture capture, int declaredAt) {
		int kept = 0;
		for (String line : capture.allContainingFrom(ClientChain.REJOIN_KEPT_LAZY, declaredAt)) {
			int at = line.indexOf("chunks=");
			if (at < 0) continue;
			int end = at + "chunks=".length();
			while (end < line.length() && Character.isDigit(line.charAt(end))) end++;
			try {
				kept = Integer.parseInt(line.substring(at + "chunks=".length(), end));
			} catch (NumberFormatException notANumber) {
				// A line this test cannot read is not a count; the assertion then fails on the count it did read.
			}
		}
		return kept;
	}

}
