package gladiatorsarius.coworld.client.rejoin;

import gladiatorsarius.coworld.common.protocol.RejoinPackets;
import gladiatorsarius.coworld.common.protocol.RejoinPackets.Entry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The digests of the chunks this client may declare on a rejoin, and nothing else.
 *
 * <p>{@code docs/rejoin.md}: "The client sends one hash for each completed cached chunk in this area, keyed by
 * dimension and chunk X/Z", and "A hash match alone is not proof of remaining current while the world ticks." So a
 * digest is kept only while the copy it describes is the copy the child holds and nothing has changed it:
 *
 * <ul>
 * <li>a snapshot's digest is taken at receipt, on the thread that received it, and is <em>not</em> declarable yet -
 * the child has to hold that snapshot before a skip can leave the chunk in place;</li>
 * <li>the child holding the chunk is what makes it declarable, because a chunk the child never installed would be a
 * hole if the server skipped it;</li>
 * <li>anything that changes the copy drops the digest at once, a delta or a local change alike. Keeping a stale one
 * would let a server chunk that reverted to its old content answer {@code REUSE} for a copy that is no longer that
 * content.</li>
 * </ul>
 *
 * <p>Only the digest is stored, never a second copy of the bytes: the snapshot the client relayed is already the
 * child's chunk, and a duplicate here would cost memory without telling anybody anything new.
 *
 * <p>The digests belong to one connection and are dropped when it ends. A rejoin starts a new child whose world this
 * client has not seen: nothing proves it still holds a chunk from the last session, so declaring one would ask the
 * server to skip a send for a chunk nobody can produce. What a reconnect may declare is a chunk the new child names
 * again, which is exactly what {@link #installed} records.
 *
 * <p>Client thread and its own worker only, through one instance per connection. It sends nothing and changes no
 * chunk.
 */
public final class CachedChunkDigests {
	/**
	 * The most chunks whose digest is held at once. A view square of the widest supported view distance is 4225
	 * chunks, so this holds a whole square and refuses rather than growing without bound.
	 */
	public static final int MAX_CHUNKS = 8192;

	private record Key(Identifier dimension, int x, int z) {
		private Key {
			Objects.requireNonNull(dimension, "dimension");
		}
	}

	/** One held chunk: its digest, and whether the child holds the snapshot that digest describes. */
	private static final class Held {
		private final byte[] digest;
		private boolean installed;

		private Held(byte[] digest) {
			this.digest = digest;
		}
	}

	private final Map<Key, Held> held = new HashMap<>();

	/**
	 * A snapshot arrived: keep its digest, not yet declarable.
	 *
	 * @param digest the format-1 digest of the snapshot's canonical bytes, computed off the thread that relays it
	 */
	public void received(Identifier dimension, ChunkPos position, byte[] digest) {
		Objects.requireNonNull(position, "position");
		if (digest == null || digest.length != RejoinPackets.HASH_BYTES) {
			throw new IllegalArgumentException("a snapshot digest is exactly " + RejoinPackets.HASH_BYTES + " bytes");
		}
		Key key = new Key(dimension, position.x(), position.z());
		Held existing = held.get(key);
		if (existing == null && held.size() >= MAX_CHUNKS) return;
		held.put(key, new Held(digest.clone()));
	}

	/**
	 * The child reported holding this chunk, so the snapshot this digest describes is the copy a skip would leave in
	 * place. A chunk nothing was received for is ignored: the child may hold state this client never saw.
	 */
	public void installed(Identifier dimension, ChunkPos position) {
		Objects.requireNonNull(position, "position");
		Held existing = held.get(new Key(dimension, position.x(), position.z()));
		if (existing != null) existing.installed = true;
	}

	/** Something changed this chunk's copy: a relayed delta or a local change. The digest goes with it. */
	public void changed(Identifier dimension, ChunkPos position) {
		Objects.requireNonNull(position, "position");
		held.remove(new Key(dimension, position.x(), position.z()));
	}

	/**
	 * The entries one message may declare for these positions in this dimension: only chunks the child holds, in the
	 * order given, at most {@code limit} of them.
	 */
	public List<Entry> declarable(Identifier dimension, Collection<ChunkPos> positions, int limit) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(positions, "positions");
		if (limit < 0) throw new IllegalArgumentException("negative declaration limit");
		var entries = new ArrayList<Entry>(Math.min(limit, positions.size()));
		for (ChunkPos position : positions) {
			if (entries.size() >= limit) break;
			Held candidate = held.get(new Key(dimension, position.x(), position.z()));
			if (candidate == null || !candidate.installed) continue;
			entries.add(new Entry(position.x(), position.z(), candidate.digest));
		}
		return entries;
	}

	/**
	 * Whether this client still holds the copy it declared for a chunk: a digest it received and the child installed.
	 * That is what "kept and lazy" means for a chunk the server never answered - the copy is here, and the hash check
	 * happens when the player's approach makes the chunk active (docs/rejoin.md: "Cached chunks outside the active area
	 * stay lazy and can be stale. Hash-check them before they enter active use as the player approaches.").
	 */
	public boolean holds(Identifier dimension, ChunkPos position) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		Held existing = held.get(new Key(dimension, position.x(), position.z()));
		return existing != null && existing.installed;
	}

	/** How many chunks this holds a digest for, declarable or not. */
	public int size() {
		return held.size();
	}

	/** This connection ended: nothing is declarable for it any more. */
	public void clear() {
		held.clear();
	}
}
