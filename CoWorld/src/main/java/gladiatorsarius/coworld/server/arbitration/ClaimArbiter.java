package gladiatorsarius.coworld.server.arbitration;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Ranks one complete transfer unit in one arbitration round. Never reserves, releases or commits ownership. */
public record ClaimArbiter(int maxSetChunks, int occupiedReleaseDistance) {
	public ClaimArbiter {
		if (maxSetChunks <= 0 || occupiedReleaseDistance <= 0) throw new IllegalArgumentException("invalid claim limits");
	}

	public record Owner(UUID sessionId) {
		public static final Owner REAL_SERVER = new Owner(null);
	}

	public record State(Owner owner, boolean reserved, boolean occupiedByVanillaPlayer) {
		public State { Objects.requireNonNull(owner, "committed owner"); }
	}

	public record Position(Identifier dimension, double x, double z) {
		public Position {
			Objects.requireNonNull(dimension, "dimension");
			chunkCoordinate(x);
			chunkCoordinate(z);
		}
	}

	public record Claimant(UUID sessionId, UUID playerId, Position position, int radius, boolean accepted, boolean running) {
		public Claimant {
			Objects.requireNonNull(sessionId, "session");
			Objects.requireNonNull(playerId, "player");
			Objects.requireNonNull(position, "position");
			if (radius < 0) throw new IllegalArgumentException("negative effective radius");
		}
	}

	public record Proposal(TransferUnit unit, Owner source, UUID destinationSessionId) {}

	public enum HandBackReason { ROUTINE, CLEAN_SHUTDOWN, FAILURE_RECOVERY, CONSOLIDATION }

	/** Read-only lookups from a consistent ledger, position, topology and readiness sample. */
	public interface View {
		/** The exact component, including isolated singletons; null means topology is not established. */
		TransferUnit completeUnit(Identifier dimension, ChunkPos member);

		/** Null means committed state is unknown. The real server must be identified explicitly. */
		State state(Identifier dimension, ChunkPos chunk);

		/** The authoritative player sample for this source session; null if unavailable. */
		Position ownerPosition(UUID sessionId);

		/** Verified snapshot and ordered catch-up to a known boundary for every member of this unit. */
		boolean caughtUp(UUID sessionId, TransferUnit unit);

		/**
		 * Whether this session may claim this unit although it lies outside the session's requested square, which is
		 * {@code offload_level=maximum}'s away claim (docs/configs.md). A view with no such evidence answers no, and
		 * that answer is the documented default level.
		 */
		default boolean awayClaimable(UUID sessionId, TransferUnit unit) {
			return false;
		}
	}

	/**
	 * Supply the eligible round's end-of-tick samples (one live session per player). The caller processes
	 * rounds in order and reserves the winner atomically via the ledger before considering a later round.
	 * Before final stop, recheck the chosen claimant against a fresh view. The ledger must validate the
	 * same live attempt and exact unit before the view ignores that attempt's own reservation.
	 */
	public List<Proposal> rank(Identifier dimension, ChunkPos member, View view, List<Claimant> candidates) {
		Claimable claimable = claimable(dimension, member, view);
		if (claimable == null) return List.of();
		TransferUnit unit = claimable.unit();
		Owner source = claimable.source();

		var ranked = new ArrayList<Ranked>();
		for (Claimant candidate : candidates) {
			if (!eligible(unit, source, view, candidate)) continue;
			ranked.add(new Ranked(candidate, unit));
		}
		ranked.sort((first, second) -> compare(unit, first, second));
		return ranked.stream().map(result -> new Proposal(unit, source, result.claimant.sessionId)).toList();
	}

	/**
	 * The one proposal {@link #rank} would put first, or null when the unit is not claimable or no candidate is
	 * eligible. A claim round adopts only the winner of each unit, so ranking the whole candidate list there paid
	 * for a comparison sort and one proposal per candidate to read the first element.
	 */
	public Proposal winner(Identifier dimension, ChunkPos member, View view, List<Claimant> candidates) {
		Claimable claimable = claimable(dimension, member, view);
		if (claimable == null) return null;
		TransferUnit unit = claimable.unit();
		Owner source = claimable.source();
		Ranked best = null;
		for (Claimant candidate : candidates) {
			if (!eligible(unit, source, view, candidate)) continue;
			var ranked = new Ranked(candidate, unit);
			if (best == null || compare(unit, ranked, best) < 0) best = ranked;
		}
		return best == null ? null : new Proposal(unit, source, best.claimant.sessionId);
	}

