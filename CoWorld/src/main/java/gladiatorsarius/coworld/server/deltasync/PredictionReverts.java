package gladiatorsarius.coworld.server.deltasync;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The predictions a player is still owed a correction for, queued so they are sent at a rate the tick can pay.
 *
 * <p>A forwarded action was drawn locally before the real server answered, so when the action is given up the client
 * is left holding a state the real server never applied. The correction is the real server's own block state at that
 * position, which is a vanilla block update: no new message, and the client reverts through the path it already has.
 *
 * <p>One forwarded action carries exactly one write at one position, so a given-up action queues exactly one
 * correction. The queue is drained a few entries per tick so a run of give-ups cannot turn into one tick's worth of
 * packets, and an entry the cap defers stays queued for the next tick rather than being dropped, which is what makes
 * the cap a rate and not a loss.
 *
 * <p>Server thread only, like the input path that feeds it.
 */
public final class PredictionReverts {
	/** How many corrections one player may be sent in one tick. */
	public static final int MAX_PER_TICK = 16;
	/** How many corrections one player may have queued, which bounds what a stuck owner can make the server hold. */
	public static final int MAX_QUEUED = 512;

	/** One correction to send: the block whose predicted state the client has to give back. */
	public record Revert(Identifier dimension, BlockPos position) {
		public Revert {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
		}
	}

	private final Map<UUID, Deque<Revert>> queued = new HashMap<>();

	/**
	 * Queue a correction for this player.
	 *
	 * @return true when it was queued, false when the player's queue is full, which is a give-up the caller reports
	 *         rather than one that silently disappears
	 */
	public boolean revert(UUID player, Identifier dimension, BlockPos position) {
		Objects.requireNonNull(player, "player");
		var queue = queued.computeIfAbsent(player, ignored -> new ArrayDeque<>());
		if (queue.size() >= MAX_QUEUED) {
			return false;
		}
		queue.addLast(new Revert(dimension, position.immutable()));
		return true;
	}

	/**
	 * Take up to {@code cap} corrections for this player, oldest first. What the cap leaves behind stays queued, so
	 * the next tick continues where this one stopped.
	 */
	public List<Revert> drain(UUID player, int cap) {
		var queue = queued.get(player);
		if (queue == null || queue.isEmpty()) {
			return List.of();
		}
		// A cap of zero or less takes nothing, which the loop below already does, so there is no second guard for it:
		// the capacity hint is clamped instead of the cap being refused.
		var taken = new ArrayList<Revert>(Math.min(Math.max(cap, 0), queue.size()));
		for (int i = 0; i < cap && !queue.isEmpty(); i++) {
			taken.add(queue.removeFirst());
		}
		if (queue.isEmpty()) {
			queued.remove(player);
		}
		return taken;
	}

	/** The players that still have a correction queued, so the caller can send each one its own. */
	public Set<UUID> players() {
		return queued.isEmpty() ? Set.of() : Set.copyOf(queued.keySet());
	}

	/** How many corrections this player still has queued. */
	public int queued(UUID player) {
		var queue = queued.get(player);
		return queue == null ? 0 : queue.size();
	}

	/** Forget this player's corrections: a player who left is owed nothing here. */
	public void forgetPlayer(UUID player) {
		queued.remove(player);
	}
}
