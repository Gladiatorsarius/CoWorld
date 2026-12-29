package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.server.arbitration.SessionTpsWindows;
import gladiatorsarius.coworld.server.arbitration.TpsGuard;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZeroReachHandBacksTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final int WINDOW_TICKS = CoWorldDefaults.SUBSERVER_TPS_WINDOW_TICKS;
	private static final long FIVE_SECONDS = 5_000_000_000L;

	private final SessionManager sessions = new SessionManager(4);
	private final OwnershipLedger ledger = new OwnershipLedger(10);
	private final HandBackRequests requests = new HandBackRequests();

	/** One whole window for one session, closed with the guard's verdict. */
	private static SessionTpsWindows.Window window(SessionTpsWindows windows, UUID sessionId, long openCompleted,
			long closeCompleted) {
		windows.tick(0L, 0L, Set.of(sessionId), id -> openCompleted);
		var closed = windows.tick(WINDOW_TICKS, FIVE_SECONDS, Set.of(sessionId), id -> closeCompleted);
		if (closed.isEmpty()) throw new IllegalStateException("the window did not close");
		return closed.getFirst();
	}

	private SessionTpsWindows windows() {
		return new SessionTpsWindows(new TpsGuard(CoWorldDefaults.MIN_SUBSERVER_TPS, WINDOW_TICKS));
	}

	@Test
	void aSessionWithNoReachLeftThatOwnsAUnitIsRecorded() {
		var sessionId = sessions.acceptSession(8, 1);
		var session = sessions.session(sessionId);
		commit(sessionId);
		var closed = window(windows(), sessionId, 0L, 0L);
		session.applyReduction(closed.reduction());

		assertEquals(1, ZeroReachHandBacks.record(ledger, sessions, List.of(closed), requests));
		assertTrue(requests.waiting());
	}

	@Test
	void aSessionThatStillHasReachRecordsNothing() {
		var sessionId = sessions.acceptSession(8, 8);
		var session = sessions.session(sessionId);
		commit(sessionId);
		var closed = window(windows(), sessionId, 0L, 0L);
		session.applyReduction(closed.reduction());

		assertEquals(0, ZeroReachHandBacks.record(ledger, sessions, List.of(closed), requests));
		assertFalse(requests.waiting());
	}

	@Test
	void aSessionWithNoReachLeftAndNothingToReturnRecordsNothing() {
		var sessionId = sessions.acceptSession(8, 1);
		var session = sessions.session(sessionId);
		var closed = window(windows(), sessionId, 0L, 0L);
		session.applyReduction(closed.reduction());

		assertEquals(0, ZeroReachHandBacks.record(ledger, sessions, List.of(closed), requests),
			"a session that owns nothing has no hand-back to start");
		assertFalse(requests.waiting());
	}

	@Test
	void aWindowForASessionThisServerDoesNotKnowRecordsNothing() {
		var closed = window(windows(), new UUID(0L, 44L), 0L, 0L);

		assertEquals(0, ZeroReachHandBacks.record(ledger, sessions, List.of(closed), requests));
		assertFalse(requests.waiting());
	}

	/** Commits one single-chunk unit to a session, so it owns something to hand back. */
	private void commit(UUID sessionId) {
		var session = new OwnershipLedger.SubServer(sessionId);
		var unit = new gladiatorsarius.coworld.common.types.TransferUnit(OVERWORLD, Set.of(new ChunkPos(1, 1)));
		var offer = ledger.offer(unit, OwnershipLedger.RealServer.INSTANCE, session, 1L).orElseThrow();
		var chunks = unit.chunks();
		var readyOnly = new OwnershipLedger.Boundary(chunks.stream().collect(
			Collectors.toMap(chunk -> chunk, chunk -> new OwnershipLedger.Frontier(0, 0))));
		var stopped = new OwnershipLedger.FinalState(chunks.stream().collect(
			Collectors.toMap(chunk -> chunk, chunk -> 1L)),
			new OwnershipLedger.Boundary(chunks.stream().collect(Collectors.toMap(chunk -> chunk,
				chunk -> new OwnershipLedger.Frontier(2, 1)))), new UUID(0, 3));
		if (!ledger.ready(offer, session, readyOnly, 1L)) throw new IllegalStateException("not ready");
		if (!ledger.requestStop(offer, true, 1L)) throw new IllegalStateException("no stop");
		if (!ledger.sourceStopped(offer, OwnershipLedger.RealServer.INSTANCE, stopped, 2L)) {
			throw new IllegalStateException("source did not stop");
		}
		if (ledger.destinationInstalled(offer, session, stopped, 3L).isEmpty()) {
			throw new IllegalStateException("destination did not install");
		}
	}
}
