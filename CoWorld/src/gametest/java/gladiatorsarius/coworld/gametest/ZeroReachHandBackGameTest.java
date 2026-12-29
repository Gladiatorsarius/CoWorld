package gladiatorsarius.coworld.gametest;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.SessionTpsWindows;
import gladiatorsarius.coworld.server.arbitration.TpsGuard;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.handover.HandBackRequests;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.handover.RequestedHandBacks;
import gladiatorsarius.coworld.server.handover.ZeroReachHandBacks;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;

/**
 * A session the TPS guard has taken all reach from hands its units back.
 *
 * <p>docs/client-server-bootstrap.md states that row as two halves, and this proves the second one against a real level:
 * the guard's windows shrink the session to no reach at all, that state records a hand-back request, and the tick that
 * drains requests begins the attempts that return the unit the session owns. A session that still has reach records
 * nothing, so a reduction that merely lowers the radius does not start a hand-back.
 */
public final class ZeroReachHandBackGameTest {
	private static final int MIN_TPS = CoWorldDefaults.MIN_SUBSERVER_TPS;
	private static final int WINDOW_TICKS = CoWorldDefaults.SUBSERVER_TPS_WINDOW_TICKS;
	private static final long FIVE_SECONDS = 5_000_000_000L;

	@GameTest(maxTicks = 40)
	public void aSessionWithNoReachLeftHandsItsUnitsBack(GameTestHelper helper) {
		var level = helper.getLevel();
		var origin = helper.absolutePos(new BlockPos(0, 2, 0));
		var chunkPos = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var unit = new TransferUnit(level.dimension().identifier(), Set.of(chunkPos));
		var sessions = new SessionManager(4);
		var sessionId = sessions.acceptSession(8, 1);
		var session = sessions.session(sessionId);
		var windows = new SessionTpsWindows(new TpsGuard(MIN_TPS, WINDOW_TICKS));
		var requests = new HandBackRequests();
		var ledger = new OwnershipLedger(10);
		var owner = new OwnershipLedger.SubServer(sessionId);
		var offered = new CopyOnWriteArrayList<TransferUnit>();
		var handovers = new HandoverCoordinator(ledger, offer -> true, peer -> payload -> {
			if (payload instanceof gladiatorsarius.coworld.common.protocol.HandoverPackets.Offer offer) {
				offered.add(offer.unit());
			}
		});
		commit(ledger, unit, owner, level.getGameTime());

		// One failing window is enough for a session accepted with a radius of one.
		var closed = window(windows, sessionId, 0L, 0L, 0L, FIVE_SECONDS, 0L);
		session.applyReduction(closed.reduction());
		helper.assertTrue(session.requestedRadius() == 0, "the session still has reach: " + session.requestedRadius());
		helper.assertTrue(ZeroReachHandBacks.record(ledger, sessions, List.of(closed), requests) == 1,
			"a session with no reach left recorded no hand-back request");
		helper.assertTrue(requests.waiting(), "the request is not on the queue the tick drains");

		var started = RequestedHandBacks.start(ledger, handovers, (dimension, chunk) -> unit, requests,
			level.getGameTime(), 8);

		helper.assertTrue(started.sessions().equals(List.of(sessionId)),
			"the drain did not act on the exhausted session: " + started);
		helper.assertTrue(started.attempts() == 1, "the unit was not handed back: " + started);
		helper.assertTrue(offered.size() == 2 && offered.stream().allMatch(candidate -> candidate.equals(unit)),
			"the unit was not offered to both peers: " + offered);
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void aSessionThatStillHasReachRecordsNothing(GameTestHelper helper) {
		var sessions = new SessionManager(4);
		var sessionId = sessions.acceptSession(8, 8);
		var session = sessions.session(sessionId);
		var windows = new SessionTpsWindows(new TpsGuard(MIN_TPS, WINDOW_TICKS));
		var requests = new HandBackRequests();
		var ledger = new OwnershipLedger(10);

		var closed = window(windows, sessionId, 0L, 0L, 0L, FIVE_SECONDS, 0L);
		session.applyReduction(closed.reduction());
		helper.assertTrue(session.requestedRadius() > 0, "the session lost all its reach: " + session.requestedRadius());
		helper.assertTrue(ZeroReachHandBacks.record(ledger, sessions, List.of(closed), requests) == 0,
			"a session that still has reach recorded a hand-back request");
		helper.assertTrue(!requests.waiting(), "a request was queued for a session that can still claim");
		helper.succeed();
	}

	/** One whole window for one session, the way the server tick drives it. */
	private static SessionTpsWindows.Window window(SessionTpsWindows windows, UUID sessionId, long openTick,
			long openNanos, long openCompleted, long closeNanos, long closeCompleted) {
		windows.tick(openTick, openNanos, Set.of(sessionId), id -> openCompleted);
		var closed = windows.tick(openTick + WINDOW_TICKS, closeNanos, Set.of(sessionId), id -> closeCompleted);
		if (closed.isEmpty()) throw new IllegalStateException("the window did not close");
		return closed.getFirst();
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
