package gladiatorsarius.coworld.server.subserver;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The chunks a child keeps loaded while it prepares a unit, keyed by the attempt that installed them, and the tickets
 * that keep them there.
 *
 * <p>An install loads the chunk it anchors, but nothing kept that chunk loaded. The child has no player, so the chunk
 * went at the next unload and the tail one tick later compared the instance its attempt held against
 * {@code level.getChunkSource().getChunkNow(x, z)}, found another instance or none, and dropped it as "the chunk is not
 * loaded or was replaced" - {@code ResidentChunkSourceDriver.expiry}'s third condition, reached before the authority
 * check ever ran. The unit then never produced a cycle, so it never answered readiness, and the real server waited out
 * its whole window.
 *
 * <p>Three rules this class exists to keep:
 *
 * <ul>
 * <li>Nothing here touches a level. A hold is a queued ticket operation and the caller applies it with {@link #drain()}
 * on the server thread: a commit and an abort arrive on the link's reader thread, and removing a ticket there is a
 * chunk map touched off its own thread.</li>
 * <li>A hold belongs to the attempt that took it, not to the chunk. A stale attempt's release must not strip the ticket
 * a live retry of the same chunk is relying on, so a chunk with two holders has one ticket and gives it back only when
 * the last holder does.</li>
 * <li>A release gives back that holder's chunks and no others. A unit's release must not unload a chunk another live
 * attempt is preparing.</li>
 * </ul>
 */
public final class PreparedChunkTickets {
	/** The tickets themselves. Production resolves the level on the server thread; a test records the calls. */
	public interface Tickets {
		void take(Identifier dimension, ChunkPos position);

		void give(Identifier dimension, ChunkPos position);
	}

	/** One ticket operation waiting for the server thread. */
	public record Pending(boolean take, Identifier dimension, ChunkPos position) { }

	private record Key(Identifier dimension, long packed) {
		private static Key of(Identifier dimension, ChunkPos position) {
			return new Key(dimension, position.pack());
		}
	}

	/** Which attempts hold each chunk, in the order they took it. */
	private final Map<Key, Set<Long>> holders = new LinkedHashMap<>();
	private final ArrayDeque<Pending> pending = new ArrayDeque<>();
	private final Tickets tickets;

	public PreparedChunkTickets(Tickets tickets) {
		this.tickets = java.util.Objects.requireNonNull(tickets, "tickets");
	}

	/**
	 * Holds one chunk for one attempt. A chunk installed again on the resend window takes no second ticket, and a chunk
	 * another live attempt already holds takes none either: the ticket is one per chunk, given back when its last
	 * holder releases it.
	 *
	 * @return whether this is the first holder, so the caller can name the ticket it queued
	 */
	public synchronized boolean hold(long holder, Identifier dimension, ChunkPos position) {
		// No attempt, no hold: a ticket nothing can be released by is a ticket held for the child's whole life.
		if (holder < 0 || dimension == null || position == null) return false;
		Key key = Key.of(dimension, position);
		Set<Long> held = holders.computeIfAbsent(key, ignored -> new LinkedHashSet<>());
		if (!held.add(holder)) return false;
		if (held.size() > 1) return false;
		pending.add(new Pending(true, dimension, position));
		return true;
	}

	/**
	 * Gives back every chunk one attempt holds, and only those. A chunk another attempt still holds keeps its ticket.
	 *
	 * @return how many chunks this release gave back
	 */
	public synchronized int release(long holder) {
		int released = 0;
		var iterator = holders.entrySet().iterator();
		while (iterator.hasNext()) {
			var entry = iterator.next();
			if (!entry.getValue().remove(holder)) continue;
			if (!entry.getValue().isEmpty()) continue;
			iterator.remove();
			pending.add(new Pending(false, entry.getKey().dimension(),
				new ChunkPos(ChunkPos.getX(entry.getKey().packed()), ChunkPos.getZ(entry.getKey().packed()))));
			released++;
		}
		return released;
	}

	/** How many chunks are held, by any attempt. */
	public synchronized int held() {
		return holders.size();
	}

	/** How many attempts hold this chunk, which is zero for a chunk nothing holds. */
	public synchronized int holdersOf(Identifier dimension, ChunkPos position) {
		if (dimension == null || position == null) return 0;
		Set<Long> held = holders.get(Key.of(dimension, position));
		return held == null ? 0 : held.size();
	}

	/**
	 * Applies every queued ticket. Must be called on the server thread, which is where a level's chunk map may be
	 * touched; every hold and release queues here rather than applying itself.
	 *
	 * @return how many operations were applied
	 */
	public int drain() {
		int applied = 0;
		Pending next;
		while ((next = next()) != null) {
			if (next.take()) {
				tickets.take(next.dimension(), next.position());
			} else {
				tickets.give(next.dimension(), next.position());
			}
			applied++;
		}
		return applied;
	}

	private synchronized Pending next() {
		return pending.poll();
	}
}
