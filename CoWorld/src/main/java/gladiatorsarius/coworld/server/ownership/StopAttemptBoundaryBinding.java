package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Attempt;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Boundary;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Frontier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Passive binding between one exact {@link OwnershipLedger.Offer} and the typed endpoint attempt the
 * source stop fence uses, plus the projection of an already observed per-member stopped boundary
 * back to the ledger's final-state value. Use on the same serialized server thread that owns the
 * ledger and the endpoint. Nothing here opens an epoch, registers an attempt, arms or applies a
 * stop, mutates a fence or ledger, sends a marker or acknowledgement, or grants tick authority.
 *
 * <p>The caller supplies the epoch it verified, the exact offer, the per-member frontier it captured
 * when the source received this attempt's stop, and the attempt it recorded that boundary under.
 * This class only proves those supplied facts agree: the attempt carries the offer's ID, unit and
 * member generations unchanged; the capture covers every member exactly and is recorded once; the
 * boundary covers exactly the same members, advances each of them one completed tick past the
 * captured frontier, and never regresses a version; and the recording attempt is this attempt.
 *
 * <p>It cannot prove that the capture was taken at stop receipt, that the boundary came from the
 * native source, or that the state ID names verified installed state. The fence holds the accepted
 * stop base privately and returns no receipt for it: a stop answer is a boolean and a cancel answer
 * an optional boundary, never the accepted base with its attempt. A boundary returned by a cancel
 * for this attempt is the strongest passive source, because the fence matched that attempt itself;
 * the pre-stop frontier still comes from the caller. The serialized caller therefore owns that
 * evidence. The state ID is copied through as correlation only, never checked or inferred.
 */
public final class StopAttemptBoundaryBinding {
	private final OwnershipLedger.Offer offer;
	private final Attempt attempt;
	private Map<ChunkPos, Frontier> preStop;
	private boolean projected;

	private StopAttemptBoundaryBinding(OwnershipLedger.Offer offer, Attempt attempt) {
		this.offer = offer;
		this.attempt = attempt;
	}

	/**
	 * Translate an already verified exact ledger offer into the typed endpoint attempt. The unit,
	 * offer ID and every member generation travel unchanged. An offer whose generations do not cover
	 * exactly its unit, a non-positive offer ID, a negative generation or a negative epoch is refused.
	 */
	public static Optional<StopAttemptBoundaryBinding> bind(OwnershipLedger.Offer offer, long epoch) {
		if (offer == null || epoch < 0) return Optional.empty();
		var unit = offer.unit();
		var generations = offer.sourceGenerations();
		if (unit == null || offer.id() <= 0 || !unit.chunks().equals(generations.keySet())) return Optional.empty();
		for (var generation : generations.values()) {
			if (generation == null || generation < 0) return Optional.empty();
		}
		return Optional.of(new StopAttemptBoundaryBinding(offer, new Attempt(epoch, offer.id(), unit, generations)));
	}

	public OwnershipLedger.Offer offer() {
		return offer;
	}

	public Attempt attempt() {
		return attempt;
	}

	/**
	 * Record the frontier the caller observed for every member when the source received this
	 * attempt's stop. Exactly one capture is accepted and it must cover the attempt's unit exactly;
	 * a later or different capture never replaces it.
	 */
	public boolean capturePreStop(Map<ChunkPos, Frontier> frontier) {
		if (preStop != null || frontier == null) return false;
		var copy = new HashMap<ChunkPos, Frontier>();
		for (var entry : frontier.entrySet()) {
			if (entry.getKey() == null || entry.getValue() == null) return false;
			copy.put(entry.getKey(), entry.getValue());
		}
		if (!attempt.unit().chunks().equals(copy.keySet())) return false;
		preStop = Map.copyOf(copy);
		return true;
	}

	/**
	 * Project one already observed stopped boundary back to the ledger's final-state value. The
	 * recording attempt must be this binding's attempt, the boundary must cover exactly the attempt's
	 * members, and every member must have advanced exactly one completed tick from its captured
	 * pre-stop frontier without a version regression. A false extra tick, a stale or substituted
	 * boundary, a different attempt and a second projection are refused. The result is projected once.
	 */
	public Optional<OwnershipLedger.FinalState> projectStopped(Attempt recordedUnder, Boundary observed) {
		if (projected || preStop == null || observed == null || !attempt.equals(recordedUnder)) return Optional.empty();
		var members = attempt.unit().chunks();
		var stopped = observed.chunks();
		if (!members.equals(stopped.keySet())) return Optional.empty();
		var lastCompletedTicksAtStop = new HashMap<ChunkPos, Long>();
		var boundary = new HashMap<ChunkPos, OwnershipLedger.Frontier>();
		for (var member : members) {
			var prior = preStop.get(member);
			var finalFrontier = stopped.get(member);
			if (prior.completedTick() >= Long.MAX_VALUE - 1
					|| finalFrontier.completedTick() != prior.completedTick() + 1
					|| finalFrontier.version() < prior.version()) return Optional.empty();
			lastCompletedTicksAtStop.put(member, prior.completedTick());
			boundary.put(member, new OwnershipLedger.Frontier(finalFrontier.completedTick(), finalFrontier.version()));
		}
		var finalState = new OwnershipLedger.FinalState(lastCompletedTicksAtStop,
				new OwnershipLedger.Boundary(boundary), observed.stateId());
		projected = true;
		return Optional.of(finalState);
	}
}
