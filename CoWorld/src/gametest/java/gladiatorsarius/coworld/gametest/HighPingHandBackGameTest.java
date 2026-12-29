package gladiatorsarius.coworld.gametest;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandBackRequests;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.handover.RequestedHandBacks;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;

/**
 * A sustained high ping reaches the ownership path: the request the ping monitor records on the network thread is acted
 * on by the tick that drains it, and that tick begins the attempts that return the session's unit.
 *
 * <p>This is the seam docs/handover.md describes for the overload trigger, proved against a real level so the unit the
 * trigger hands over is a real chunk of a real dimension. The network half - counting consecutive readings above
 * {@code max_ping} and resetting below it - is {@code SustainedPingCounterTest}'s job; what is proved here is that the
 * recorded request really starts a hand-back for exactly that session, once, and that a second drain with nothing
 * pending starts nothing.
 */
public final class HighPingHandBackGameTest {
	@GameTest(maxTicks = 40)
	public void aRecordedHighPingStartsTheSessionsHandBack(GameTestHelper helper) {
		var level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var chunkPos = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var dimension = level.dimension().identifier();
		var unit = new TransferUnit(dimension, Set.of(chunkPos));
		var sessionId = new UUID(0, 41);
		var session = new OwnershipLedger.SubServer(sessionId);
		var ledger = new OwnershipLedger(10);
		var offered = new CopyOnWriteArrayList<TransferUnit>();
		// The offer reaches both roles through the peers, which is the seam this test is about.
		var handovers = new HandoverCoordinator(ledger, offer -> true, owner -> payload -> {
			if (payload instanceof gladiatorsarius.coworld.common.protocol.HandoverPackets.Offer offer) {
				offered.add(offer.unit());
			}
		});
		commit(ledger, unit, session, helper.getLevel().getGameTime());

		var requests = new HandBackRequests();
		// What PingMonitor raises on the network thread once high_ping_ticks readings have been above the cap.
		requests.sustainedHighPing(sessionId, 900L, 120);
		var started = RequestedHandBacks.start(ledger, handovers, (d, chunk) -> unit, requests, 30L, 8);

		helper.assertTrue(started.sessions().equals(List.of(sessionId)), "the wrong session was acted on: "
			+ started.sessions());
		helper.assertTrue(started.attempts() == 1, "the unit was not handed back: " + started.attempts());
		helper.assertTrue(offered.size() == 2 && offered.stream().allMatch(candidate -> candidate.equals(unit)),
			"the unit was not offered to both roles: " + offered);
		helper.assertTrue(!requests.waiting(), "the request was not drained, so it would fire again next tick");

		var again = RequestedHandBacks.start(ledger, handovers, (d, chunk) -> unit, requests, 31L, 8);
		helper.assertTrue(again.sessions().isEmpty() && again.attempts() == 0,
			"a drained request started another hand-back: " + again);
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void aSessionThatOwnsNothingStartsNoAttempt(GameTestHelper helper) {
		var level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var chunkPos = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var unit = new TransferUnit(level.dimension().identifier(), Set.of(chunkPos));
		var ledger = new OwnershipLedger(10);
		var handovers = new HandoverCoordinator(ledger, offer -> true, owner -> payload -> { });
		var requests = new HandBackRequests();
		requests.sustainedHighPing(new UUID(0, 42), 900L, 120);

		var started = RequestedHandBacks.start(ledger, handovers, (d, chunk) -> unit, requests, 30L, 8);

		helper.assertTrue(started.sessions().size() == 1, "the request was not acted on at all: " + started);
		helper.assertTrue(started.attempts() == 0, "an attempt was begun for a session that owns nothing: " + started);
		helper.succeed();
	}

	/** Commits one unit to a session, from the real server at the given tick. */
	private static void commit(OwnershipLedger ledger, TransferUnit unit, OwnershipLedger.SubServer session,
			long tick) {
		var out = ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, session, tick).orElseThrow();
		var chunks = unit.chunks();
		var readyOnly = new OwnershipLedger.Boundary(chunks.stream().collect(
			Collectors.toMap(chunk -> chunk, chunk -> new OwnershipLedger.Frontier(0, 0))));
		var stoppedOnly = new OwnershipLedger.FinalState(chunks.stream().collect(
			Collectors.toMap(chunk -> chunk, chunk -> 1L)),
			new OwnershipLedger.Boundary(chunks.stream().collect(Collectors.toMap(chunk -> chunk,
				chunk -> new OwnershipLedger.Frontier(2, 1)))), new UUID(0, 3));
		if (!ledger.ready(out, session, readyOnly, tick)) throw new IllegalStateException("not ready");
		if (!ledger.requestStop(out, true, tick)) throw new IllegalStateException("no stop");
		if (!ledger.sourceStopped(out, OwnershipLedger.RealServer.INSTANCE, stoppedOnly, tick + 1)) {
			throw new IllegalStateException("source did not stop");
		}
		if (ledger.destinationInstalled(out, session, stoppedOnly, tick + 2).isEmpty()) {
			throw new IllegalStateException("destination did not install");
		}
	}
}
