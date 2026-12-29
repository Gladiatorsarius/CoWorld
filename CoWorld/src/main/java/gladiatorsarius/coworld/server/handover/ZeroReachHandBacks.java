package gladiatorsarius.coworld.server.handover;

import java.util.List;
import java.util.Objects;

import gladiatorsarius.coworld.server.arbitration.SessionTpsWindows;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;

/**
 * What a session does when the TPS guard has taken its whole reach away.
 *
 * <p>{@code docs/client-server-bootstrap.md} states the TPS guard row as: a session that cannot keep up loses reach, and
 * a session with no reach left hands its units back. The first half is {@code SessionTpsWindows} and {@code TpsGuard}
 * shrinking {@code SessionManager.Session.requestedRadius()}, and {@code LiveClaimFacts} then refuses to let it claim.
 * The second half is this: a reduction that reaches zero is a request for the session's units to go back, raised on the
 * same queue the ping trigger uses so the server tick starts it with the same per-tick bound.
 *
 * <p>A session that owns no chunk is not recorded: a window closing with no reach left says what the session may
 * claim next, and a session with nothing to return would only cost a drain that finds no unit.
 *
 * <p>It records, it does not move anything: the drain, the reservation and the offers stay on the server thread in
 * {@link RequestedHandBacks}. A session that still has reach records nothing, and a session that is already at zero
 * records again on every window that closes while it owns something, which is what makes the hand-back converge instead
 * of stopping after one bounded batch.
 */
public final class ZeroReachHandBacks {
	private ZeroReachHandBacks() {
	}

	/**
	 * Record a hand-back request for every session whose window closed with no reach left.
	 *
	 * @return how many sessions were recorded
	 */
	public static int record(OwnershipLedger ledger, SessionManager sessions, List<SessionTpsWindows.Window> closed,
			HandBackRequests requests) {
		Objects.requireNonNull(ledger, "ledger");
		Objects.requireNonNull(sessions, "sessions");
		Objects.requireNonNull(closed, "closed");
		Objects.requireNonNull(requests, "requests");
		int recorded = 0;
		for (var window : closed) {
			var session = sessions.session(window.sessionId());
			if (session == null) continue;
			if (session.requestedRadius() > 0) continue;
			if (ledger.ownedChunks(new OwnershipLedger.SubServer(window.sessionId())).isEmpty()) continue;
			requests.noReach(window.sessionId());
			recorded++;
		}
		return recorded;
	}
}
