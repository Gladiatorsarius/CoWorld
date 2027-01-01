package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.logcapture.CapturedLog;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OwnershipSessionsTest {
    private static final UUID PLAYER = new UUID(0L, 1L);
    private static final UUID SESSION = new UUID(0L, 2L);
    private static final UUID OTHER_SESSION = new UUID(0L, 3L);

    private final OwnershipSessions sessions = new OwnershipSessions();

    @Test
    void reportsTheRealServerForAPlayerWithoutAnAcceptedSession() {
        assertEquals(OwnershipLedger.RealServer.INSTANCE, sessions.owner(PLAYER));
        assertFalse(sessions.bound(PLAYER));
    }

    @Test
    void bindsAPlayerToTheSessionTheHandshakeAccepted() {
        sessions.bind(PLAYER, SESSION);

        assertEquals(new OwnershipLedger.SubServer(SESSION), sessions.owner(PLAYER));
        assertTrue(sessions.bound(PLAYER));
    }

    @Test
    void givesAReconnectingPlayerTheNewSession() {
        sessions.bind(PLAYER, SESSION);

        var replaced = sessions.bind(PLAYER, OTHER_SESSION);

        assertEquals(new OwnershipLedger.SubServer(SESSION), replaced);
        assertEquals(new OwnershipLedger.SubServer(OTHER_SESSION), sessions.owner(PLAYER));
    }

    @Test
    void answersTheOwnerAplayerHadWhenTheyDisconnect() {
        sessions.bind(PLAYER, SESSION);

        assertEquals(new OwnershipLedger.SubServer(SESSION), sessions.unbind(PLAYER));
        assertEquals(OwnershipLedger.RealServer.INSTANCE, sessions.owner(PLAYER));
        assertNull(sessions.unbind(PLAYER));
    }

    @Test
    void answersTheSessionAPlayerIsBoundTo() {
        sessions.bind(PLAYER, SESSION);

        assertEquals(SESSION, sessions.session(PLAYER));
    }

    @Test
    void answersNoSessionForAPlayerWithoutOne() {
        assertNull(sessions.session(PLAYER));
    }

    @Test
    void answersThePlayerBoundToAnAcceptedSession() {
        sessions.bind(PLAYER, SESSION);

        assertEquals(PLAYER, sessions.player(SESSION));
    }

    @Test
    void answersNoPlayerForASessionNobodyHolds() {
        sessions.bind(PLAYER, SESSION);

        assertNull(sessions.player(OTHER_SESSION));
    }

    @Test
    void bindingAndUnbindingSayWhichPlayerAndSessionTheyMoved() {
        var sessions = new OwnershipSessions();
        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = CapturedLog.attach("CoWorldServer")) {
            sessions.bind(PLAYER, SESSION);
            sessions.unbind(PLAYER);

            assertEquals(java.util.List.of("INFO [ownership] session bound player=" + PLAYER + " session=" + SESSION,
                    "INFO [ownership] session unbound player=" + PLAYER + " session=" + SESSION),
                capture.lines().stream().map(Object::toString).toList(),
                "binding or unbinding was not reported: " + capture.lines());
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
    }
}
