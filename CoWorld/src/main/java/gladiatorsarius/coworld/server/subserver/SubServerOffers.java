package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

/**
 * The offers this child has been made and not yet finished, which is what authorizes preparing a unit before the commit.
 *
 * <p>{@code docs/handover.md} has the destination load the snapshot and the deltas as preparation and confirm the final
 * state before the real server commits. That means preparation happens while this child owns nothing, so ownership
 * cannot be the authority for it. The offer is: it names the attempt, the unit, the destination session and the source
 * generation of every chunk in the unit, so an install can be authorized for exactly that unit at exactly that
 * generation and nothing else.
 *
 * <p>Every other answer is a refusal, and each is distinguishable so the caller can say why: an attempt this child
 * never received, an offer for another session, a chunk outside the offered unit, and a chunk whose offered source
 * generation is not the one the snapshot names. A stop or an abort drops the offer, and a dropped offer authorizes
 * nothing afterwards.
 *
 * <p>This decides authorization only. It does not install anything, prove that a snapshot matches the offered source,
 * or decide when the real server commits. Server thread only, like the ownership it sits beside.
 */
public final class SubServerOffers {
	/** One offer this child is still preparing. */
	public record Active(TransferUnit unit, UUID destinationSession, Map<ChunkPos, Long> sourceGenerations) {
		public Active {
			Objects.requireNonNull(unit, "unit");
			Objects.requireNonNull(destinationSession, "destination session");
			sourceGenerations = Map.copyOf(sourceGenerations);
		}
	}

	/** Why an install is or is not authorized for one chunk. */
	public enum Verdict {
		/** This attempt was offered this chunk at this source generation. */
		AUTHORIZED,
		/** No active offer has this attempt id. */
		UNKNOWN_ATTEMPT,
		/** The attempt exists but was offered to another session. */
		WRONG_SESSION,
		/** The offered unit does not contain this chunk. */
		NOT_IN_UNIT,
		/** The offered source generation for this chunk is not the one the caller names. */
		GENERATION_MISMATCH
	}

	private final Map<Long, Active> active = new HashMap<>();
	private final Set<Long> retired = new HashSet<>();

	/**
	 * Remember one offer for this child's session.
	 *
	 * <p>An offer addressed to another session is not this child's to hold, and one whose attempt has already been
	 * stopped, aborted, committed or failed authorizes nothing afterwards - so neither is remembered.
	 *
	 * @return false when the attempt is already active or already retired, the offer names no destination session, or
	 * 	it is addressed to a session other than this one
	 */
	public boolean offer(HandoverPackets.Offer offer, UUID session) {
		Objects.requireNonNull(offer, "offer");
		if (session == null) return false;
		if (!session.equals(offer.destination().sessionId())) return false;
		if (retired.contains(offer.attemptId())) return false;
		if (active.containsKey(offer.attemptId())) return false;
		active.put(offer.attemptId(), new Active(offer.unit(), offer.destination().sessionId(),
			offer.sourceGenerations()));
		return true;
	}

	/**
	 * Forget one attempt, whether it was stopped, aborted, committed or failed. The attempt id stays retired, so a
	 * later offer of the same id cannot authorize a second preparation.
	 */
	public boolean retire(long attemptId) {
		if (active.remove(attemptId) == null) return false;
		retired.add(attemptId);
		return true;
	}

	/**
	 * The unit this attempt offered, or empty when no active offer holds it. The commit names the attempt and the
	 * generation, not the unit, so this is where a destination child learns which unit it now owns.
	 */
	public Optional<TransferUnit> offered(long attemptId) {
		Active offer = active.get(attemptId);
		return offer == null ? Optional.empty() : Optional.of(offer.unit());
	}

	/** Whether this attempt may prepare this chunk at this source generation. */
	public Verdict authorize(UUID session, long attemptId, ChunkPos chunk, long generation) {
		Active offer = active.get(attemptId);
		if (offer == null) return Verdict.UNKNOWN_ATTEMPT;
		if (session == null || !offer.destinationSession().equals(session)) return Verdict.WRONG_SESSION;
		if (!offer.unit().chunks().contains(chunk)) return Verdict.NOT_IN_UNIT;
		Long offered = offer.sourceGenerations().get(chunk);
		if (offered == null || offered != generation) return Verdict.GENERATION_MISMATCH;
		return Verdict.AUTHORIZED;
	}

	/**
	 * The source generation this child's active offers record for a chunk, or empty when no active offer covers it or
	 * two of them disagree.
	 *
	 * <p>This exists for the refusal line. An install the authority says no to has to say what it holds instead, or a
	 * generation the offer never named and a unit this child was never offered read the same in the log.
	 */
	public OptionalLong offeredGeneration(UUID session, ChunkPos chunk) {
		if (session == null || chunk == null) return OptionalLong.empty();
		OptionalLong found = OptionalLong.empty();
		for (Active offer : active.values()) {
			if (!offer.destinationSession().equals(session) || !offer.unit().chunks().contains(chunk)) continue;
			Long generation = offer.sourceGenerations().get(chunk);
			if (generation == null) continue;
			if (found.isPresent() && found.getAsLong() != generation) return OptionalLong.empty();
			found = OptionalLong.of(generation);
		}
		return found;
	}

	/**
	 * The one active offer that authorizes preparing this chunk at this source generation, or empty when none does or
	 * more than one does.
	 *
	 * <p>A snapshot names its chunk and the source generation it was captured at, not the attempt that carried it, so
	 * the attempt is what this lookup resolves: the offer whose unit contains the chunk and whose offered source
	 * generation for it is the generation the snapshot names. Two offers for the same chunk at the same generation
	 * would make the attempt a guess, so that case authorizes nothing rather than picking one.
	 */
	public OptionalLong authorizedAttempt(UUID session, ChunkPos chunk, long generation) {
		if (session == null || chunk == null) return OptionalLong.empty();
		long found = Long.MIN_VALUE;
		for (var entry : active.entrySet()) {
			Active offer = entry.getValue();
			if (!offer.destinationSession().equals(session) || !offer.unit().chunks().contains(chunk)) continue;
			// An offer covers every chunk of its unit, so a chunk it names always carries a generation.
			if (!Long.valueOf(generation).equals(offer.sourceGenerations().get(chunk))) continue;
			if (found != Long.MIN_VALUE) return OptionalLong.empty();
			found = entry.getKey();
		}
		return found == Long.MIN_VALUE ? OptionalLong.empty() : OptionalLong.of(found);
	}
}
