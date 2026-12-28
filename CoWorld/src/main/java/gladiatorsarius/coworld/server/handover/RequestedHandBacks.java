package gladiatorsarius.coworld.server.handover;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import gladiatorsarius.coworld.server.ownership.OwnershipLedger;

/**
 * The tick that acts on the hand-backs the ping monitor asked for.
 *
 * <p>The monitor samples on the network thread and can only record a session there; every reservation, offer and
 * ownership change happens on the serialized server thread, which is what this does. It is one seam on purpose: the
 * drain, the session wrapper and the per-tick attempt bound live here, so the path from a sustained high ping to the
 * first attempt is exercised by one caller and by a game test, instead of being split across the server class.
 */
public final class RequestedHandBacks {
	/** What one drain started: the sessions it acted on, and how many attempts they began between them. */
	public record Started(List<UUID> sessions, int attempts) {
		public Started {
			sessions = List.copyOf(sessions);
		}
	}

	private RequestedHandBacks() {
	}

	/**
	 * Start a hand-back for every session the monitor recorded since the last call.
	 *
	 * @param units the topology lookup, which must answer the complete component for a member
	 */
	public static Started start(OwnershipLedger ledger, HandoverCoordinator handovers, SessionHandBack.Units units,
			HandBackRequests requests, long tick, int maxAttempts) {
		Objects.requireNonNull(ledger, "ledger");
		Objects.requireNonNull(handovers, "handovers");
		Objects.requireNonNull(units, "units");
		Objects.requireNonNull(requests, "requests");
		var drained = requests.drain();
		if (drained.isEmpty()) return new Started(List.of(), 0);
		var sessions = new ArrayList<UUID>(drained.size());
		int attempts = 0;
		for (var sessionId : drained) {
			var session = new OwnershipLedger.SubServer(sessionId);
			var started = SessionHandBack.start(ledger, handovers, units, session, tick, maxAttempts);
			sessions.add(sessionId);
			attempts += started.begun();
		}
		return new Started(sessions, attempts);
	}
}
