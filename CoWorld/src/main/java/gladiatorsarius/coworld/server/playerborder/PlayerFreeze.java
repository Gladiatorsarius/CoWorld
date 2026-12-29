package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Which players the real server has stopped publishing, and why they stop being frozen.
 *
 * <p>{@code docs/player-border-handover.md}: "Only the current owner publishes authoritative results." While a child
 * owns the chunk a player stands in, the child is the player's authoritative simulator, so the real server must not
 * move them, must not write their inventory and must not save them as if it had been ticking them.
 *
 * <p>The dangerous half is not the freeze, it is forgetting to lift it. A player left frozen is a player who cannot
 * move, and a player frozen across a shutdown is a player whose file was never written. So every way a freeze can end
 * goes through this class and there is no way to freeze without naming the ticket that will lift it: the child
 * returning the player, the child dying, the player dying, a timeout, or a disconnect - which is also what a logout
 * arrives as. A death is the one lift that comes before the child hands anything back: the player respawns here, so
 * the child's copy is discarded rather than transferred. The
 * timeout is named and has no caller yet: nothing ends a freeze on a deadline today, and the follow-ups say so.
 * {@link #reclaim} lifts all of them at once, for a shutdown or a failure that leaves nobody to lift them
 * individually.
 *
 * <p>It holds no player state: the real server's own last state is what it unfreezes from, which is why nothing here
 * writes or restores a player.
 *
 * <p>Server thread only.
 */
public final class PlayerFreeze {
	/** Why a freeze ended. Every one of them lifts it; none of them leaves the player frozen. */
	public enum Reason {
		/** The child returned the player's state and authority came home. */
		RETURNED,
		/** The child died, timed out or disconnected before returning anything. */
		CHILD_GONE,
		/** The crossing's own deadline passed with the child still not authoritative. */
		TIMEOUT,
		/** The player's connection ended while frozen, which is also how a logout arrives. */
		DISCONNECTED,
		/** The player died while frozen and respawned: the child's copy is of a player who no longer exists there. */
		DIED,
		/** The player came back through the end portal while frozen: they leave the level the child was simulating. */
		LEFT_DIMENSION,
		/** This server is stopping, or a failure left nobody to lift it. */
		RECLAIMED
	}

	/** One frozen player: the session it was frozen for and the crossing ticket that owns the freeze. */
	private record Frozen(UUID sessionId, long ticketId) {
	}

	/** The server's one freeze table, shared by the tick guard and whatever decides to freeze or lift. */
	private static final PlayerFreeze SERVER = new PlayerFreeze();

	private final Map<UUID, Frozen> frozen = new HashMap<>();
	/** Ticks the guard has stopped, per player: a cancelled tick leaves no other trace to assert on. */
	private final Map<UUID, Integer> cancelled = new HashMap<>();

	/**
	 * Whether freezing is switched on at all.
	 *
	 * <p>Off by default and off in production until the whole round trip exists: a freeze is only safe once input
	 * reaches the child, the child's position reaches the real client and the state comes back. Frozen without those,
	 * a player cannot move and nothing tells their client why. While this is off nothing can be frozen, so the tick
	 * guard finds an empty table and costs a boolean.
	 */
	private boolean enabled;

	/** The table this server freezes players in: the tick guard reads the same one the handover writes. */
	public static PlayerFreeze server() {
		return SERVER;
	}

	/**
	 * Stop publishing this player.
	 *
	 * @return whether this call froze them; a player already frozen for the same ticket is not frozen twice
	 */
	public boolean freeze(UUID playerId, UUID sessionId, long ticketId) {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(sessionId, "sessionId");
		if (!enabled) return false;
		var wanted = new Frozen(sessionId, ticketId);
		Frozen current = frozen.get(playerId);
		if (wanted.equals(current)) return false;
		if (current != null && !current.sessionId().equals(sessionId)) {
			// A player frozen for one child cannot be frozen for another by overwriting the entry: the first child
			// keeps the only copy of their state and would never be told to hand it back, so a second freeze here
			// would lose everything the player did there. The crossing is refused instead and the player stays with
			// the child that holds them.
			CoWorldLog.debug("[playerborder] second freeze refused player={} held_by={} asked_for={}", playerId,
				current.sessionId(), sessionId);
			return false;
		}
		frozen.put(playerId, wanted);
		return true;
	}

	/** Switch freezing on or off. Switching it off lifts nothing: that is what {@link #reclaim} is for. */
	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	/** Whether freezing is switched on. */
	public boolean enabled() {
		return enabled;
	}

	/** The session this player is frozen for, or empty when they are not frozen. */
	public java.util.Optional<UUID> sessionOf(UUID playerId) {
		Frozen current = frozen.get(Objects.requireNonNull(playerId, "playerId"));
		return current == null ? java.util.Optional.empty() : java.util.Optional.of(current.sessionId());
	}

	/** Whether this player's state is the child's to publish rather than this server's. */
	public boolean frozen(UUID playerId) {
		return frozen.containsKey(Objects.requireNonNull(playerId, "playerId"));
	}

	/** Told when a freeze ends, so whoever was publishing the player can be told to stop. */
	public interface LiftListener {
		/**
		 * @param playerId whose freeze ended
		 * @param sessionId the session it was for
		 * @param reason why it ended
		 */
		void lifted(UUID playerId, UUID sessionId, Reason reason);
	}

	private volatile LiftListener liftListener;

	/**
	 * Watch for freezes ending.
	 *
	 * <p>Every way a freeze ends comes through {@link #unfreeze} and {@link #unfreezeSession}, so a listener here sees
	 * all of them - a crossing home, a returned state, a send that failed, a reclaim, a shutdown. That is what lets the
	 * child be told to stop publishing a player nobody owns any more, whatever ended it, instead of only the one path
	 * that happens to send a release itself.
	 */
	public void onLifted(LiftListener listener) {
		this.liftListener = listener;
	}

	/**
	 * Lift this player's freeze.
	 *
	 * @return whether they were frozen, so a caller can tell a real unfreeze from a no-op
	 */
	public boolean unfreeze(UUID playerId, Reason reason) {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(reason, "reason");
		Frozen lifted = frozen.remove(playerId);
		if (lifted == null) return false;
		// The count belongs to the freeze that produced it: a player who comes home and crosses again is a new
		// freeze, and a counter left behind would make the next freeze's measurement start from someone else's ticks.
		cancelled.remove(playerId);
		// Why a freeze ended is the one thing a freeze table cannot be asked afterwards, and the difference between a
		// player coming home and a session being reclaimed is the difference between a clean hand-back and a loss.
		CoWorldLog.debug("[playerborder] freeze lifted player={} session={} reason={}", playerId, lifted.sessionId(),
			reason.name().toLowerCase(java.util.Locale.ROOT));
		LiftListener listener = liftListener;
		if (listener != null) report(listener, playerId, lifted.sessionId(), reason);
		return true;
	}

	/**
	 * Lift every freeze a child session holds, for the session ending while players are still frozen for it.
	 *
	 * <p>A child that dies, times out or disconnects returns nothing, so there is no state to wait for and no owner
	 * left: the real server unfreezes those players from its own last state. That is the reclaim path, and it is the
	 * only safe answer - leaving them frozen would leave players who cannot move.
	 *
	 * @return how many players this lifted
	 */
	public int unfreezeSession(UUID sessionId, Reason reason) {
		Objects.requireNonNull(sessionId, "sessionId");
		Objects.requireNonNull(reason, "reason");
		int lifted = 0;
		var it = frozen.entrySet().iterator();
		var ended = new java.util.ArrayList<UUID>();
		while (it.hasNext()) {
			var entry = it.next();
			if (entry.getValue().sessionId().equals(sessionId)) {
				it.remove();
				cancelled.remove(entry.getKey());
				ended.add(entry.getKey());
				lifted++;
			}
		}
		CoWorldLog.debug("[playerborder] freezes lifted for a session session={} lifted={} reason={}", sessionId,
			lifted, reason.name().toLowerCase(java.util.Locale.ROOT));
		LiftListener listener = liftListener;
		if (listener != null) {
			// Each player is reported on its own: one child whose connection throws must not leave the rest of the
			// session's players unreleased, and this runs on paths - a disconnect, a shutdown - where there is no
			// second chance to report them.
			for (UUID playerId : ended) report(listener, playerId, sessionId, reason);
		}
		return lifted;
	}

	/** Lift every freeze, for a shutdown or a failure that leaves nobody to lift them one by one. */
	public int reclaim(Reason reason) {
		Objects.requireNonNull(reason, "reason");
		var ended = new java.util.ArrayList<>(frozen.entrySet());
		int lifted = ended.size();
		frozen.clear();
		cancelled.clear();
		CoWorldLog.debug("[playerborder] freezes reclaimed lifted={} reason={}", lifted,
			reason.name().toLowerCase(java.util.Locale.ROOT));
		LiftListener listener = liftListener;
		if (listener != null) {
			for (var entry : ended) report(listener, entry.getKey(), entry.getValue().sessionId(), reason);
		}
		return lifted;
	}

	/**
	 * Note that the tick guard stopped a tick for this player.
	 *
	 * <p>It is what makes the guard measurable: a cancelled tick leaves no other trace, and whether the injection runs
	 * at all is exactly the question a gametest has to answer.
	 */
	public void noteCancelledTick(UUID playerId) {
		cancelled.merge(Objects.requireNonNull(playerId, "playerId"), 1, Integer::sum);
	}

	/** How many ticks this guard has stopped for that player since the last clear. */
	public int cancelledTicks(UUID playerId) {
		return cancelled.getOrDefault(Objects.requireNonNull(playerId, "playerId"), 0);
	}

	/** Tell the listener, and do not let one failing report stop the rest of them. */
	private static void report(LiftListener listener, UUID playerId, UUID sessionId, Reason reason) {
		try {
			listener.lifted(playerId, sessionId, reason);
		} catch (RuntimeException failed) {
			CoWorldLog.debug("[playerborder] release for a lifted freeze failed player={} session={} reason={} why={}",
				playerId, sessionId, reason.name().toLowerCase(java.util.Locale.ROOT), failed.getMessage());
		}
	}

	/**
	 * Whether this server already has a player frozen for that session.
	 *
	 * <p>A child simulates one player. Two frozen players for one session is a state this server cannot represent -
	 * the child holds one, and the other's state has nowhere to go - so the freeze path asks this before it freezes
	 * anyone.
	 */
	public boolean ownsFrozenPlayer(UUID sessionId) {
		Objects.requireNonNull(sessionId, "sessionId");
		for (Frozen current : frozen.values()) {
			if (current.sessionId().equals(sessionId)) return true;
		}
		return false;
	}

	/** How many players this server is not publishing right now. */
	public int frozenPlayers() {
		return frozen.size();
	}
}
