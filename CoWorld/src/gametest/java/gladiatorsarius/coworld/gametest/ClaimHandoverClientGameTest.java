package gladiatorsarius.coworld.gametest;

import java.util.List;

import gladiatorsarius.coworld.gametest.support.ClientChain;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The post-offer chain: a claim round adopts a unit for this session, the offer reaches this client's child, and the
 * child prepares it, answers readiness, follows the source's results, attests the installation, takes the commit and
 * then simulates the unit. This child is the destination, so it is never stopped: docs/handover.md sends the stop to
 * the source and gives the destination the final marker and the unit its own offer named. The proof is the child's own line for each link, which the client forwards into
 * its log and which also sits in the child's own log file.
 *
 * <p>One wait per link, in the order the transfer walks them, so a red run names the link that broke instead of only
 * the last one it did not reach. Nothing about a committed unit is visible to the client itself: the commit is relayed
 * to the child and the client only carries it, which is why every assertion here reads the child's line.
 *
 * <p>What this does not prove is the abort path on its own. An aborted attempt leaves nothing for a later one to
 * inherit, and the only place that shows is a run in which an attempt really aborts and a later one still commits,
 * which this test asserts when it sees one rather than forcing it: forcing an abort would need a server configured to
 * time the attempt out, which is a different run.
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
			// The offer authorized preparation, and the first thing preparation leaves is an installed snapshot. Its
			// absence here is the offer never reaching the child, which is why the message names that rather than the
			// child's own install.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_SNAPSHOT_INSTALLED),
				List.of(ClientChain.CHILD_LAUNCH_FAILED, ClientChain.LAUNCH_REFUSED),
				List.of(ClientChain.SNAPSHOT_REFUSED), ClientChain.CLAIM_TIMEOUT_TICKS,
				"prepare: no unit was ever offered to this child, or it refused every snapshot of one, so nothing was"
					+ " prepared and there is nothing to be ready for");
			// Readiness is the destination's first answer: every member of the offered unit installed here. Without it
			// the real server has no reason to stop the source, so the whole rest of the chain stays silent.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_READY), ClientChain.CLAIM_TIMEOUT_TICKS,
				"ready: the child installed a snapshot of the offered unit but never answered readiness for it, so the"
					+ " real server never had a destination that said it was prepared");
			// This child prepared the unit, so it is the destination, and docs/handover.md sends the stop to the source:
			// "A destination child never receives one - the real server sends the stop to the source" (the same words
			// are on SubServerOwnership.committed). The unit this child commits is the one its own offer named, which is
			// why waiting for a stop here would wait for a message the design never sends. What the destination does
			// receive after the source stops is the final marker naming the tick M and the state it left.
			// Readiness only says a snapshot is here. What the installation is attested against is the source's state
			// through M, which travels as relayed cycles: a child that applied none of them cannot attest it.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_CATCH_UP),
				ClientChain.CLAIM_TIMEOUT_TICKS,
				"catch-up: the child never applied a cycle of the source's results, so its copy of the unit cannot carry"
					+ " the state the stop asks it to attest");
			// The final marker names the stop tick and the state it left. A destination child that never heard it has
			// nothing to compare its copy against, however much of the source's state it applied.
			ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_FINAL_MARKER),
				ClientChain.CLAIM_TIMEOUT_TICKS,
				"final marker: the source's stop tick never reached the child, so it never compared the unit it holds"
					+ " with the state the stop left");
			String installed = ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_INSTALLED),
				ClientChain.CLAIM_TIMEOUT_TICKS,
				"installed: the child held the unit at the stop's state but never attested the installation, so the"
					+ " real server had nothing to commit on");
			String installedAttempt = ClientChain.field(installed, "attempt");
			if (installedAttempt == null) {
				throw new AssertionError("installed: the child's installation line names no attempt, so no commit can be"
					+ " held to it. The line was: " + installed);
			}
			// The commit is the only place the unit becomes this child's. It has to name the attempt the child
			// attested an installation for: a commit for another attempt would be a state this child never had.
			String commit = ClientChain.awaitChildLine(context, capture, List.of(ClientChain.CHILD_COMMIT),
				ClientChain.CLAIM_TIMEOUT_TICKS,
				"commit: the real server never committed the unit to this child, so it owns nothing it prepared and"
					+ " the chain stops at the installation");
			String committedAttempt = ClientChain.field(commit, "attempt");
			if (!installedAttempt.equals(committedAttempt)) {
				throw new AssertionError("commit: the commit names attempt " + committedAttempt + " but the child's"
					+ " installation was attested for attempt " + installedAttempt + ", so the unit committed is not the"
					+ " unit this child attested. The lines were: " + installed + " / " + commit);
			}
			String owned = ClientChain.field(commit, "owned");
			if (owned == null || Integer.parseInt(owned) <= 0) {
				throw new AssertionError("commit: the commit for attempt " + committedAttempt + " left this child owning"
					+ " no unit (owned=" + owned + "), so the ownership it was sent did not land. The line was: "
					+ commit);
			}
			// An attempt that aborted before this one left the child nothing to inherit: the offer it was made is
			// retired, and the unit is only offered again because the abort released it. A commit for the same attempt
			// an abort named would be the opposite - a hold that outlived its attempt.
			String abort = capture.firstContaining(ClientChain.CHILD_ABORT);
			if (abort != null) {
				String abortedAttempt = ClientChain.field(abort, "attempt");
				if (installedAttempt.equals(abortedAttempt) || committedAttempt.equals(abortedAttempt)) {
					throw new AssertionError("abort: attempt " + abortedAttempt + " was aborted on this child and then"
						+ " attested or committed, so the abort did not release the hold it took. The lines were: "
						+ abort + " / " + commit);
				}
			}
			// A committed unit is a simulation this child runs, not state it stores: the chunks it owns are forced and
			// tracked, so its own driver publishes their completed cycles. A cycle the child produced before the commit
			// is the unit still only being prepared, which is why this waits for one after the commit.
			ClientChain.awaitChildLineAfter(context, capture, ClientChain.CHILD_CYCLE_SENT, commit,
				ClientChain.CLAIM_TIMEOUT_TICKS,
				"simulation: the child took the unit at the commit and never published a completed cycle after it, so it"
					+ " holds the chunks without simulating them");
			ClientChain.leave(context);
		}
	}
}
