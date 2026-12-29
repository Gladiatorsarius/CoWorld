package gladiatorsarius.coworld.server.handshake;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Accepted offloading sessions: the capacity counter, each session's accepted simulation distance and
 * requested ownership radius, and the last accepted simulation-distance update sequence.
 *
 * <p>An update is bound to the active session and must advance that session's sequence. A rejected
 * update changes nothing, so a replayed, stale or malformed update can never alter the radius.
 */
public final class SessionManager {
	private final int maxSubServers;
	private final AtomicInteger reservedSlots = new AtomicInteger();
	private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

	public enum UpdateResult {
		ACCEPTED,
		UNKNOWN_SESSION,
		STALE_SEQUENCE,
		OUT_OF_RANGE
	}

	/** One live accepted session. Mutated under its own monitor; read by the ownership path later. */
	public static final class Session {
		private int simulationDistance;
		private int nominalRadius;
		private int reduction;
		private long lastUpdateSequence;
		private long childStateSequence;
		private boolean childRunning;

		private Session(int simulationDistance, int nominalRadius) {
			this.simulationDistance = simulationDistance;
			this.nominalRadius = nominalRadius;
		}

		public synchronized int simulationDistance() {
			return simulationDistance;
		}

		/**
		 * Whether the client has attested that this session's sub-server child is running. Absent means not running: a
		 * session that never reports one claims nothing, and a child that stopped stops being a claim destination.
		 */
		public synchronized boolean childRunning() {
			return childRunning;
		}

		/**
		 * Applies one child attestation. A report that does not advance the session's own sequence changes nothing, so a
		 * replayed or reordered report cannot revive a child that already stopped.
		 *
		 * @return whether the report was applied
		 */
		public synchronized boolean childState(long sequence, boolean running) {
			if (sequence <= childStateSequence) return false;
			childStateSequence = sequence;
			childRunning = running;
			return true;
		}
		/** The effective ownership radius: what the accepted distances name, less the TPS guard's reduction. */
		public synchronized int requestedRadius() {
			return Math.max(0, nominalRadius - reduction);
		}

		/** The radius the accepted distances name, before any reduction. */
		public synchronized int nominalRadius() {
			return nominalRadius;
		}

		/** The radius reduction accumulated over this session's failed TPS windows; zero for a fresh session. */
		public synchronized int reduction() {
			return reduction;
		}

		/**
		 * Applies one window's reduction. It only ever grows: a window that met the minimum sub-server TPS does not
		 * give radius back, and changing either distance does not clear it (configs.md). A new accepted session starts
		 * at zero, because the reduction is session-local.
		 *
		 * @return the reduction the session holds now
		 */
		public synchronized int applyReduction(int reduction) {
			if (reduction < 0) throw new IllegalArgumentException("negative radius reduction");
			this.reduction = Math.max(this.reduction, reduction);
			return this.reduction;
		}

		public synchronized long lastUpdateSequence() {
			return lastUpdateSequence;
		}
	}

	public SessionManager(int maxSubServers) {
		this.maxSubServers = maxSubServers;
	}

	private boolean reserveCapacity() {
		int current;
		do {
			current = reservedSlots.get();
			if (current >= maxSubServers) return false;
		} while (!reservedSlots.compareAndSet(current, current + 1));
		return true;
	}

	public UUID acceptSession(int simulationDistance, int requestedRadius) {
		if (!reserveCapacity()) return null;
		UUID sessionId = UUID.randomUUID();
		sessions.put(sessionId, new Session(simulationDistance, requestedRadius));
		return sessionId;
	}

	/** Ends a session and returns its capacity slot. An unknown or already-ended session is a no-op. */
	public void endSession(UUID sessionId) {
		if (sessionId == null) return;
		if (sessions.remove(sessionId) == null) return;
		reservedSlots.updateAndGet(current -> Math.max(0, current - 1));
	}

	public Session session(UUID sessionId) {
		return sessionId == null ? null : sessions.get(sessionId);
	}

	/**
	 * Applies one simulation-distance update to the session it names. The sequence advances only when the
	 * update is accepted, so a refused update leaves the session exactly as it was.
	 */
	public UpdateResult applySimulationDistance(UUID sessionId, long simulationDistance, long sequence,
												int maxOwnershipRadius) {
		Session session = session(sessionId);
		if (session == null) return UpdateResult.UNKNOWN_SESSION;
		if (simulationDistance < 0 || simulationDistance > Integer.MAX_VALUE) {
			return UpdateResult.OUT_OF_RANGE;
		}
		synchronized (session) {
			if (Long.compareUnsigned(sequence, session.lastUpdateSequence) <= 0) {
				return UpdateResult.STALE_SEQUENCE;
			}
			session.lastUpdateSequence = sequence;
			session.simulationDistance = (int) simulationDistance;
			session.nominalRadius = (int) Math.min(simulationDistance, maxOwnershipRadius);
			return UpdateResult.ACCEPTED;
		}
	}

	public int reservedSlots() {
		return reservedSlots.get();
	}
}
