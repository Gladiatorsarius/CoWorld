package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ModStateVerdict;

import java.util.UUID;

/**
 * The mod-state evidence a server holds for one session, as a launch verdict for the client's child.
 *
 * <p>This is the seam the handshake asks and the classification produces. It fails closed: a server that has
 * established no evidence answers {@link ModStateVerdict#UNVERIFIED}, and a client launches only on
 * {@link ModStateVerdict#COMPATIBLE}, so an absent verdict refuses the launch instead of permitting it.
 */
public interface ModStateEvidence {
    /** The verdict this server's evidence supports for this session. Never null. */
    ModStateVerdict verdict(UUID sessionId);

    /** No evidence established, so every launch is refused. */
    ModStateEvidence NONE = sessionId -> ModStateVerdict.UNVERIFIED;
}
