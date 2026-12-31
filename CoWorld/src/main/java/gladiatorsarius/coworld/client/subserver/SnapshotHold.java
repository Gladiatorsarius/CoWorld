package gladiatorsarius.coworld.client.subserver;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import gladiatorsarius.coworld.client.log.CoWorldLog;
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
 * <p>A chunk of the unit this child is preparing comes out before the rest. The child can install nothing else until
 * the unit is prepared, so a unit snapshot that waited behind the view square would lose its turn to a hundred
 * snapshots the child refuses, and the prepare wait would expire with the unit's snapshot still in the hold.
 *
 * <p>Owner-thread only: the client's connection thread hands a snapshot in and the client thread takes the batch
 * out, and both go through the same instance without a second copy of the order.
 */
public final class SnapshotHold {
	private final int capacity;
	private final Map<Key, SnapshotPackets.Snapshot> held = new LinkedHashMap<>();
	/** The chunks of the unit this child is preparing, which the hold lets through first. */
	private final java.util.Set<Key> preferred = new java.util.LinkedHashSet<>();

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

	/**
	 * Names the chunks of the unit this child is preparing. They are taken before anything else, and an empty list
	 * means the child is preparing nothing, so the hold goes back to arrival order.
	 */
	public synchronized void prefer(Identifier dimension, java.util.Collection<ChunkPos> positions) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(positions, "positions");
		preferred.clear();
		for (var position : positions) {
			if (position != null) preferred.add(new Key(dimension, position));
		}
	}

	/**
	 * Whether the unit being prepared has a snapshot waiting here. A caller that has spent the room it was given still
	 * owes that one a send: the child's intake makes room for an offered chunk by dropping a view snapshot, and a unit
	 * snapshot that never leaves this hold is a preparation that can never finish.
	 */
	public synchronized boolean holdsPreferred() {
		for (var key : preferred) {
			if (held.containsKey(key)) return true;
		}
		return false;
	}

	/** Forgets the unit being prepared, when the attempt commits, aborts or is stopped. */
	public synchronized void clearPreferred() {
		preferred.clear();
	}

	/** Takes at most {@code limit} held snapshots, the unit being prepared first, and forgets them. */
	public synchronized ArrayDeque<SnapshotPackets.Snapshot> take(int limit) {
		var taken = new ArrayDeque<SnapshotPackets.Snapshot>(Math.min(Math.max(limit, 0), held.size()));
		if (limit <= 0) return taken;
		// Which way a batch goes wrong: the unit the child is preparing names chunks the hold does not carry, or it
		// names chunks that are here and the batch still leaves with view chunks. The three numbers separate those.
		long preferredHeld = preferred.stream().filter(held::containsKey).count();
		CoWorldLog.debug("[subserver] hold take held={} preferred={} preferred_held={} limit={}",
			held.size(), preferred.size(), preferredHeld, limit);
		// The unit first, in arrival order among its own chunks: the child cannot install anything else until it is
		// prepared, so a view chunk must not take the room its snapshot needs.
		for (var key : preferred) {
			if (taken.size() >= limit) break;
			var snapshot = held.get(key);
			if (snapshot != null) {
				taken.addLast(snapshot);
				held.remove(key);
			}
		}
		var iterator = held.entrySet().iterator();
		while (iterator.hasNext() && taken.size() < limit) {
			var entry = iterator.next();
			if (preferred.contains(entry.getKey())) continue;
			taken.addLast(entry.getValue());
			iterator.remove();
		}
		return taken;
	}

	/**
	 * Drops everything held. A new session starts a world transfer of its own, and a snapshot held for the previous
	 * session is not the new child's: relaying it reaches a child that has already replaced the session and is refused
	 * as another session, which costs the room the unit's own snapshot needs.
	 */
	public synchronized void clear() {
		held.clear();
		// The preference outlives the held entries: it names the unit this child is preparing, and an offer that
		// arrived before the session was accepted is the only thing that ever names it. Dropping it here put the unit
		// behind the view square again, with no second offer coming to name it.
	}

	public synchronized int size() {
		return held.size();
	}

	private record Key(Identifier dimension, ChunkPos position) {
	}
}
