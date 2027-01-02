package gladiatorsarius.coworld.client.subserver;

import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class SubServerHandoverRelayTest {
    private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
    private static final ChunkPos WEST = new ChunkPos(-3, 2);
    private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST));

    private final List<byte[]> sent = new ArrayList<>();
    private final List<CustomPacketPayload> relayed = new ArrayList<>();

    @Test
    void sendsAMessageFromTheRealServerToTheChild() {
        var relay = new SubServerHandoverRelay(sent::add, relayed::add);

        relay.toChild(new HandoverPackets.Stop(7L, UNIT));

        assertEquals(1, sent.size());
        assertEquals(HandoverRelay.STOP, sent.getFirst()[0]);
    }

    @Test
    void keepsTheChildsIntakeRoomAndDoesNotRelayItToTheServer() {
        var relay = new SubServerHandoverRelay(sent::add, relayed::add);

        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 64)));

        assertEquals(0, relay.intakeRoom(), "a full intake leaves no room, which is what holds the relay");
        assertEquals(0, relayed.size(), "the intake room is this client's business, not the real server's");

        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 10)));

        assertEquals(54, relay.intakeRoom(), "the room the child reports is what the relay waits on");
        assertEquals(0, relayed.size());
        assertEquals(2, relay.intakeRoomReports(), "each report is counted, so a client cannot outrun the intake");
    }

    /**
     * The child's first intake room is the first proof it is ticking, and the client attests a running child on
     * exactly that: attesting earlier - at launch, or when the loopback link comes up - told the real server a session
     * was an offer destination while the child was still loading its world, and run 53339990087 offered four units to a
     * child whose first tick was seven seconds later.
     */
    @Test
    void theFirstIntakeRoomIsTheChildSayingItTicks() {
        var relay = new SubServerHandoverRelay(sent::add, relayed::add);
        var ticking = new int[1];
        relay.onChildTicking(() -> {
            ticking[0]++;
            return true;
        });

        assertEquals(0, ticking[0], "nothing has attested a ticking child before the child says anything");

        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 64)));
        assertEquals(1, ticking[0], "the child's first report is the proof it ticks, and it is passed on once");

        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 64)));
        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 0)));
        assertEquals(1, ticking[0], "a child that keeps reporting is not a new child: the attestation is sent once");
    }

    /**
     * A second child is a new child. The attestation is per child, not per client process: a rejoin, or a child that
     * comes back after one died, has to attest itself again, or its session is never a claim or offer destination and
     * nothing ever lands on it (the #695 review: the latch was once per process, and a rejoin's session was never a
     * destination).
     */
    @Test
    void aSecondChildAttestsItselfAgain() {
        var relay = new SubServerHandoverRelay(sent::add, relayed::add);
        var ticking = new int[1];
        relay.onChildTicking(() -> {
            ticking[0]++;
            return true;
        });

        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 0)));
        assertEquals(1, ticking[0]);

        // The child goes away: its room is forgotten, which is also where its attestation is re-armed.
        relay.forgetIntakeRoom();
        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 0)));

        assertEquals(2, ticking[0], "the child that came back after one died never attested itself: " + ticking[0]);
    }

    /** An attestation that could not be sent is asked for again on the child's next report, not lost. */
    @Test
    void anAttestationThatWasNotSentIsAskedForAgain() {
        var relay = new SubServerHandoverRelay(sent::add, relayed::add);
        var attempts = new int[1];
        var sentOnce = new boolean[1];
        relay.onChildTicking(() -> {
            attempts[0]++;
            if (sentOnce[0]) return true;
            sentOnce[0] = true;
            return false;
        });

        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 0)));
        assertEquals(1, attempts[0], "the first report asks for the attestation");

        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 0)));
        assertEquals(2, attempts[0], "the attestation was not sent, so the next report asks again");

        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 0)));
        assertEquals(2, attempts[0], "once it is sent, later reports do not attest again");
    }

    @Test
    void keepsEveryNumberOfTheReportItWasGiven() {
        var relay = new SubServerHandoverRelay(sent::add, relayed::add);

        // Distinct, non-zero numbers on purpose: a report carries three facts, and a reader that answered any of them
        // with a default would tell this client the intake is empty, or untouched, when it is neither.
        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 11, 7L)));

        assertEquals(64, relay.intakeCapacity());
        assertEquals(11, relay.intakeWaiting());
        assertEquals(7L, relay.intakeConsumed());
        assertEquals(53, relay.intakeRoom(), "the room is what the two counts leave");
        assertEquals(0, relayed.size(), "the report is this client's business, not the real server's");
    }

    @Test
    void forgetsEveryNumberWhenTheChildThatReportedThemIsGone() {
        var relay = new SubServerHandoverRelay(sent::add, relayed::add);
        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 11, 7L)));

        relay.forgetIntakeRoom();

        assertEquals(-1, relay.intakeCapacity(), "a dead child's capacity is not the next child's");
        assertEquals(-1, relay.intakeWaiting());
        assertEquals(-1L, relay.intakeConsumed(), "and its frame count would read as frames the new child never read");
        assertEquals(-1, relay.intakeRoom());
    }

    @Test
    void forgetsTheRoomWhenTheChildThatReportedItIsGone() {
        var relay = new SubServerHandoverRelay(sent::add, relayed::add);
        relay.fromChild(HandoverRelay.frame(new HandoverPackets.IntakeRoom(64, 10)));
        assertEquals(54, relay.intakeRoom());

        relay.forgetIntakeRoom();

        assertEquals(-1, relay.intakeRoom(), "a room a handed-back child reported must not drain the hold into nothing");
    }

    @Test
    void aBuiltFrameGoesToTheChildAsItStands() throws Exception {
        var relay = new SubServerHandoverRelay(sent::add, relayed::add);
        byte[] frame = {9, 8, 7};

        relay.toChildFrame(frame);

        assertEquals(1, sent.size());
        assertEquals(frame, sent.getFirst());
    }

    @Test
    void aBuiltFrameWithNoChildIsDroppedWithALine() {
        var relay = new SubServerHandoverRelay(null, relayed::add);
        gladiatorsarius.coworld.client.log.CoWorldLog.configure("debug");
        try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldClient")) {
            relay.toChildFrame(new byte[] {1});

            assertEquals("INFO", log.only("[handover] no child to relay to"));
        } finally {
            gladiatorsarius.coworld.client.log.CoWorldLog.configure("info");
        }
        assertEquals(0, sent.size());
    }

    @Test
    void aBuiltFrameTheLinkCannotTakeIsDroppedWithALine() {
        var relay = new SubServerHandoverRelay(frame -> {
            throw new IOException("link closed");
        }, relayed::add);
        gladiatorsarius.coworld.client.log.CoWorldLog.configure("debug");
        try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldClient")) {
            relay.toChildFrame(new byte[] {1});

            assertEquals("INFO", log.only("[handover] relay to the child failed"));
        } finally {
            gladiatorsarius.coworld.client.log.CoWorldLog.configure("info");
        }
    }

    @Test
    void reportsNoRoomBeforeTheChildSaysAnything() {
        var relay = new SubServerHandoverRelay(null, relayed::add);

        assertEquals(-1, relay.intakeRoom(), "an unreported room is not a full one: the relay must not hold on a guess");
    }

    @Test
    void dropsAMessageWhenNoChildRuns() {
        var relay = new SubServerHandoverRelay(null, relayed::add);
        gladiatorsarius.coworld.client.log.CoWorldLog.configure("debug");
        try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldClient")) {
            relay.toChild(new HandoverPackets.Stop(7L, UNIT));

            assertEquals("INFO", log.only("[handover] no child to relay to payload="));
        } finally {
            gladiatorsarius.coworld.client.log.CoWorldLog.configure("info");
        }
        assertEquals(0, sent.size());
    }

    @Test
    void dropsAMessageTheLinkCannotTake() {
        var relay = new SubServerHandoverRelay(frame -> {
            throw new IOException("link closed");
        }, relayed::add);
        gladiatorsarius.coworld.client.log.CoWorldLog.configure("debug");
        try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldClient")) {
            relay.toChild(new HandoverPackets.Stop(7L, UNIT));

            assertEquals("INFO", log.only("[handover] relay to the child failed payload="));
        } finally {
            gladiatorsarius.coworld.client.log.CoWorldLog.configure("info");
        }
        assertEquals(0, sent.size());
    }

    @Test
    void relaysAFrameFromTheChildToTheRealServer() {
        var relay = new SubServerHandoverRelay(null, relayed::add);

        relay.fromChild(HandoverRelay.frame(new HandoverPackets.AbortApplied(7L)));

        assertEquals(1, relayed.size());
        assertInstanceOf(HandoverPackets.AbortApplied.class, relayed.getFirst());
    }

    @Test
    void dropsAFrameTheChildCouldNotHaveSent() {
        var relay = new SubServerHandoverRelay(null, relayed::add);
        gladiatorsarius.coworld.client.log.CoWorldLog.configure("debug");
        try (var log = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldClient")) {
            relay.fromChild(new byte[]{(byte) 99, 0});

            assertEquals("INFO", log.only("[handover] relay from the child failed"));
        } finally {
            gladiatorsarius.coworld.client.log.CoWorldLog.configure("info");
        }

        assertEquals(0, relayed.size());
    }

    @Test
    void keepsRelayingAfterADamagedFrame() {
        var relay = new SubServerHandoverRelay(null, relayed::add);

        relay.fromChild(new byte[]{HandoverRelay.READY});
        relay.fromChild(HandoverRelay.frame(new HandoverPackets.AbortApplied(8L)));

        assertEquals(1, relayed.size());
    }
}
