package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.UUID;

/**
 * Hands one entity group's payload to the player connection of the destination owner.
 *
 * <p>The owner is a session, never a player: a player who reconnects gets a new session, so a payload addressed to
 * the old one is refused instead of being delivered to whoever now holds that player identity. A destination that
 * is the real server needs no payload, and a destination whose player is gone is a refusal, which leaves the group
 * where it is and lets the next completed tick plan it again.
 *
 * <p>Server thread only.
 */
public final class ServerEntityGroupDelivery implements EntityTransferCoordinator.Delivery {
	/** The actual send, so the routing is provable without a connection. */
	public interface Sink {
		void send(ServerPlayer player, GroupPackets.EntityGroupState payload);
	}

	/** The online player for a player identity, or null: the routing is provable without a running server. */
	public interface Players {
		ServerPlayer online(UUID playerId);
	}

	private final Players players;
	private final OwnershipSessions sessions;
	private final Sink sink;

	public ServerEntityGroupDelivery(Players players, OwnershipSessions sessions, Sink sink) {
		this.players = Objects.requireNonNull(players, "players");
		this.sessions = Objects.requireNonNull(sessions, "sessions");
		this.sink = Objects.requireNonNull(sink, "sink");
	}

	@Override
	public boolean send(OwnershipLedger.Owner destination, GroupPackets.EntityGroupState payload) {
		Objects.requireNonNull(payload, "payload");
		if (!(destination instanceof OwnershipLedger.SubServer owner)) return false;
		UUID playerId = sessions.player(owner.sessionId());
		if (playerId == null) return false;
		ServerPlayer player = players.online(playerId);
		if (player == null) return false;
		sink.send(player, payload);
		return true;
	}
}
