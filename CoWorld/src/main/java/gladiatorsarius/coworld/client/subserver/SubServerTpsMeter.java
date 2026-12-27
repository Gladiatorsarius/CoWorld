package gladiatorsarius.coworld.client.subserver;

import java.util.Optional;

/**
 * Completed sub-server ticks per actual elapsed second over non-overlapping windows
 * ({@code docs/configs.md}, {@code min_subserver_tps} / {@code subserver_tps_window_ticks}).
 *
 * <p>It measures only. The TPS guard that turns a failed window into session-local radius reduction
 * belongs to the ownership lane, and this meter neither reduces a radius nor authorizes ticking.
 */
public final class SubServerTpsMeter {
	private final int windowTicks;
	private int completed;
	private boolean opened;
	private long windowStartNanos;

	public SubServerTpsMeter(int windowTicks) {
		if (windowTicks <= 0) {
			throw new IllegalArgumentException("window ticks must be positive");
		}
		this.windowTicks = windowTicks;
	}

	/**
	 * One completed sub-server tick. Returns the window's sample when that tick closed the window.
	 * The first tick of a window only stamps its start, so the window measures the elapsed time of
	 * the ticks it counts instead of starting its clock on the first of them.
	 */
	public Optional<Sample> tick(long nowNanos) {
		if (!opened) {
			opened = true;
			windowStartNanos = nowNanos;
			return Optional.empty();
		}
		completed++;
		if (completed < windowTicks) {
			return Optional.empty();
		}
		long elapsed = nowNanos - windowStartNanos;
		Sample sample = new Sample(completed, elapsed, elapsed > 0
			? (int) Math.min(Integer.MAX_VALUE, completed * 1_000_000_000L / elapsed) : 0);
		completed = 0;
		windowStartNanos = nowNanos;
		return Optional.of(sample);
	}

	public record Sample(int completedTicks, long elapsedNanos, int ticksPerSecond) {
	}
}
