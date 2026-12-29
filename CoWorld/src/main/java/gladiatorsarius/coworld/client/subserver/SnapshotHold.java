package gladiatorsarius.coworld.client.subserver;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * Snapshots the client is holding because the child's intake has no room yet.
 *
 * <p>A snapshot is relayed down the loopback link and installed by the child at its own tick tail, so a burst at a
 * join reaches the child before it has ticked and fills its intake. The client holds those snapshots instead of
 * relaying them into a refusal: nothing is dropped, and the memory is bounded twice. A newer snapshot for the same
 * chunk replaces the older one, which is the rule the real server already applies to an unfinished set, and the
 * whole hold refuses a new chunk once it holds {@code capacity} of them.
 *
 * <p>Owner-thread only: the client's connection thread hands a snapshot in and the client thread takes the batch
 * out, and both go through the same instance without a second copy of the order.
 */
public final class SnapshotHold {
	private final int capacity;
	private final Map<Key, SnapshotPackets.Snapshot> held = new LinkedHashMap<>();

	public SnapshotHold(int capacity) {
		if (capacity <= 0) throw new IllegalArgumentException("non-positive hold capacity");
		this.capacity = capacity;
	}

	/**
	 * Holds a snapshot, replacing an older one for its own chunk.
	 *
	 * @return false when the hold is full and the snapshot names a chunk it does not already hold, so the caller
	 *     knows the relay could not be held rather than assuming it was
	 */
	public synchronized boolean hold(SnapshotPackets.Snapshot snapshot) {
		Objects.requireNonNull(snapshot, "snapshot");
		var key = new Key(snapshot.dimension(), new ChunkPos(snapshot.x(), snapshot.z()));
		if (!held.containsKey(key) && held.size() >= capacity) {
			return false;
		}
		// A replaced entry keeps its position: the order stays the order the snapshots arrived in.
		held.put(key, snapshot);
		return true;
	}

	/** Takes at most {@code limit} held snapshots, oldest first, and forgets them. */
	public synchronized ArrayDeque<SnapshotPackets.Snapshot> take(int limit) {
		var taken = new ArrayDeque<SnapshotPackets.Snapshot>(Math.min(Math.max(limit, 0), held.size()));
		if (limit <= 0) return taken;
		var iterator = held.values().iterator();
		while (iterator.hasNext() && taken.size() < limit) {
			taken.add(iterator.next());
			iterator.remove();
		}
		return taken;
	}

	public synchronized int size() {
		return held.size();
	}

	private record Key(Identifier dimension, ChunkPos position) {
	}
}