	/** A unit both entry points agree is claimable, with the source it would be taken from. */
	private record Claimable(TransferUnit unit, Owner source) {
	}

	/**
	 * The unit and its source, or null when the unit cannot be claimed at all. Both entry points start here, so the
	 * rules for resolving a unit and for finding a source that may give it up are written once.
	 */
	private Claimable claimable(Identifier dimension, ChunkPos member, View view) {
		TransferUnit unit = resolveUnit(dimension, member, view);
		if (unit == null || unit.chunks().size() > maxSetChunks) return null;
		Owner source = transferableSource(unit, view, HandBackReason.ROUTINE, true);
		return source == null ? null : new Claimable(unit, source);
	}

	/** Whether this candidate may take this unit from this source, as both entry points decide it. */
	private boolean eligible(TransferUnit unit, Owner source, View view, Claimant candidate) {
		return candidate.accepted && candidate.running && !candidate.sessionId.equals(source.sessionId)
			&& (requests(unit, candidate.position, candidate.radius) || view.awayClaimable(candidate.sessionId, unit))
			&& view.caughtUp(candidate.sessionId, unit);
	}

	/**
	 * Transfer preflight only. The caller has established the trigger and still needs the handover or recovery
	 * protocol. For routine shrink, test the current complete unit with requests before proposing hand-back.
	 */
	public boolean allowsHandBack(Identifier dimension, ChunkPos member, View view, HandBackReason reason) {
		TransferUnit unit = resolveUnit(dimension, member, view);
		Owner source = unit == null ? null : transferableSource(unit, view, Objects.requireNonNull(reason), false);
		return source != null && source.sessionId != null;
	}

	/** A unit is requested if any member touches the inclusive square; a zero radius requests nothing. */
	public static boolean requests(TransferUnit unit, Position position, int radius) {
		if (radius <= 0 || !unit.dimension().equals(position.dimension)) return false;
		int x = chunkCoordinate(position.x);
		int z = chunkCoordinate(position.z);
		for (ChunkPos chunk : unit.chunks()) {
			if (chunkDistance(x, z, chunk) <= radius) return true;
		}
		return false;
	}

	private static TransferUnit resolveUnit(Identifier dimension, ChunkPos member, View view) {
		TransferUnit unit = view.completeUnit(dimension, member);
		return unit != null && dimension.equals(unit.dimension()) && unit.chunks().contains(member) ? unit : null;
	}

	private Owner transferableSource(TransferUnit unit, View view, HandBackReason reason, boolean claim) {
		Owner source = null;
		boolean occupied = false;
		Position oldPosition = null;
		for (ChunkPos chunk : unit.chunks()) {
			State state = view.state(unit.dimension(), chunk);
			if (state == null || state.reserved) return null;
			if (reason == HandBackReason.CONSOLIDATION) {
				if (state.owner.sessionId != null) source = state.owner;
			} else if (source == null) {
				source = state.owner;
			} else if (!source.equals(state.owner)) {
				return null;
			}
			if (reason != HandBackReason.ROUTINE || !state.occupiedByVanillaPlayer) continue;
			occupied = true;
			if (source.sessionId == null) return null;
			if (oldPosition == null) {
				oldPosition = view.ownerPosition(source.sessionId);
				if (oldPosition == null || !unit.dimension().equals(oldPosition.dimension)) return null;
			}
			if (!movedBeyond(chunk, oldPosition, occupiedReleaseDistance)) return null;
		}
		// A newcomer cannot take an existing claim merely because its old owner moved.
		return claim && source != null && source.sessionId != null && !occupied ? null : source;
	}

	private static int chunkCoordinate(double blocks) {
		double chunk = Math.floor(Math.floor(blocks) / 16.0);
		if (!Double.isFinite(chunk) || chunk < Integer.MIN_VALUE || chunk > Integer.MAX_VALUE) {
			throw new IllegalArgumentException("position outside chunk coordinate range");
		}
		return (int) chunk;
	}

