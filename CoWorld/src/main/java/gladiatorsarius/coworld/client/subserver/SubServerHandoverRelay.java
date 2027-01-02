package gladiatorsarius.coworld.client.subserver;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.io.IOException;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Carries handover messages between the real server and this client's child, over the loopback link.
 *
 * <p>The client is the only endpoint both sides can reach: the real server sends to this connection, and the
 * child is reachable only through its loopback link. So a handover message crosses one hop here, unchanged,
 * in the frame format {@link HandoverRelay} owns.
 *
 * <p>With no child running there is nowhere to send, and a message that arrives then is dropped with a debug
 * line rather than queued: a handover offer that arrives before the child exists has already lost its chance,
 * and replaying it later would act on a transfer the real server may have aborted.
 *
 * <p>A frame the child sends that does not decode is dropped the same way. The reader runs on its own thread,
 * so a damaged frame may never throw out of it and take the link down with it.
 */
public final class SubServerHandoverRelay {
    /** The loopback link to the child, or null when no child is running. */
    @FunctionalInterface
    public interface Link {
        void send(byte[] frame) throws IOException;
    }

    /** The child's own report of its snapshot intake room, or -1 while it has not reported one. */
    private volatile int intakeRoom = -1;
    /** The intake's capacity from that report, or -1 while the child has not reported one. */
    private volatile int intakeCapacity = -1;
    /** What the child said was waiting in its intake, or -1 while it has not reported one. */
    private volatile int intakeWaiting = -1;
    /** How many snapshot frames the child said it had read, or -1 while it has not reported one. */
    private volatile long intakeConsumed = -1L;
    private volatile long intakeRoomReports;
    /**
     * Told once, when the child first reports an intake room. That report is the child's first word after its own
     * world has ticked: everything before it, the process starting and the link coming up included, says only that a
     * child exists. The real server counts a session as an offer destination on that attestation, so attesting at the
     * link let a unit be offered to a child that had not loaded its world yet - run 53339990087 offered four units at
     * 18:37:54 to a child whose first tick was 18:38:01, and the client's own wait expired while it booted.
     */
    private volatile Runnable childTicking = () -> { };

    private final Link link;
    private final Consumer<CustomPacketPayload> toServer;

    public SubServerHandoverRelay(Link link, Consumer<CustomPacketPayload> toServer) {
        this.link = link;
        this.toServer = Objects.requireNonNull(toServer);
    }

    /** Told once, when the child first proves it is ticking, by reporting an intake room. */
    public void onChildTicking(Runnable listener) {
        this.childTicking = listener == null ? () -> { } : listener;
    }

    /** A message from the real server goes to the child, or nowhere when this client runs no child. */
    public void toChild(CustomPacketPayload payload) {
        if (link == null) {
            // The kind is what says which link of the chain this child never got: a marker and an installation
            // attestation are both "no child link" without it, and the two wait on different owners.
            CoWorldLog.debug("[handover] no child to relay to payload={}", payload.type());
            return;
        }
        try {
            link.send(HandoverRelay.frame(payload));
        } catch (IOException | RuntimeException exception) {
            CoWorldLog.debug("[handover] relay to the child failed payload={} reason={}", payload.type(),
                exception.getMessage());
        }
    }

    /**
     * One frame that is already built, sent to the child as it stands. A completed cycle carries its own frame kind
     * and is not a handover payload, so it cannot go through {@link #toChild}; with no child running it is dropped the
     * same way.
     */
    public void toChildFrame(byte[] frame) {
        if (link == null) {
            CoWorldLog.debug("[handover] no child to relay to");
            return;
        }
        try {
            link.send(frame);
        } catch (IOException | RuntimeException exception) {
            CoWorldLog.debug("[handover] relay to the child failed reason={}", exception.getMessage());
        }
    }

    /**
     * The child's snapshot intake room: how many more snapshots it can take before it refuses one, or -1 when it
     * has not said. The client's relay holds while this is zero, so a burst at a join is held rather than refused.
     */
    public int intakeRoom() {
        return intakeRoom;
    }

    /** The intake's capacity from the child's last report, or -1 while it has not reported one. */
    public int intakeCapacity() {
        return intakeCapacity;
    }

    /** What the child's last report said was waiting in its intake, or -1 while it has not reported one. */
    public int intakeWaiting() {
        return intakeWaiting;
    }

    /**
     * How many snapshot frames the child's last report said it had read, whatever it did with them, or -1 while it
     * has not reported one. This is the number the client's own sends are spent against: a report is a level, and
     * spending each one as fresh credit is what put 308 frames on a 64-slot intake in run 53175099615.
     */
    public long intakeConsumed() {
        return intakeConsumed;
    }

    /**
     * Forgets the intake room, because the child that reported it is gone.
     *
     * <p>The room is the only thing that lets the relay drain its hold, and a number a dead child reported would keep
     * draining it into a link that no longer exists: every held snapshot would be framed, find no child and be
     * dropped, once per snapshot for as long as the real server keeps sending them. A child that starts again reports
     * its own room, so nothing here has to guess one.
     */
    public void forgetIntakeRoom() {
        intakeRoom = -1;
        intakeCapacity = -1;
        intakeWaiting = -1;
        intakeConsumed = -1L;
    }

    /**
     * How many room reports this child has sent. A report is the child saying how much it can take right now, so a
     * client that sends more than that between two reports fills an intake the child has not had a tail to drain.
     */
    public long intakeRoomReports() {
        return intakeRoomReports;
    }

    /** A frame from the child goes to the real server; an undecodable one is dropped, never thrown. */
    public void fromChild(byte[] frame) {
        try {
            var payload = HandoverRelay.payload(frame);
            // The intake room is the child's report to this client, not a message for the real server: it is read
            // here and never relayed, because the server neither asked for it nor could act on it.
            if (payload instanceof HandoverPackets.IntakeRoom room) {
                intakeRoom = room.room();
                intakeCapacity = room.capacity();
                intakeWaiting = room.waiting();
                intakeConsumed = room.consumed();
                intakeRoomReports++;
                if (intakeRoomReports == 1) {
                    // Once, and before the frame is dropped: a child that reports a room is ticking, which is the
                    // first moment this client can honestly attest a running child to the real server.
                    var ticking = childTicking;
                    childTicking = () -> { };
                    ticking.run();
                }
                return;
            }
            toServer.accept(payload);
        } catch (RuntimeException exception) {
            CoWorldLog.debug("[handover] relay from the child failed reason={}", exception.getMessage());
        }
    }
}
