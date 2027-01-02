package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.log.CoWorldLog;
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
	/** The generation the state this child simulated was sent with, so the state it sends back is newer. */
	private long generation;

	/** Start simulating this player for that session, replacing whoever this child simulated before. */
	public void simulate(ServerPlayer player, UUID sessionId) {
		simulate(player, sessionId, 0L);
	}

	/** Start simulating this player for that session, from a state sent with that generation. */
	public void simulate(ServerPlayer player, UUID sessionId, long destinationGeneration) {
		Objects.requireNonNull(player, "player");
		this.player = player;
		this.generation = destinationGeneration;
		this.publisher = new ChildPositionPublisher(Objects.requireNonNull(sessionId, "sessionId"), player.getUUID());
	}

	/**
	 * Stop simulating: the player went home, and their position is the real server's again.
	 *
	 * <p>The player is taken out of this child's level as well. It was registered with that level, so leaving it there
	 * would keep it ticked and saved for a player who is no longer this child's to simulate.
	 */
	public void stop(Sends sends) {
		Objects.requireNonNull(sends, "sends");
		ServerPlayer going = player;
		ChildPositionPublisher current = publisher;
		player = null;
		publisher = null;
		if (going == null || current == null) return;
		// The state goes home before the player is taken out of the level, and it goes whole: this is the last moment
		// the child's copy exists, so it is the only moment its inventory, experience and position can still be read.
		// docs/player-border-handover.md line 17: the state moves whole or the transfer is refused, and only then does
		// authority come home - so a state that cannot be read here sends nothing and the player stays frozen.
		try {
			var state = new ServerPlayerTarget(going).state();
			var transfer = new gladiatorsarius.coworld.common.protocol.PlayerStatePackets.Transfer(going.getUUID(),
				current.sessionId(), going.level().getGameTime(), going.level().dimension().identifier(),
				state.velocityX(), state.velocityY(), state.velocityZ(), generation + 1, false,
				ServerPlayerStateTransfer.write(state.savedData()),
				ServerPlayerStateTransfer.write(state.cursorStack()));
			sends.frame(HandoverRelay.frame(transfer));
		} catch (RuntimeException unreadable) {
			// The state could not be read or could not be framed. Nothing is sent, which is the whole-or-refuse rule:
			// the real server keeps its freeze and its deadline is what recovers the player. This must not leave the
			// child's tick - a throw here takes the tick down and leaves the player registered in this level for good.
			CoWorldLog.debug("[subserver] state for a released player did not read player={} reason={}",
				going.getUUID(), unreadable.getMessage());
		} finally {
			// Either way this child is done with the player: the state went home, or it never will and the real
			// server's deadline decides what happens next.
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
		return current.publish(new PlayerPosition(current.sessionId(), simulated.getUUID(), tick, simulated.getX(),
			simulated.getY(), simulated.getZ(), simulated.getYRot(), simulated.getXRot()),
			position -> sends.frame(frame(position)));
	}

	/** One position as the link carries it. */
	static byte[] frame(PlayerPosition position) {
		return HandoverRelay.frame(position);
	}
}
