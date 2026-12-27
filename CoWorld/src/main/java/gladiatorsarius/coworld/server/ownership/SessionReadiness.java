package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;

import java.util.UUID;

/**
 * Whether one session holds the state a claim needs for a unit.
 *
 * <p>A claim can only rank a session that already has the unit: its snapshot and its ordered catch-up must be
 * verified for the revisions the round sampled. This interface is the seam the sync lane answers and the claim
 * round asks; a session that is not answered as caught up is simply not ranked, which is the safe direction.
 */
public interface SessionReadiness {
    /** Whether this session's snapshot and ordered catch-up for the unit are verified. */
    boolean caughtUp(UUID sessionId, TransferUnit unit);

    /** A readiness that never attests anything, for a server whose sync lane cannot answer yet. */
    SessionReadiness NONE = (sessionId, unit) -> false;
}
