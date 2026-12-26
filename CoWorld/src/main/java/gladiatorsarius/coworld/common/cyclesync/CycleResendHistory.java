package gladiatorsarius.coworld.common.cyclesync;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

/** One producing session's whole encoded batches. An absent range means send a complete snapshot. */
public final class CycleResendHistory {
	public static final int DEFAULT_HISTORY_TICKS = 200;
	public static final long DEFAULT_HISTORY_BYTES = 64_000_000;

	public static final class Batch {
		private final long sequence;
		private final byte[] encoded;
		private final long accountedBytes;
		private final long retainedAt;

		private Batch(long sequence, byte[] encoded, long accountedBytes, long retainedAt) {
			this.sequence = sequence;
			this.encoded = encoded.clone();
			this.accountedBytes = accountedBytes;
			this.retainedAt = retainedAt;
		}

		public long sequence() { return sequence; }
		public byte[] encoded() { return encoded.clone(); }
	}

	private final long maxAge;
	private final long maxBytes;
	private final TreeMap<Long, Batch> retained = new TreeMap<>();
	private long bytes;
	private long latestSequence;
	private long serverTick;

	public CycleResendHistory(long maxAge, long maxBytes) {
		if (maxAge < 1 || maxBytes < 1) throw new IllegalArgumentException("non-positive history limit");
		this.maxAge = maxAge;
		this.maxBytes = maxBytes;
	}

	/** Call with complete batches in cycle order. Account for encoded bytes and resend bookkeeping. */
	public boolean retain(long sequence, byte[] encoded, long accountedBytes, long realTick) {
		if (sequence < 1 || encoded.length == 0 || accountedBytes < encoded.length) throw new IllegalArgumentException("invalid batch");
		advanceClock(realTick);
		if (sequence <= latestSequence) return false;
		latestSequence = sequence;
		if (accountedBytes > maxBytes) return false;
		while (accountedBytes > maxBytes - bytes) evictOldest();
		retained.put(sequence, new Batch(sequence, encoded, accountedBytes, serverTick));
		bytes += accountedBytes;
		return true;
	}

	/** Resend the entire inclusive missing cycle range, or return empty for snapshot fallback. */
	public Optional<List<Batch>> resend(long first, long last, long realTick) {
		if (first < 1 || last < first) throw new IllegalArgumentException("invalid resend range");
		advanceClock(realTick);
		if (last - first >= retained.size() || !retained.containsKey(first) || !retained.containsKey(last)) return Optional.empty();
		var batches = new ArrayList<Batch>();
		long expected = first;
		for (Batch batch : retained.subMap(first, true, last, true).values()) {
			if (batch.sequence != expected) return Optional.empty();
			batches.add(batch);
			if (expected == last) return Optional.of(List.copyOf(batches));
			expected++;
		}
		return Optional.empty();
	}

	/** Pass the latest observed authoritative real-server tick; stale announcements cannot rewind age. */
	public void advanceClock(long realTick) {
		if (realTick < 0) throw new IllegalArgumentException("negative server tick");
		serverTick = Math.max(serverTick, realTick);
		while (!retained.isEmpty() && serverTick - retained.firstEntry().getValue().retainedAt >= maxAge) evictOldest();
	}

	private void evictOldest() {
		bytes -= retained.pollFirstEntry().getValue().accountedBytes;
	}
}
