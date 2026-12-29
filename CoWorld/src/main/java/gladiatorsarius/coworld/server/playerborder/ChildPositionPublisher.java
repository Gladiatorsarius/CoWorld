package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerPosition;
import net.minecraft.server.level.ServerPlayer;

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
 * <p>Server thread only. It reads the player and hands the message to {@link Sends}; it does not frame, send or decide
 * who receives it.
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
	public boolean publish(ServerPlayer player, long tick, Sends sends) {
		Objects.requireNonNull(player, "player");
		Objects.requireNonNull(sends, "sends");
		if (!player.getUUID().equals(playerId)) {
			throw new IllegalArgumentException("a child publishes only the player it simulates");
		}
		if (!nextTick(tick)) return false;
		sends.position(new PlayerPosition(sessionId, playerId, tick, player.getX(), player.getY(), player.getZ(),
			player.getDeltaMovement().x, player.getDeltaMovement().y, player.getDeltaMovement().z,
			player.getYRot(), player.getXRot(), player.onGround()));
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
