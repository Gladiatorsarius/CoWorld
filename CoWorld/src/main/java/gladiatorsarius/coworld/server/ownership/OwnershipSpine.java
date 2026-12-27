package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.TpsGuard;
import gladiatorsarius.coworld.server.config.CoWorldConfig;
import gladiatorsarius.coworld.server.log.CoWorldLog;

import java.util.Objects;

/**
 * The real server's one ownership ledger, with the arbiter and TPS guard the claim path ranks against.
 *
 * <p>Ownership state has to outlive a single attempt: a reservation, a committed generation and an expiry
 * counter are all read by later ticks, by the topology preview and by the claim path. This holds that state in
 * one place, built once from the server config, so every reader sees the same ledger instead of a per-call
 * copy that would let two parts of the server disagree about who owns a chunk.
 *
 * <p>Only the real server has one: a sub-server is a peer in a transfer, never its coordinator, and its own
 * committed ownership comes from the commit the real server sends.
 *
 * <p>{@link #tick(long)} retires expired attempts. Applying an abort to a peer needs the handover transport, so
 * with no peers connected an expiry retires the reservation and nothing is sent; the transport reports that.
 */
public final class OwnershipSpine {
    private final OwnershipLedger ledger;
    private final ClaimArbiter arbiter;
    private final TpsGuard tpsGuard;

    public OwnershipSpine(OwnershipLedger ledger, ClaimArbiter arbiter, TpsGuard tpsGuard) {
        this.ledger = Objects.requireNonNull(ledger);
        this.arbiter = Objects.requireNonNull(arbiter);
        this.tpsGuard = Objects.requireNonNull(tpsGuard);
    }

    /** The spine this server's config describes. */
    public static OwnershipSpine from(CoWorldConfig config) {
        Objects.requireNonNull(config);
        return new OwnershipSpine(
                new OwnershipLedger(config.handoverOfferTimeoutTicks()),
                new ClaimArbiter(config.redstoneTakeoverMaxChunks(),
                        config.vanillaPlayerHandoverReleaseDistance()),
                new TpsGuard(config.minSubserverTps(), config.subserverTpsWindowTicks()));
    }

    public OwnershipLedger ledger() {
        return ledger;
    }

    public ClaimArbiter arbiter() {
        return arbiter;
    }

    public TpsGuard tpsGuard() {
        return tpsGuard;
    }

    /**
     * Retires every attempt whose timeout passed at {@code now}. Call once per real-server tick, on the server
     * thread, before anything that reads ownership in that tick.
     */
    public void tick(long now) {
        var expired = ledger.expire(now);
        if (!expired.isEmpty()) {
            CoWorldLog.debug("[ownership] attempts expired count={}", expired.size());
        }
    }
}
