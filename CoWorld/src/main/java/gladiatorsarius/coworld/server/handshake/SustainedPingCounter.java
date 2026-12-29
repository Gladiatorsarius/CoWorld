package gladiatorsarius.coworld.server.handshake;

/**
 * The post-Accept high-ping counter from configs.md, {@code high_ping_ticks}.
 *
 * <p>It counts real-server ticks of consecutive ping above {@code max_ping}. Each completed sample above
 * the cap adds one sample interval; a sample at or below the cap resets the count. With the default
 * 100 ticks and a one-second sample interval, five consecutive high samples reach the threshold.
 */
public final class SustainedPingCounter {
	private final int maxPing;
	private final int thresholdTicks;
	private final int sampleIntervalTicks;
	private volatile int ticksAbove;
	private volatile int samples;

	public SustainedPingCounter(int maxPing, int thresholdTicks, int sampleIntervalTicks) {
		if (maxPing < 0 || thresholdTicks <= 0 || sampleIntervalTicks <= 0) {
			throw new IllegalArgumentException("invalid sustained ping counter");
		}
		this.maxPing = maxPing;
		this.thresholdTicks = thresholdTicks;
		this.sampleIntervalTicks = sampleIntervalTicks;
	}

	/**
	 * Records one completed sample. Returns true only for the sample that reaches the threshold, so a
	 * caller requests hand-back once per stretch of high ping rather than on every later sample.
	 */
	public boolean record(long rttMillis) {
		samples++;
		if (rttMillis <= maxPing) {
			ticksAbove = 0;
			return false;
		}
		int previous = ticksAbove;
		ticksAbove = (int) Math.min((long) thresholdTicks, (long) ticksAbove + sampleIntervalTicks);
		return previous < thresholdTicks && ticksAbove >= thresholdTicks;
	}

	public int ticksAbove() {
		return ticksAbove;
	}

	/** How many completed samples this counter has seen, which is what makes a clear count evidence of a clear ping. */
	public int samples() {
		return samples;
	}

	public int thresholdTicks() {
		return thresholdTicks;
	}

	public void reset() {
		ticksAbove = 0;
	}
}
