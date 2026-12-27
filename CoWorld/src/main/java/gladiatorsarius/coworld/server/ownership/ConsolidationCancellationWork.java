package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.CancelEvidence;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Cancellation;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Endpoint;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Retains cancellation work for one exact timed hold. Route that hold's expiry, explicit abort and
 * cancellation evidence through the same instance on the ledger's owner thread.
 */
final class ConsolidationCancellationWork {
    private final OwnershipLedger ledger;
    private final ConsolidationHold hold;
    private List<Cancellation> pending = List.of();

    ConsolidationCancellationWork(OwnershipLedger ledger, ConsolidationHold hold) {
        this.ledger = Objects.requireNonNull(ledger);
        this.hold = Objects.requireNonNull(hold);
    }

    /** True if expiry entered the abort path, not necessarily if the reservation was released. */
    boolean expire(long now) {
        return retain(ledger.expireConsolidation(hold, now));
    }

    /** True if a new abort was accepted, not necessarily if the reservation was released. */
    boolean abort() {
        return retain(ledger.abortConsolidation(hold));
    }

    /** Immutable snapshot of the original work still pending. Taking or sending it is not terminal. */
    List<Cancellation> pending() {
        return pending;
    }

    /** The caller supplies trusted terminal evidence from the authenticated source, not a bare reply. */
    boolean recordCanceled(Endpoint endpoint, Owner reporter, CancelEvidence evidence) {
        if (pending.stream().noneMatch(work -> work.endpoint() == endpoint)
                || !ledger.recordConsolidationCanceled(endpoint, reporter, evidence)) return false;
        pending = pending.stream().filter(work -> work.endpoint() != endpoint).toList();
        return true;
    }

    private boolean retain(Optional<List<Cancellation>> work) {
        if (work.isEmpty()) return false;
        pending = work.get(); // The ledger returns immutable batches, including an empty batch before exposure.
        return true;
    }
}
