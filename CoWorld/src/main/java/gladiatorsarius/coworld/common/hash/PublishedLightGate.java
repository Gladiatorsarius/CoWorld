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
	 * Expected one-shot refusal, distinct from an adapter or result callback failure: this tail cannot read the light,
	 * because the engine's worker is publishing, because a section this column queued has not been published, or
	 * because the publication moved under the read. Public because the install gametest that retries it is in another
	 * package; the native tail capture that declines it is in this one.
	 */
	public static final class Busy extends IllegalStateException {
		private final boolean gate;

		Busy() {
			super("native light reconciliation is in progress");
			gate = true;
		}

		/** The same one-shot refusal from a read that found the light mid-publication, with what it saw. */
		Busy(String reason) {
			super(reason);
			gate = false;
		}

		/**
		 * Whether this is the gate's own refusal, which any tail may meet, rather than a column whose light has not
		 * settled: the two are the same answer to a caller that retries, and not the same news in a log.
		 */
		public boolean gate() {
			return gate;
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
