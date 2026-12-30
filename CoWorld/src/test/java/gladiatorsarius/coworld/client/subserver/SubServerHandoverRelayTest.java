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
    void reportsNoRoomBeforeTheChildSaysAnything() {
        var relay = new SubServerHandoverRelay(null, relayed::add);

        assertEquals(-1, relay.intakeRoom(), "an unreported room is not a full one: the relay must not hold on a guess");
    }

    @Test
    void dropsAMessageWhenNoChildRuns() {
        var relay = new SubServerHandoverRelay(null, relayed::add);

        relay.toChild(new HandoverPackets.Stop(7L, UNIT));

        assertEquals(0, sent.size());
    }

    @Test
    void dropsAMessageTheLinkCannotTake() {
        var relay = new SubServerHandoverRelay(frame -> {
            throw new IOException("link closed");
        }, relayed::add);

        relay.toChild(new HandoverPackets.Stop(7L, UNIT));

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

        relay.fromChild(new byte[]{(byte) 99, 0});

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
