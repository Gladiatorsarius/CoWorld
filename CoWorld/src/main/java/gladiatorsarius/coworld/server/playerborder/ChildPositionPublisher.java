package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerPosition;

import java.util.Objects;
import java.util.UUID;

/**
 * The child's side of the position round trip: where the player it simulates is, once per tick.
 *
 * <p>{@code docs/player-border-handover.md} line 15: "Both sides receive the same player inputs and current player
 * state, including position, rotation, velocity, health, inventory, and effects." The child simulates the player, so the
 * position their client is shown has to come from here; nothing else on the real server moves a frozen player.
 *
 * <p>One position per tick and no more: a second call inside the same tick is refused rather than sent, because the
 * client cannot use two positions for one tick and the link is not a queue. A tick that does not advance is refused the
 * same way, so a stalled child cannot flood the real server by repeating itself.
 *
 * <p>Server thread only. The caller reads the player and hands the position here; it does not frame, send or decide
 * who receives it, and it never touches the game, so its whole rule is unit-testable.
 */
public final class ChildPositionPublisher {
	/** Where one tick's position goes. */
	public interface Sends {
		void position(PlayerPosition position);
	}

	private final UUID sessionId;
	private final UUID playerId;
	private long lastTick = Long.MIN_VALUE;

	public ChildPositionPublisher(UUID sessionId, UUID playerId) {
		this.sessionId = Objects.requireNonNull(sessionId, "sessionId");
		this.playerId = Objects.requireNonNull(playerId, "playerId");
	}

	/**
	 * Publish this player's position for this tick.
	 *
	 * @return whether a position was published; false for a tick that did not advance past the last one published
	 */
	public boolean publish(PlayerPosition position, Sends sends) {
		Objects.requireNonNull(position, "position");
		Objects.requireNonNull(sends, "sends");
		if (!position.playerId().equals(playerId)) {
			throw new IllegalArgumentException("a child publishes only the player it simulates");
		}
		if (!position.sessionId().equals(sessionId)) {
			throw new IllegalArgumentException("a child publishes only for the session it speaks for");
		}
		if (!nextTick(position.tick())) return false;
		sends.position(position);
		return true;
	}

	/**
	 * Whether this tick may publish at all, which is the one-per-tick rule on its own.
	 *
	 * @return false for a tick that does not advance past the last one published
	 */
	public boolean nextTick(long tick) {
		if (tick <= lastTick) return false;
		lastTick = tick;
		return true;
	}

	/** The session this publisher speaks for. */
	public UUID sessionId() {
		return sessionId;
	}

	/** The player this publisher speaks for. */
	public UUID playerId() {
		return playerId;
	}
}
