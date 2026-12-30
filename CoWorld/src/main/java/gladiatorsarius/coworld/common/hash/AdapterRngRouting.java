package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;

/**
 * The per-tick RNG routing counts behind the {@code [adapter] rng routing} line docs/adapter.md's logging plan states.
 *
 * <p>Site 1 routes a scheduled block callback's draw to its chunk's own partition. A callback that reaches the draw with
 * no claim stays on vanilla's level-global source, which is what the line counts as unscoped. Both counters are guarded:
 * with debug off neither is touched, so a dispatch pays one volatile read and nothing else, and no tick allocates.
 *
 * <p>The counters are shared by the process and flushed once per level tick, on the server thread that runs that tick.
 * A server holding several levels therefore writes one line per level per tick, each naming that level's game time, and
 * a tick that routed nothing writes no line at all.
 */
public final class AdapterRngRouting {
	private static int routed;
	private static int unscoped;

	private AdapterRngRouting() {
	}

	/** One draw that went to its chunk's partition. */
	public static void routed() {
		if (!CoWorldLog.isDebugEnabled()) return;
		routed++;
	}

	/** One draw that stayed on vanilla's level-global source because no claim reached it. */
	public static void unscoped() {
		if (!CoWorldLog.isDebugEnabled()) return;
		unscoped++;
	}

	/** One level tick: write the counts if anything was routed, then start the next tick from zero. */
	public static void tick(long gameTime) {
		if (!CoWorldLog.isDebugEnabled()) return;
		if (routed == 0 && unscoped == 0) return;
		CoWorldLog.debug("[adapter] rng routing tick={} routed={} unscoped={}", gameTime, routed, unscoped);
		routed = 0;
		unscoped = 0;
	}

	/** The counts as they stand: routed first, unscoped second. */
	static int[] counts() {
		return new int[] {routed, unscoped};
	}

	static void reset() {
		routed = 0;
		unscoped = 0;
	}
}
