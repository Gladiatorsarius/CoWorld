package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.protocol.PlayerPosition;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The child's position frames: which player it simulates, and one frame per tick onto the link.
 *
 * <p>This is the join between the publisher and the wire. While the child simulates nobody - which is every child that
 * has not been handed a player - a tick costs one null check and writes nothing, so the switch being off costs nothing
 * anywhere.
 *
 * <p>Server thread only. It frames the message and hands it to {@link Sends}; the link, the socket and the real server
 * are not its business.
 */
public final class ChildPositionSender {
	/** Where a framed message goes: the link to the real server. */
	public interface Sends {
		void frame(byte[] frame);
	}

	private ChildPositionPublisher publisher;
	private ServerPlayer player;

	/** Start simulating this player for that session, replacing whoever this child simulated before. */
	public void simulate(ServerPlayer player, UUID sessionId) {
		Objects.requireNonNull(player, "player");
		this.player = player;
		this.publisher = new ChildPositionPublisher(Objects.requireNonNull(sessionId, "sessionId"), player.getUUID());
	}

	/**
	 * Stop simulating: the player went home, and their position is the real server's again.
	 *
	 * <p>The player is taken out of this child's level as well. It was registered with that level, so leaving it there
	 * would keep it ticked and saved for a player who is no longer this child's to simulate.
	 */
	public void stop() {
		ServerPlayer going = player;
		player = null;
		publisher = null;
		if (going != null) {
			going.level().removePlayerImmediately(going, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
		}
	}

	/** Whether this child is simulating a player at all. */
	public boolean simulating() {
		return player != null;
	}

	/** The session this child simulates for, or empty when it simulates nobody. */
	public Optional<UUID> sessionId() {
		ChildPositionPublisher current = publisher;
		return current == null ? Optional.empty() : Optional.of(current.sessionId());
	}

	/** The player this child simulates, for a caller that has to read or move them. */
	public Optional<ServerPlayer> simulated() {
		return Optional.ofNullable(player);
	}

	/**
	 * Publish this tick's position, if there is a player and this tick has not already been published.
	 *
	 * @return whether a frame was produced
	 */
	public boolean tick(long tick, Sends sends) {
		Objects.requireNonNull(sends, "sends");
		ChildPositionPublisher current = publisher;
		ServerPlayer simulated = player;
		if (current == null || simulated == null) return false;
		return current.publish(simulated, tick, position -> sends.frame(frame(position)));
	}

	/** One position as the link carries it. */
	static byte[] frame(PlayerPosition position) {
		return HandoverRelay.frame(position);
	}
}
