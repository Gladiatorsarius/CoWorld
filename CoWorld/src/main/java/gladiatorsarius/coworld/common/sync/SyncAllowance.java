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

	public synchronized void commit(long bytes) {
		if (bytes < 0 || bytes > reserved) {
			throw new IllegalArgumentException("invalid commit");
		}
		reserved -= bytes;
		committed += bytes;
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
