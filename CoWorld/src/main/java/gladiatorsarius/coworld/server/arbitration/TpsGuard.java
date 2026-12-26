package gladiatorsarius.coworld.server.arbitration;

/** Session-local radius reduction policy, without sampling a clock or changing ownership. */
public record TpsGuard(int minimumTps, int windowTicks) {
	private static final long NANOS_PER_SECOND = 1_000_000_000L;

	public TpsGuard {
		if (minimumTps < 0 || windowTicks <= 0) throw new IllegalArgumentException("invalid TPS guard settings");
	}

	/**
	 * Supply deltas since the current non-overlapping window began. Start a new window after the exact
	 * real-server tick boundary is evaluated; keep the reduction across windows until a new session.
	 */
	public int reductionAfterSample(int reduction, int realServerTicks, long elapsedNanos, long completedSubServerTicks) {
		if (reduction < 0 || realServerTicks < 0 || realServerTicks > windowTicks || elapsedNanos < 0 || completedSubServerTicks < 0) {
			throw new IllegalArgumentException("invalid TPS sample");
		}
		if (realServerTicks < windowTicks) return reduction;
		if (elapsedNanos == 0) throw new IllegalArgumentException("complete TPS window without elapsed time");
		if (reduction == Integer.MAX_VALUE) return reduction;

		// Compare ticks * nanos/second with TPS * elapsed nanos, without rounding or overflowing.
		int high = Long.compare(Math.multiplyHigh(completedSubServerTicks, NANOS_PER_SECOND),
			Math.multiplyHigh(minimumTps, elapsedNanos));
		boolean below = high < 0 || (high == 0 && Long.compareUnsigned(completedSubServerTicks * NANOS_PER_SECOND,
			minimumTps * elapsedNanos) < 0);
		return below ? reduction + 1 : reduction;
	}

	public static int effectiveRadius(int simulationDistance, int maxRadius, int reduction) {
		if (simulationDistance < 0 || maxRadius < 0 || reduction < 0) throw new IllegalArgumentException("negative radius input");
		return Math.max(0, Math.min(simulationDistance, maxRadius) - reduction);
	}
}
