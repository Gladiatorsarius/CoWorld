package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Routes a handover message to the simulation role it is addressed to: in process for the real server, over the
 * play channel to the connection that holds the session for a sub-server.
 *
 * <p>A sub-server session is a client connection, so the payload reaches that player's client and the client
 * forwards it to its own child. An owner whose session no connection holds any more has no peer, which refuses
 * the attempt before anything is reserved instead of reserving a transfer nobody can complete.
 *
 * <p>Nothing here authenticates the other end or decides eligibility: it only names the connection an owner
 * stands for, and the coordinator decides every phase.
 *
 * @param <P> the connection a sub-server session is reached through
 */
public final class HandoverPeers<P> implements Function<OwnershipLedger.Owner, HandoverCoordinator.Peer> {
    private final OwnershipSessions sessions;
    private final Function<UUID, P> online;
    private final Consumer<CustomPacketPayload> local;
    private final BiConsumer<P, CustomPacketPayload> channel;

    public HandoverPeers(OwnershipSessions sessions, Function<UUID, P> online,
                         Consumer<CustomPacketPayload> local, BiConsumer<P, CustomPacketPayload> channel) {
        this.sessions = Objects.requireNonNull(sessions);
        this.online = Objects.requireNonNull(online);
        this.local = Objects.requireNonNull(local);
        this.channel = Objects.requireNonNull(channel);
    }

    @Override
    public HandoverCoordinator.Peer apply(OwnershipLedger.Owner owner) {
        if (owner == OwnershipLedger.RealServer.INSTANCE) {
            return payload -> local.accept(payload);
        }
        if (owner instanceof OwnershipLedger.SubServer subServer) {
            var playerId = sessions.player(subServer.sessionId());
            var connection = playerId == null ? null : online.apply(playerId);
            return connection == null ? null : payload -> channel.accept(connection, payload);
        }
        return null;
    }
}
