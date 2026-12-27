package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.server.log.CoWorldLog;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Which owner a connected player's chunks belong to.
 *
 * <p>The ledger's owner for a client is its accepted session, not the player: a reconnecting player gets a new
 * session and therefore a new owner, so an old connection cannot inherit authority by keeping the same player
 * identity. This class is the one place that turns a player into that owner, so the claim path, the handover
 * transport and the topology filter cannot disagree about which session is behind a player.
 *
 * <p>A player with no accepted session owns nothing through CoWorld: their chunks are the real server's, which
 * is the same owner every chunk starts under. Nothing here moves ownership or reserves a unit.
 *
 * <p>Server thread only, like the ledger it feeds.
 */
public final class OwnershipSessions {
    private final Map<UUID, OwnershipLedger.SubServer> byPlayer = new HashMap<>();
    private final Map<UUID, UUID> playersBySession = new HashMap<>();

    /**
     * Binds a player to the session the handshake accepted. A second bind for the same player replaces the
     * earlier session, which is what a rejoin looks like: the old session's owner is no longer that player's.
     *
     * @return the owner the player had before, or null when this is their first bind
     */
    public OwnershipLedger.SubServer bind(UUID playerId, UUID sessionId) {
        Objects.requireNonNull(playerId);
        Objects.requireNonNull(sessionId);
        var bound = byPlayer.put(playerId, new OwnershipLedger.SubServer(sessionId));
        playersBySession.put(sessionId, playerId);
        if (bound != null) playersBySession.remove(bound.sessionId(), playerId);
        CoWorldLog.debug("[ownership] session bound player={} session={}", playerId, sessionId);
        return bound;
    }

    /**
     * Drops a player's binding and answers the owner they had. Chunks that owner held keep it until a handover
     * or a disconnect recovery moves them, which is why this returns the owner instead of forgetting it.
     */
    public OwnershipLedger.SubServer unbind(UUID playerId) {
        var bound = byPlayer.remove(Objects.requireNonNull(playerId));
        if (bound != null) {
            playersBySession.remove(bound.sessionId(), playerId);
            CoWorldLog.debug("[ownership] session unbound player={} session={}", playerId, bound.sessionId());
        }
        return bound;
    }

    /** The owner behind a connected player, or the real server when that player has no accepted session. */
    public OwnershipLedger.Owner owner(UUID playerId) {
        var bound = byPlayer.get(playerId);
        return bound == null ? OwnershipLedger.RealServer.INSTANCE : bound;
    }

    /** The session bound to a player, or null when that player has none. */
    public UUID session(UUID playerId) {
        var bound = byPlayer.get(playerId);
        return bound == null ? null : bound.sessionId();
    }

    /** The player bound to an accepted session, or null when no player holds it. */
    public UUID player(UUID sessionId) {
        return playersBySession.get(sessionId);
    }

    /** Whether this player currently has an accepted session. */
    public boolean bound(UUID playerId) {
        return byPlayer.containsKey(playerId);
    }
}
