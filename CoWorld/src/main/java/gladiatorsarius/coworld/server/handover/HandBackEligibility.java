package gladiatorsarius.coworld.server.handover;

import java.util.Objects;
import java.util.UUID;

import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The stop-time recheck for a hand-back the real server started itself, instead of a claim round's remembered sample.
 *
 * <p>A hand-back is not ranked by an arbitration round, so {@link
 * gladiatorsarius.coworld.server.ownership.ClaimEligibility} has nothing to answer for it. What the stop has to prove
 * is narrower and does not need a round: every member of the unit is still committed to that source, at the
 * generation the attempt recorded, and the occupant rule below allows the transfer.
 *
 * <p>The occupant rule is {@code docs/handover.md}'s: a routine handover must not move a chunk an unmodded player
 * occupies, and the exceptions are clean owner shutdown, failure recovery, required conflicting-redstone
 * consolidation, and a transfer whose old owner's player has moved strictly farther than
 * {@code vanilla_player_handover_release_distance} chunks from the occupied member, measured as
 * {@code max(abs(dx), abs(dz))} between chunk coordinates, so equality stays protected. This class knows the two
 * reasons a server-initiated hand-back can have: {@link Reason#ROUTINE} (overload, high ping, a radius reduced to
 * zero) and {@link Reason#CLEAN_SHUTDOWN}. Failure recovery and consolidation do not travel through a hand-back
 * attempt at all.
 *
 * <p>It reads facts the caller samples at the stop, decides nothing about installation, and never grants authority:
 * the ledger still decides every phase. Server thread only.
 */
public final class HandBackEligibility implements HandoverCoordinator.StopEligibility {
	/** Why this hand-back is running, which decides whether an occupied member may move. */
	public enum Reason {
		/** Overload, sustained high ping, or a radius reduced to zero: the occupant rule applies. */
		ROUTINE,
		/** Clean owner shutdown: an occupied member may move. */
		CLEAN_SHUTDOWN
	}

	/** The live facts the occupant rule needs, sampled at the moment of the stop. */
	public interface Facts {
		/** The old owner's player chunk in this dimension, or null when it cannot be established. */
		ChunkPos ownerChunk(UUID sessionId, Identifier dimension);

		/** Whether an unmodded player occupies this chunk in this dimension. */
		boolean unmoddedPlayerAt(Identifier dimension, ChunkPos chunk);
	}

	private final OwnershipLedger ledger;
	private final Facts facts;
	private final Reason reason;
	private final int releaseDistance;

	public HandBackEligibility(OwnershipLedger ledger, Facts facts, Reason reason, int releaseDistance) {
		this.ledger = Objects.requireNonNull(ledger, "ledger");
		this.facts = Objects.requireNonNull(facts, "facts");
		this.reason = Objects.requireNonNull(reason, "reason");
		if (releaseDistance <= 0) throw new IllegalArgumentException("non-positive release distance");
		this.releaseDistance = releaseDistance;
	}

	@Override
	public boolean stillEligible(OwnershipLedger.Offer offer) {
		if (offer == null || !(offer.source() instanceof OwnershipLedger.SubServer source)) return false;
		if (!ownsEveryMember(offer, source)) return false;
		if (reason == Reason.CLEAN_SHUTDOWN) return true;
		ChunkPos owner = null;
		for (var member : offer.unit().chunks()) {
			if (!facts.unmoddedPlayerAt(offer.unit().dimension(), member)) continue;
			if (owner == null) {
				owner = facts.ownerChunk(source.sessionId(), offer.unit().dimension());
				if (owner == null) return false;
			}
			if (!released(member, owner)) return false;
		}
		return true;
	}

	/** Every member is still committed to that source, at the generation the attempt recorded for it. */
	private boolean ownsEveryMember(OwnershipLedger.Offer offer, OwnershipLedger.SubServer source) {
		for (var member : offer.unit().chunks()) {
			Long recorded = offer.sourceGenerations().get(member);
			if (recorded == null) return false;
			var owned = ledger.ownership(offer.unit().dimension(), member);
			if (!source.equals(owned.owner()) || owned.generation() != recorded) return false;
		}
		return true;
	}

	/** The distance exception: strictly farther than the configured distance, so equality stays protected. */
	private boolean released(ChunkPos member, ChunkPos owner) {
		long distance = Math.max(Math.abs((long) owner.x() - member.x()), Math.abs((long) owner.z() - member.z()));
		return distance > releaseDistance;
	}
}
