package gladiatorsarius.coworld.common.hash;

import java.util.concurrent.locks.ReentrantLock;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Candidate gate for one combined native block/sky publication pass. */
public final class PublishedLightGate {
	public interface Access {
		PublishedLightGate coworld$lightPublicationGate();
	}

	/**
	 * Expected one-shot refusal, distinct from an adapter or result callback failure: the engine's worker is publishing
	 * some column's light, so this tail cannot be read. Public because the callers that must tell it apart from a real
	 * failure - the capture path, the block restore and the snapshot install - are not all in this package.
	 *
	 * <p>A caller that retries at a later tail may only do so once any write it made has been rolled back: this refusal
	 * says the tail could not be read, not that the write was wrong, and a rollback leaves the destination exactly the
	 * state the retry will find.
	 */
	public static final class Busy extends IllegalStateException {
		Busy() {
			super("native light reconciliation is in progress");
		}
	}

	private final ReentrantLock lock = new ReentrantLock();

	/** The native worker may wait briefly for a bounded published-light read. */
	public int publish(IntSupplier nativeUpdate) {
		lock.lock();
		try {
			return nativeUpdate.getAsInt();
		} finally {
			lock.unlock();
		}
	}

	/**
	 * Whether the gate is free right now, for a caller that has work to do and must not wait for it. This is a look,
	 * not a reservation: the worker can take the gate immediately after it answers.
	 */
	public boolean free() {
		return !lock.isLocked();
	}

	/** No waiting on the worker, including a same-thread call from inside a publication pass. */
	public <T> T read(Supplier<T> reader) {
		if (lock.isHeldByCurrentThread() || !lock.tryLock()) {
			throw new Busy();
		}
		try {
			return reader.get();
		} finally {
			lock.unlock();
		}
	}
}
