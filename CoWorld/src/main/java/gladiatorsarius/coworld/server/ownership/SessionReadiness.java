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

    /**
     * Whether this session's execution files are admitted, which is what lets a round offer it a unit before its
     * catch-up is finished.
     *
     * <p>The offer is what starts the catch-up: the destination cannot install a unit's chunks before it is offered
     * that unit, and it cannot be caught up before it installs them. Offering to an admitted session breaks that
     * circle. Readiness stays mandatory before the stop and the commit, so an offer made this way still cannot move
     * authority on its own, and the offer timeout aborts the attempt if readiness never arrives.
     */
    default boolean admitted(UUID sessionId) {
        return false;
    }

    /** A readiness that never attests anything, for a server whose sync lane cannot answer yet. */
    SessionReadiness NONE = (sessionId, unit) -> false;
}
