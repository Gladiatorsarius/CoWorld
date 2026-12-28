package gladiatorsarius.coworld.server.subserver;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * How long the real server waits before it offers work to a session whose child reported a failure.
 *
 * <p>A child that fails an install stops, the client reports it, and the real server reclaims that session's chunks
 * at the next generation. The report does not name the chunk, so the real server cannot know which one to keep back,
 * and a chunk that fails to install the same way every time would otherwise be offered again as soon as it is
 * reclaimed: offer, install, fail, report, reclaim, offer. The cooldown breaks that loop for the session instead: the
 * first failure holds offers back for {@link #BASE_TICKS}, and each further failure doubles the wait up to
 * {@link #CAP_TICKS}, so a chunk that cannot be installed costs a handful of attempts rather than one per tick.
 *
 * <p>A session that has reported nothing for {@link #HEALTHY_TICKS} starts again from the base delay, and a
 * reconnecting player is a new session id, which has no history here at all. Server thread only.
 */
public final class SubServerFailureCooldown {
	/** The wait after the first failure. */
	public static final long BASE_TICKS = 200;
	/** The longest wait a session can reach, however many failures it reports. */
	public static final long CAP_TICKS = 2_400;
	/** How long a session must go without a failure before its count starts over. */
	public static final long HEALTHY_TICKS = 1_200;

	private record Entry(int failures, long lastFailureTick) {
	}

	private final Map<UUID, Entry> entries = new HashMap<>();

	/**
	 * Record one reported failure and return the tick from which this session may be offered work again.
	 */
	public synchronized long recordFailure(UUID session, long now) {
		Objects.requireNonNull(session, "session");
		var previous = entries.get(session);
		int failures = previous == null ? 1 : previous.failures() + 1;
		var entry = new Entry(failures, now);
		entries.put(session, entry);
		return entry.lastFailureTick() + delay(failures);
	}

	/** Whether this session may be offered work at this tick. */
	public synchronized boolean allows(UUID session, long now) {
		Objects.requireNonNull(session, "session");
		var entry = entries.get(session);
		if (entry == null) return true;
		if (now - entry.lastFailureTick() >= HEALTHY_TICKS) {
			// A session that has run without reporting anything for this long is healthy again.
			entries.remove(session);
			return true;
		}
		return now >= entry.lastFailureTick() + delay(entry.failures());
	}

	/** How many failures this session has reported since it was last healthy, for a log or a test. */
	public synchronized int failures(UUID session) {
		var entry = entries.get(session);
		return entry == null ? 0 : entry.failures();
	}

	/** Forget a session, for a disconnect that ends it rather than a healthy period. */
	public synchronized void forget(UUID session) {
		entries.remove(session);
	}

	private static long delay(int failures) {
		// Doubling from the base, never past the cap; the shift is bounded so a long-lived session cannot overflow it.
		int doublings = Math.min(failures - 1, 16);
		return Math.min(CAP_TICKS, BASE_TICKS << doublings);
	}
}
