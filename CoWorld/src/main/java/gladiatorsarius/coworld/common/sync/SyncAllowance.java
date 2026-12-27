package gladiatorsarius.coworld.common.sync;

/**
 * One serialized allowance ledger shared by every cache writer of a session. Reservations count the
 * full stored length before a write starts and keep counting files that will coexist with it.
 */
public final class SyncAllowance {
	private final long capacity;
	private long reserved;
	private long committed;

	public SyncAllowance(long capacity) {
		this(capacity, 0);
	}

	public SyncAllowance(long capacity, long committed) {
		if (capacity < 0 || committed < 0 || committed > capacity) {
			throw new IllegalArgumentException("invalid allowance");
		}
		this.capacity = capacity;
		this.committed = committed;
	}

	public synchronized void reserve(long bytes) throws SyncFailure {
		if (bytes < 0) {
			throw new IllegalArgumentException("negative reservation");
		}
		if (bytes > capacity - reserved - committed) {
			throw SyncFailure.insufficientAllowance("disk allowance does not cover " + bytes + " bytes");
		}
		reserved += bytes;
	}

	/** The caller owns the writer and has included the old file in committed bytes. */
	public synchronized void reserveReplacement(long bytes, long oldBytes) throws SyncFailure {
		if (oldBytes < 0 || oldBytes > committed) {
			throw new IllegalArgumentException("old file is not covered by committed bytes");
		}
		reserve(bytes);
	}

	public synchronized void commit(long bytes) {
		commitReplacement(bytes, 0);
	}

	/** Convert the pending charge and credit the old file only after confirmed replacement. */
	public synchronized void commitReplacement(long bytes, long oldBytes) {
		if (bytes < 0 || bytes > reserved || oldBytes < 0 || oldBytes > committed) {
			throw new IllegalArgumentException("invalid commit");
		}
		reserved -= bytes;
		committed = committed - oldBytes + bytes;
	}

	public synchronized void release(long bytes) {
		if (bytes < 0 || bytes > reserved) {
			throw new IllegalArgumentException("invalid release");
		}
		reserved -= bytes;
	}

	public synchronized long used() {
		return reserved + committed;
	}

	public synchronized long reserved() {
		return reserved;
	}

	public synchronized long committed() {
		return committed;
	}

	public long capacity() {
		return capacity;
	}

	public synchronized long remaining() {
		return capacity - reserved - committed;
	}
}
