package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The blocks a forwarded break removed, waiting for the owner's cycle to confirm the removal before anything is
 * dropped.
 *
 * <p>A break that leaves the real server is not applied here, so the real server never produces its drop: vanilla
 * skips the block's own destroy and the player's destroy because the write did not happen. The drop the player is owed
 * therefore has to come from the state the owner confirms. That is what this holds, one entry per break, bounded on
 * every side - {@link #MAX_PER_CHUNK} per chunk and {@link #TTL_TICKS} of life, with an entry dropped when the player
 * it belongs to leaves. An entry that times out drops nothing rather than guessing: a block the owner never confirmed
 * is a block that was never removed.
 *
 * <p>Server thread only, like everything else on this path.
 */
public final class PendingDrops {
	/** How many breaks one chunk may have waiting for confirmation. */
	public static final int MAX_PER_CHUNK = 32;
	/** How long a break waits for its cycle before it is forgotten, in server ticks. */
	public static final long TTL_TICKS = 200;

	/** One break the real server forwarded and has not seen confirmed. */
	public record Broken(UUID player, Identifier dimension, BlockPos position, PlainSlotState state, long recordedAt) {
		public Broken {
			Objects.requireNonNull(player, "player");
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
			Objects.requireNonNull(state, "state");
		}
	}

	private final Map<ChunkHashComparer.ChunkKey, Deque<Broken>> waiting = new HashMap<>();

	/** Record that this player broke this block, which the owner has not confirmed yet. */
	public void broke(UUID player, Identifier dimension, BlockPos position, PlainSlotState state, long now) {
		var chunk = new ChunkHashComparer.ChunkKey(dimension,
			new ChunkPos(position.getX() >> 4, position.getZ() >> 4));
		var queue = waiting.computeIfAbsent(chunk, ignored -> new ArrayDeque<>());
		if (queue.size() >= MAX_PER_CHUNK) queue.removeFirst();
		queue.addLast(new Broken(player, dimension, position.immutable(), state, now));
	}

	/**
	 * The breaks this cycle confirmed: the positions it removed, which are the ones whose block is now air. Each one is
	 * taken out of the queue and returned, so a second cycle over the same position cannot drop twice.
	 */
	public List<Broken> confirmed(Identifier dimension, ChunkPos chunk, java.util.Set<BlockPos> removed) {
		var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
		var queue = waiting.get(key);
		if (queue == null || queue.isEmpty() || removed.isEmpty()) return List.of();
		var confirmed = new ArrayList<Broken>();
		for (var iterator = queue.iterator(); iterator.hasNext(); ) {
			var broken = iterator.next();
			if (removed.contains(broken.position())) {
				iterator.remove();
				confirmed.add(broken);
			}
		}
		if (queue.isEmpty()) waiting.remove(key);
		return confirmed;
	}

	/** Forget everything older than the timeout, which is a break the owner never confirmed. */
	public void expire(long now) {
		if (waiting.isEmpty()) return;
		// A chunk's queue is appended in the order the breaks were recorded, so the oldest break of a chunk is its head:
		// a break that is still inside the timeout means every break behind it is too, and the sweep stops at that chunk
		// instead of walking its entries. What a tick pays is one comparison per chunk holding a break, not one per break.
		var iterator = waiting.values().iterator();
		while (iterator.hasNext()) {
			var queue = iterator.next();
			while (!queue.isEmpty() && now - queue.peekFirst().recordedAt() > TTL_TICKS) {
				queue.removeFirst();
			}
			if (queue.isEmpty()) iterator.remove();
		}
	}

	/** Forget this player's breaks: a player who left is owed nothing here. */
	public void forgetPlayer(UUID player) {
		waiting.values().forEach(queue -> queue.removeIf(broken -> broken.player().equals(player)));
		waiting.values().removeIf(Deque::isEmpty);
	}

	/** How many breaks are waiting, which is what makes the bound observable. */
	public int size() {
		int total = 0;
		for (var queue : waiting.values()) total += queue.size();
		return total;
	}
}
