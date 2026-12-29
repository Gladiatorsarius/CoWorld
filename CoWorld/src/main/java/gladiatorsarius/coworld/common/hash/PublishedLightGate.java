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
	 * some column's light, so this tail cannot be read. Public because the two callers that tell it apart from a real
	 * failure are not in this package: the native tail capture, which declines the request, and the install gametest,
	 * which asks again at the next tail.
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
