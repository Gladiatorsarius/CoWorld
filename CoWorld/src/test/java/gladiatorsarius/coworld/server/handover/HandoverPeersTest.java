package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipSessions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class HandoverPeersTest {
    private static final UUID PLAYER = new UUID(0L, 1L);
    private static final UUID SESSION = new UUID(0L, 2L);
    private static final UUID OTHER_SESSION = new UUID(0L, 3L);

    private final OwnershipSessions sessions = new OwnershipSessions();
    private final List<String> delivered = new ArrayList<>();
    private final HandoverPeers<String> peers = new HandoverPeers<>(sessions,
            player -> player.equals(PLAYER) ? "connection" : null,
            payload -> delivered.add("local"),
            (connection, payload) -> delivered.add(connection));

    @Test
    void deliversToTheRealServerInProcess() {
        peers.apply(OwnershipLedger.RealServer.INSTANCE).deliver(abort(1L));

        assertEquals(List.of("local"), delivered);
    }

    @Test
    void deliversToTheConnectionThatHoldsTheSession() {
        sessions.bind(PLAYER, SESSION);

        peers.apply(new OwnershipLedger.SubServer(SESSION)).deliver(abort(1L));

        assertEquals(List.of("connection"), delivered);
    }

    @Test
    void refusesASessionNoConnectionHolds() {
        assertNull(peers.apply(new OwnershipLedger.SubServer(SESSION)));
    }

    @Test
    void refusesASessionWhosePlayerIsGone() {
        sessions.bind(PLAYER, SESSION);
        sessions.unbind(PLAYER);

        assertNull(peers.apply(new OwnershipLedger.SubServer(SESSION)));
    }

    @Test
    void refusesASessionTheServerNeverBound() {
        sessions.bind(PLAYER, SESSION);

        assertNull(peers.apply(new OwnershipLedger.SubServer(OTHER_SESSION)));
        assertNotNull(peers.apply(new OwnershipLedger.SubServer(SESSION)));
    }

    private static HandoverPackets.Abort abort(long attempt) {
        return new HandoverPackets.Abort(attempt, false, null);
    }
}
