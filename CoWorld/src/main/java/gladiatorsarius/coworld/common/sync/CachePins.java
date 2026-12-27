package gladiatorsarius.coworld.common.sync;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * In-process holder count for whole cache directories. A cooperating evictor must share the same
 * registry, so every live holder uses {@link #SHARED} unless a test needs its own.
 */
public final class CachePins {
	/** The registry every live cache user shares. */
	public static final CachePins SHARED = new CachePins();

	private final Map<Path, Integer> holders = new HashMap<>();

	public synchronized Pin acquire(Path directory) {
		Path key = key(directory);
		holders.merge(key, 1, Math::addExact);
		return new Pin(key);
	}

	public synchronized boolean isPinned(Path directory) {
		return holders.containsKey(key(directory));
	}

	private static Path key(Path directory) {
		if (!directory.isAbsolute()) throw new IllegalArgumentException("cache directory must be absolute");
		return directory.normalize();
	}

	private synchronized void release(Path key) {
		holders.computeIfPresent(key, (ignored, count) -> count == 1 ? null : count - 1);
	}

	public final class Pin implements AutoCloseable {
		private final Path directory;
		private final AtomicBoolean open = new AtomicBoolean(true);

		private Pin(Path directory) {
			this.directory = directory;
		}

		boolean isOpen() {
			return open.get();
		}

		@Override
		public void close() {
			if (open.compareAndSet(true, false)) release(directory);
		}
	}
}
