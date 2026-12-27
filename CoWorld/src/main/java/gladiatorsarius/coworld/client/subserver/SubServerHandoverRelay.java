package gladiatorsarius.coworld.client.subserver;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.handover.HandoverRelay;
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

    private final Link link;
    private final Consumer<CustomPacketPayload> toServer;

    public SubServerHandoverRelay(Link link, Consumer<CustomPacketPayload> toServer) {
        this.link = link;
        this.toServer = Objects.requireNonNull(toServer);
    }

    /** A message from the real server goes to the child, or nowhere when this client runs no child. */
    public void toChild(CustomPacketPayload payload) {
        if (link == null) {
            CoWorldLog.debug("[handover] no child to relay to");
            return;
        }
        try {
            link.send(HandoverRelay.frame(payload));
        } catch (IOException | RuntimeException exception) {
            CoWorldLog.debug("[handover] relay to the child failed reason={}", exception.getMessage());
        }
    }

    /** A frame from the child goes to the real server; an undecodable one is dropped, never thrown. */
    public void fromChild(byte[] frame) {
        try {
            toServer.accept(HandoverRelay.payload(frame));
        } catch (RuntimeException exception) {
            CoWorldLog.debug("[handover] relay from the child failed reason={}", exception.getMessage());
        }
    }
}
