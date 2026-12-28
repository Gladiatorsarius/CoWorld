package gladiatorsarius.coworld.server.arbitration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * One non-overlapping TPS window per session ({@code docs/configs.md} {@code min_subserver_tps} and
 * {@code subserver_tps_window_ticks}).
 *
 * <p>A window measures completed sub-server ticks over its own real elapsed time, never over an assumed five
 * seconds: the caller supplies the newest completed tick the session has installed, and the window divides the
 * advance by the wall-clock time it actually took. {@link TpsGuard} turns that sample into a radius reduction,
 * which only ever grows. The reduction is session-local, so a new accepted session starts again at zero.
 *
 * <p>A session seen for the first time opens a window instead of being measured, a session that holds no lane is
 * forgotten, and a window that skipped past its exact length (a stalled tick loop) is restarted rather than
 * sampled, because the guard's sample has to describe the window it claims. Nothing here changes ownership or
 * transfers a chunk: a reduction only lowers the radius the session may claim next.
 *
 * <p>Server thread only, like the guard and the lanes it reads.
 */
public final class SessionTpsWindows {
	/** The newest completed sub-server tick a session has installed, or -1 when it holds no lane. */
	@FunctionalInterface
	public interface CompletedTicks {
		long completedTick(UUID sessionId);
	}

	/** One window that closed: what it measured and the reduction the session holds afterwards. */
	public record Window(UUID sessionId, int reduction, boolean failed, long completedTicks, long elapsedNanos) {
		public Window {
			Objects.requireNonNull(sessionId, "session");
			if (reduction < 0 || completedTicks < 0 || elapsedNanos < 0) {
				throw new IllegalArgumentException("invalid TPS window");
			}
		}

		/** Whether this window added a chunk of reduction, which is what a caller logs at debug. */
		public boolean reduced() {
			return failed;
		}
	}

	private record Open(long startTick, long startNanos, long startCompleted) {}

	private final TpsGuard guard;
	private final Map<UUID, Open> windows = new LinkedHashMap<>();
	private final Map<UUID, Integer> reductions = new LinkedHashMap<>();

	public SessionTpsWindows(TpsGuard guard) {
		this.guard = Objects.requireNonNull(guard, "guard");
	}

	/**
	 * Age every window by one server tick and answer the windows that closed. {@code sessions} is every session
	 * that holds a lane this tick; a session that dropped out is forgotten, so a later one starts a fresh window.
	 */
	public List<Window> tick(long serverTick, long nowNanos, Set<UUID> sessions, CompletedTicks completed) {
		Objects.requireNonNull(sessions, "sessions");
		Objects.requireNonNull(completed, "completed");
		windows.keySet().retainAll(sessions);
		reductions.keySet().retainAll(sessions);
		if (sessions.isEmpty()) return List.of();
		var closed = new ArrayList<Window>();
		for (var session : sessions) {
			long installed = completed.completedTick(session);
			if (installed < 0) {
				windows.remove(session);
				continue;
			}
			var open = windows.get(session);
			if (open == null) {
				windows.put(session, new Open(serverTick, nowNanos, installed));
				continue;
			}
			long realTicks = serverTick - open.startTick();
			if (realTicks < guard.windowTicks()) continue;
			long elapsed = nowNanos - open.startNanos();
			windows.put(session, new Open(serverTick, nowNanos, installed));
			if (realTicks > guard.windowTicks() || elapsed <= 0) continue;
			long measured = Math.max(0L, installed - open.startCompleted());
			int previous = reductions.getOrDefault(session, 0);
			int reduction = guard.reductionAfterSample(previous, (int) realTicks, elapsed, measured);
			reductions.put(session, reduction);
			closed.add(new Window(session, reduction, reduction > previous, measured, elapsed));
		}
		return List.copyOf(closed);
	}

	/** The reduction this session holds, or zero when it has not failed a window. */
	public int reduction(UUID sessionId) {
		return reductions.getOrDefault(sessionId, 0);
	}

	/** Whether this session has a window open, which it gets from the first tick it is seen on. */
	public boolean measuring(UUID sessionId) {
		return windows.containsKey(sessionId);
	}

	/** Forget every window, when the server stops. */
	public void clear() {
		windows.clear();
		reductions.clear();
	}
}
