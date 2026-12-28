package gladiatorsarius.coworld.server.handover;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Hand-back requests raised off the server thread, waiting for the tick that acts on them.
 *
 * <p>The ping monitor samples on the network thread, so its request cannot touch the ledger or the coordinator there.
 * It only records the session; the server tick drains the requests and starts the hand-backs, which keeps every
 * ownership change on one serialized thread. One session is recorded once however many samples trip the threshold,
 * and the drain empties the queue so a repeated request cannot pile up.
 */
public final class HandBackRequests {
	private final Set<UUID> pending = new LinkedHashSet<>();

	/** One sustained-high-ping event, from any thread. */
	public void sustainedHighPing(UUID sessionId, long rttMillis, int ticksAbove) {
		if (sessionId == null) return;
		synchronized (pending) {
			pending.add(sessionId);
		}
	}

	/**
	 * The TPS guard took this session's whole reach away, so its units have to go back. Recorded on the same queue as a
	 * sustained high ping, because the tick that acts on one is the tick that acts on the other.
	 */
	public void noReach(UUID sessionId) {
		if (sessionId == null) return;
		synchronized (pending) {
			pending.add(sessionId);
		}
	}

	/** Take every request recorded so far, for the tick that starts the hand-backs. */
	public List<UUID> drain() {
		synchronized (pending) {
			if (pending.isEmpty()) return List.of();
			var drained = new ArrayList<>(pending);
			pending.clear();
			return List.copyOf(drained);
		}
	}

	/** Whether a request is waiting. */
	public boolean waiting() {
		synchronized (pending) {
			return !pending.isEmpty();
		}
	}

	/** Forget everything, when the server stops. */
	public void clear() {
		synchronized (pending) {
			pending.clear();
		}
	}

	/** The sessions waiting, without draining them, for a caller that reports state. */
	public Set<UUID> waitingSessions() {
		synchronized (pending) {
			return Set.copyOf(pending);
		}
	}
}
