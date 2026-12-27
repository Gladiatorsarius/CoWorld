package gladiatorsarius.coworld.server.subserver;

import java.util.LinkedHashSet;

/**
 * The owned chunk set of one dimension as forced tickets ({@code docs/client-server-bootstrap.md}):
 * a chunk the sub-server owns stays loaded and ticking without a player standing in it.
 *
 * <p>This class only tracks which chunks should be forced and which are forced. It touches no
 * level, so the caller applies the difference on the server thread. Its methods are synchronized
 * because {@code SubServerAgent} keeps one instance per dimension in a concurrent map that callers
 * may reach from another thread.
 */
public final class OwnedChunkTickets {
	private final LinkedHashSet<Long> owned = new LinkedHashSet<>();
	private final LinkedHashSet<Long> forced = new LinkedHashSet<>();

	/** Adds one owned chunk. Returns false when it was already owned. */
	public synchronized boolean retain(long packedChunk) {
		return owned.add(packedChunk);
	}

	/** Removes one owned chunk. Returns false when it was not owned. */
	public synchronized boolean release(long packedChunk) {
		return owned.remove(packedChunk);
	}

	public synchronized int ownedCount() {
		return owned.size();
	}

	public synchronized boolean isOwned(long packedChunk) {
		return owned.contains(packedChunk);
	}

	/** Chunks that must be forced now; they count as forced until {@link #takeToRelease()}. */
	public synchronized long[] takeToForce() {
		long[] force = new long[owned.size()];
		int count = 0;
		for (long packed : owned) {
			if (forced.add(packed)) {
				force[count++] = packed;
			}
		}
		return java.util.Arrays.copyOf(force, count);
	}

	/** Chunks that must stop being forced now. */
	public synchronized long[] takeToRelease() {
		long[] release = new long[forced.size()];
		int count = 0;
		for (long packed : forced) {
			if (!owned.contains(packed)) {
				release[count++] = packed;
			}
		}
		for (int index = 0; index < count; index++) {
			forced.remove(release[index]);
		}
		return java.util.Arrays.copyOf(release, count);
	}
}
