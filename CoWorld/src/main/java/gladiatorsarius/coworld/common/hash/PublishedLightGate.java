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
		/** What a caller that cannot read the light this tail is being told, in the terms it has to answer it. */
		public enum Kind {
			/** The engine's worker holds the gate: the publication pass is running right now. */
			GATE,
			/**
			 * A section of the column being read has rows queued that the engine has not published. A caller that
			 * only reads has to wait for a later tail; one that is about to replace the column's light does not,
			 * because what is queued is the work its own install supersedes.
			 */
			QUEUED_COLUMN,
			/** The publication moved under the read: the engine swapped its maps while this column was being read. */
			MOVED
		}

		private final Kind kind;

		Busy() {
			super("native light reconciliation is in progress");
			kind = Kind.GATE;
		}

		private Busy(Kind kind, String reason) {
			super(reason);
			this.kind = kind;
		}

		/** The same one-shot refusal from a read of a column whose own queued rows the engine has not published. */
		public static Busy queuedColumn(String reason) {
			return new Busy(Kind.QUEUED_COLUMN, reason);
		}

		/** The same one-shot refusal from a read that found the light mid-publication, with what it saw. */
		public static Busy moved(String reason) {
			return new Busy(Kind.MOVED, reason);
		}

		/**
		 * Whether this is the gate's own refusal, which any tail may meet, rather than a column whose light has not
		 * settled: the two are the same answer to a caller that retries, and not the same news in a log.
		 */
		public boolean gate() {
			return kind == Kind.GATE;
		}

		/**
		 * Whether the column itself has queued rows the engine has not published. A reader waits for a later tail; an
		 * install that owns the column replaces those rows instead of reading them, so this is not a reason to defer.
		 */
		public boolean queuedColumn() {
			return kind == Kind.QUEUED_COLUMN;
		}

		/** What this refusal is, for a caller that answers each kind differently. */
		public Kind kind() {
			return kind;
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