	/**
	 * Whether the old owner's player has moved strictly farther than {@code distance} chunks from this member:
	 * {@code max(abs(dx), abs(dz))} between chunk coordinates, so equality stays protected. The caller checks that
	 * the position is in the unit's dimension; a position in another dimension measures nothing.
	 */
	public static boolean movedBeyond(ChunkPos member, Position ownerPosition, int distance) {
		return chunkDistance(member, ownerPosition) > distance;
	}

	/** {@code max(abs(dx), abs(dz))} in chunks between a member and a position, floored for negatives too. */
	public static long chunkDistance(ChunkPos member, Position position) {
		return chunkDistance(chunkCoordinate(position.x()), chunkCoordinate(position.z()), member);
	}

	private static long chunkDistance(int x, int z, ChunkPos chunk) {
		return Math.max(Math.abs((long) x - chunk.x()), Math.abs((long) z - chunk.z()));
	}

	private static int compare(TransferUnit unit, Ranked first, Ranked second) {
		var firstClaim = first.claimant;
		var secondClaim = second.claimant;
		int distanceOrder = Double.compare(first.distance, second.distance);
		// Subtraction, products and addition can round close scores into a tie or the wrong order. Only pay for exact
		// arithmetic when the scores are within that rounding envelope: outside it the doubles are many ulp apart and
		// their order is the exact order.
		if (insideRoundingEnvelope(first.distance, second.distance)) {
			distanceOrder = first.exactDistance(unit).compareTo(second.exactDistance(unit));
		}
		if (distanceOrder != 0) return distanceOrder;
		int high = Long.compareUnsigned(firstClaim.playerId.getMostSignificantBits(), secondClaim.playerId.getMostSignificantBits());
		return high != 0 ? high : Long.compareUnsigned(firstClaim.playerId.getLeastSignificantBits(), secondClaim.playerId.getLeastSignificantBits());
	}

	/**
	 * Whether two squared distances are close enough that their doubles could order them wrongly. The envelope is a
	 * threshold and not a decision: at its edge the doubles are still 8 ulp apart, which is more than subtraction,
	 * two products and an addition of these magnitudes can round, so both sides of the edge answer the same order.
	 */
	private static boolean insideRoundingEnvelope(double first, double second) {
		return Math.abs(first - second) <= 8 * Math.ulp(Math.max(first, second));
	}

	private static BigDecimal exactSquaredDistance(TransferUnit unit, Position player) {
		// Use exact representations of the supplied binary positions, not their rounded decimal strings.
		var x = new BigDecimal(player.x);
		var z = new BigDecimal(player.z);
		BigDecimal best = null;
		for (ChunkPos chunk : unit.chunks()) {
			var dx = x.subtract(BigDecimal.valueOf(16L * chunk.x() + 8));
			var dz = z.subtract(BigDecimal.valueOf(16L * chunk.z() + 8));
			var distance = dx.multiply(dx).add(dz.multiply(dz));
			best = best == null ? distance : best.min(distance);
		}
		return best;
	}

	private static final class Ranked {
		private final Claimant claimant;
		/** The squared block distance to the nearest member's centre, for the comparison that runs per sort step. */
		private final double distance;
		private BigDecimal exactDistance;

		private Ranked(Claimant claimant, TransferUnit unit) {
			this.claimant = claimant;
			// The nearest member's centre, as a double: the score the sort compares, with the exact arithmetic kept for
			// the pairs that land inside the rounding envelope below. It is computed here and not in a method of its own
			// because a method whose only answer is this number invites a degenerate return that no test can see - every
			// candidate would tie, and a tie is decided exactly anyway - while the minimum it takes here is a decision a
			// test does make.
			double best = Double.POSITIVE_INFINITY;
			for (ChunkPos chunk : unit.chunks()) {
				double dx = claimant.position.x - (16L * chunk.x() + 8);
				double dz = claimant.position.z - (16L * chunk.z() + 8);
				best = Math.min(best, dx * dx + dz * dz);
			}
			this.distance = best;
		}

		private BigDecimal exactDistance(TransferUnit unit) {
			if (exactDistance == null) exactDistance = exactSquaredDistance(unit, claimant.position);
			return exactDistance;
		}
	}
}
