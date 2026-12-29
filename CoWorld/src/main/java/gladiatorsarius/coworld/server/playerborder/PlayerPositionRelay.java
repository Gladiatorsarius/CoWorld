package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerPosition;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Where the real server takes a frozen player's position from the child simulating them.
 *
 * <p>{@code docs/player-border-handover.md}: only the current owner publishes authoritative results. While a player is
 * frozen the child is their simulator, so the position this server shows their client is the child's, and it is taken
 * here under three rules: only for a player this server has actually frozen, only from the session that freeze names,
 * and only forward in time. A message for an unfrozen player is dropped rather than applied, because applying it would
 * publish a position from a child that is not authoritative for anyone.
 *
 * <p>Newest wins and nothing is queued: a position is worth nothing late, so an older tick than the one already applied
 * is dropped instead of held for later, and the memory of the newest tick is one number per player - bounded by how many
 * players a server has, and cleared when they are not frozen.
 *
 * <p>Server thread only. It writes nothing itself: the caller says how a position reaches the player's client.
 */
public final class PlayerPositionRelay {
	/** What happened to one arrived position. */
	public enum Result {
		/** The position is newer than the last one for this player and was applied. */
		APPLIED,
		/** This player is not frozen, so no child is authoritative for them. */
		DROPPED_NOT_FROZEN,
		/** The message came from a session that is not the one this player is frozen for. */
		DROPPED_WRONG_SESSION,
		/** The message is not newer than the position already applied. */
		DROPPED_STALE
	}

	/** The newest tick applied for one player, and the freeze it belongs to. */
	private record Stamp(UUID session, long tick) {
	}

	private final Map<UUID, Stamp> newest = new HashMap<>();
	private final PlayerFreeze freeze;

	public PlayerPositionRelay(PlayerFreeze freeze) {
		this.freeze = Objects.requireNonNull(freeze, "freeze");
	}

	/**
	 * Take one arrived position and, when it is the session's own frozen player and newer than the last, hand it on.
	 *
	 * @param apply where the position goes - the player's client - called only for an applied position
	 */
	public Result accept(PlayerPosition position, Apply apply) {
		Objects.requireNonNull(position, "position");
		Objects.requireNonNull(apply, "apply");
		UUID playerId = position.playerId();
		Optional<UUID> frozenFor = freeze.sessionOf(playerId);
		if (frozenFor.isEmpty()) {
			newest.remove(playerId);
			return Result.DROPPED_NOT_FROZEN;
		}
		if (!frozenFor.get().equals(position.sessionId())) return Result.DROPPED_WRONG_SESSION;
		// The newest tick is remembered with the freeze it came from, not with the player alone: a player who comes
		// home and later freezes on another child starts a new history, and the other child's game time is not this
		// one's - comparing across the two would drop every position of the second visit as stale.
		Stamp last = newest.get(playerId);
		if (last != null && last.session().equals(frozenFor.get()) && last.tick() >= position.tick()) {
			return Result.DROPPED_STALE;
		}
		newest.put(playerId, new Stamp(frozenFor.get(), position.tick()));
		apply.position(position);
		return Result.APPLIED;
	}

	/** A player is no longer frozen: their next position starts a new history. */
	public void forget(UUID playerId) {
		newest.remove(Objects.requireNonNull(playerId, "playerId"));
	}

	/** Every record is dropped, for a shutdown. */
	public void clear() {
		newest.clear();
	}

	/** How many players this relay is holding a newest tick for. */
	public int remembered() {
		return newest.size();
	}

	/** Where an applied position goes. */
	public interface Apply {
		void position(PlayerPosition position);
	}
}
