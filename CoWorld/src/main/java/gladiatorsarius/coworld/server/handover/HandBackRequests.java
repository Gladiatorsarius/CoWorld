package gladiatorsarius.coworld.server.handover;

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
 *
 * <p>A hand-back is bounded per tick, so a session that owns more units than one tick may begin is queued again
 * through {@link #continues} until it has nothing left to begin. That is the same queue and the same drain, so the
 * continuation costs one entry and no second path into the ownership code.
 */
public final class HandBackRequests {
	private final Set<UUID> pending = new LinkedHashSet<>();
	/** Hand-backs already under way that still have units to begin on a later tick. */
	private final Set<UUID> continuing = new LinkedHashSet<>();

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

	/** Keep this session's hand-back going on the next tick: it still has units to begin. */
	public void continues(UUID sessionId) {
		if (sessionId == null) return;
		synchronized (pending) {
			continuing.add(sessionId);
		}
	}

	/**
	 * Take every request to act on this tick: the fresh ones and the hand-backs still in progress, each session once.
	 * A session a trigger named again while its hand-back was still going is one session, not two: acting on it twice
	 * in one tick would spend the per-tick bound twice.
	 */
	public List<UUID> drain() {
		synchronized (pending) {
			if (pending.isEmpty() && continuing.isEmpty()) return List.of();
			var drained = new LinkedHashSet<UUID>(pending.size() + continuing.size());
			drained.addAll(pending);
			drained.addAll(continuing);
			pending.clear();
			continuing.clear();
			return List.copyOf(drained);
		}
	}

	/** Whether a fresh request is waiting. A hand-back still in progress is not a request. */
	public boolean waiting() {
		synchronized (pending) {
			return !pending.isEmpty();
		}
	}

	/** Forget everything, when the server stops. */
	public void clear() {
		synchronized (pending) {
			pending.clear();
			continuing.clear();
		}
	}

	/** The sessions waiting, without draining them, for a caller that reports state. */
	public Set<UUID> waitingSessions() {
		synchronized (pending) {
			return Set.copyOf(pending);
		}
	}
}
