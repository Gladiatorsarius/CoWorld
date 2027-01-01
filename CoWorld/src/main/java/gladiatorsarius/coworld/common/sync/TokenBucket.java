package gladiatorsarius.coworld.common.sync;

import java.util.function.LongSupplier;

/**
 * Per-client sync speed limit: capacity and initial balance are the limit, refill is the limit per
 * elapsed monotonic second with fractional credit kept, and bytes are debited before transmission.
 * A zero limit means the configured no-throttle mode.
 */
public final class TokenBucket {
	private final long limit;
	private final LongSupplier nanoTime;
	private double credit;
	private long lastNanos;

	public TokenBucket(long limit, LongSupplier nanoTime) {
		if (limit < 0) {
			throw new IllegalArgumentException("negative speed limit");
		}
		this.limit = limit;
		this.nanoTime = nanoTime;
		this.credit = limit;
		this.lastNanos = nanoTime.getAsLong();
	}

	public long limit() {
		return limit;
	}

	public synchronized int take(int requested) {
		if (requested < 0) {
			throw new IllegalArgumentException("negative request");
		}
		if (limit == 0) {
			return requested;
		}
		refill();
		int granted = (int) Math.min(requested, Math.floor(credit));
		if (grantedNothing(granted)) {
			return 0;
		}
		credit -= granted;
		return granted;
	}

	/**
	 * Grants the whole request or nothing, so a caller can pay for a packet at send time without
	 * spending credit on a part it cannot transmit yet.
	 */
	public synchronized boolean tryTake(int requested) {
		if (requested < 0) {
			throw new IllegalArgumentException("negative request");
		}
		if (limit == 0) {
			return true;
		}
		refill();
		if (credit < requested) {
			return false;
		}
		credit -= requested;
		return true;
	}

	/**
	 * Gives back credit a caller took but did not spend, so an answer that filled less than its allowance does not
	 * lose it. The balance never rises above the limit: one second of allowance is all the bucket holds.
	 */
	public synchronized void refund(long bytes) {
		if (bytes < 0) {
			throw new IllegalArgumentException("negative refund");
		}
		if (limit == 0 || bytes == 0) {
			return;
		}
		refill();
		credit = Math.min((double) limit, credit + (double) bytes);
	}

	/**
	 * A grant of nothing: the balance is untouched and the caller is handed zero either way, so the arm at the
	 * boundary and the one past it are the same decision.
	 */
	private static boolean grantedNothing(int granted) {
		return granted <= 0;
	}

	/** An elapsed count of zero adds no credit and rewrites the timestamp with the value it already holds. */
	private static boolean clockAdvanced(long elapsed) {
		return elapsed > 0;
	}

	private void refill() {
		long now = nanoTime.getAsLong();
		long elapsed = now - lastNanos;
		if (clockAdvanced(elapsed)) {
			credit = Math.min((double) limit, credit + (double) limit * (double) elapsed / 1_000_000_000d);
			lastNanos = now;
		}
	}

	public synchronized double credit() {
		return credit;
	}
}
