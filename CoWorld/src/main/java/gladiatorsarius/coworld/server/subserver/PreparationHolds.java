package gladiatorsarius.coworld.server.subserver;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * The chunks a child keeps loaded while it prepares a unit, as holds the caller applies as tickets on the server
 * thread.
 *
 * <p>An install loads the chunk it anchors, but nothing kept that chunk loaded. The child has no player, so the chunk
 * went at the next unload and the tail one tick later compared the instance its attempt held against
 * {@code level.getChunkSource().getChunkNow(x, z)}, found another instance or none, and dropped the chunk as "the chunk
 * is not loaded or was replaced" - {@code ResidentChunkSourceDriver.expiry}'s third condition, reached before the
 * authority check ever ran. The unit then never produced a cycle, so it never answered readiness, and the real server
 * waited out its whole window (client-gametest, run 53335280439: the same snapshot of the same chunk installed and
 * dropped ten times, and every offer of that unit abandoned at the end).
 *
 * <p>So a chunk of a unit being prepared is held from its install until the unit cycles or is abandoned. This class
 * only tracks which chunks are held; it touches no level, so the agent applies and gives back the tickets on the
 * server thread, and every exit from preparation can be tested without a level at all.
 */
public final class PreparationHolds {
	/** One chunk held for the unit being prepared. */
	public record Held(Identifier dimension, ChunkPos position) { }

	private record Key(Identifier dimension, long packed) {
		private static Key of(Identifier dimension, ChunkPos position) {
			return new Key(dimension, position.pack());
		}
	}

	private final LinkedHashSet<Key> held = new LinkedHashSet<>();

	/**
	 * Takes the hold for one chunk.
	 *
	 * @return whether the hold is new, so a caller applies the ticket exactly once however often the same chunk is
	 *         installed
	 */
	public synchronized boolean hold(Identifier dimension, ChunkPos position) {
		if (dimension == null || position == null) return false;
		return held.add(Key.of(dimension, position));
	}

	/**
	 * Gives one hold back.
	 *
	 * @return whether it was held, so a caller removes the ticket exactly once and a release on a path the unit never
	 *         took cannot remove a ticket another unit's hold is relying on
	 */
	public synchronized boolean release(Identifier dimension, ChunkPos position) {
		if (dimension == null || position == null) return false;
		return held.remove(Key.of(dimension, position));
	}

	/** Every hold, and the set emptied: what a stopping child has to give back. */
	public synchronized List<Held> clear() {
		var all = held.stream()
			.map(key -> new Held(key.dimension(), new ChunkPos(ChunkPos.getX(key.packed()), ChunkPos.getZ(key.packed()))))
			.toList();
		held.clear();
		return all;
	}

	/** How many chunks are held. A child that stopped with this above zero leaked a ticket into the next process. */
	public synchronized int size() {
		return held.size();
	}
}
