package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Attempt;

import java.util.Objects;
import java.util.Optional;

/**
 * Passive translation of one already verified exact ledger offer into the typed endpoint attempt the
 * source stop fence uses. Use on the same serialized server thread that owns the ledger and the
 * endpoint. Nothing here opens an epoch, registers an attempt, arms or applies a stop, mutates a
 * fence or ledger, sends a marker or acknowledgement, or grants tick authority.
 *
 * <p>The caller supplies the epoch it verified. The unit, offer ID and every member generation
 * travel unchanged. An offer whose generations do not cover exactly its unit, a non-positive offer
 * ID, a negative generation or a negative epoch is refused.
 *
 * <p>This class only translates the offer. Retain this binding and register its attempt object to
 * use it with a fence-issued receipt in {@link ObservedStopProjection}.
 */
public final class StopAttemptBinding {
	private final OwnershipLedger.Offer offer;
	private final Attempt attempt;

	private StopAttemptBinding(OwnershipLedger.Offer offer, Attempt attempt) {
		this.offer = offer;
		this.attempt = attempt;
	}

	/**
	 * Translate an already verified exact ledger offer into the typed endpoint attempt. The epoch is
	 * the caller's verified local epoch; the unit, offer ID and member generations are the offer's.
	 */
	public static Optional<StopAttemptBinding> bind(OwnershipLedger.Offer offer, long epoch) {
		if (offer == null || epoch < 0) return Optional.empty();
		var unit = offer.unit();
		var generations = offer.sourceGenerations();
		if (unit == null || offer.id() <= 0 || !unit.chunks().equals(generations.keySet())) return Optional.empty();
		for (var generation : generations.values()) {
			if (generation == null || generation < 0) return Optional.empty();
		}
		return Optional.of(new StopAttemptBinding(offer, new Attempt(epoch, offer.id(), unit, generations)));
	}

	public OwnershipLedger.Offer offer() {
		return offer;
	}

	public Attempt attempt() {
		return attempt;
	}
}
