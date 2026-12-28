package gladiatorsarius.coworld.server.handover;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * Starts a hand-back of everything one session owns, one whole unit at a time.
 *
 * <p>This is what a trigger calls once it has decided that a session must offload less: sustained high ping, a radius
 * reduced to zero, a player leaving the chunks it owns. It begins an attempt per unit through the coordinator, which
 * reserves the unit, sends the offer and owns every phase after that; the stop is answered by the hand-back rule
 * ({@link HandBackEligibility}) because the coordinator marks these attempts as the caller's own.
 *
 * <p>Whole units only: a unit whose members are not all committed to that session is skipped rather than split, and a
 * chunk the topology cannot place in a unit is skipped too, because a partial set is exactly what
 * {@code docs/redstone.md} forbids. Attempts are bounded per call so one trigger cannot reserve a whole radius in a
 * single tick; the caller calls again on a later tick for the rest.
 *
 * <p>It decides no eligibility beyond ownership and grants no authority. Server thread only.
 */
public final class SessionHandBack {
	/** The whole unit a chunk belongs to, or null when the topology cannot prove one. */
	@FunctionalInterface
	public interface Units {
		TransferUnit unitOf(Identifier dimension, ChunkPos chunk);
	}

	/** What one call started, and how many chunks it could not turn into an attempt. */
	public record Started(List<Long> attempts, List<TransferUnit> units, int skipped) {
		public Started {
			attempts = List.copyOf(attempts);
			units = List.copyOf(units);
			if (skipped < 0) throw new IllegalArgumentException("negative skip count");
			if (attempts.size() != units.size()) throw new IllegalArgumentException("attempt without its unit");
		}

		public int begun() {
			return attempts.size();
		}
	}

	private SessionHandBack() {
	}

	/**
	 * Begin up to {@code maxAttempts} attempts that return this session's units to the real server.
	 *
	 * @param units the topology lookup, which must answer the complete component for a member
	 */
	public static Started start(OwnershipLedger ledger, HandoverCoordinator handovers, Units units,
			OwnershipLedger.SubServer session, long now, int maxAttempts) {
		Objects.requireNonNull(ledger, "ledger");
		Objects.requireNonNull(handovers, "handovers");
		Objects.requireNonNull(units, "units");
		Objects.requireNonNull(session, "session");
		if (maxAttempts <= 0) throw new IllegalArgumentException("non-positive attempt bound");
		var attempts = new ArrayList<Long>(maxAttempts);
		var begun = new ArrayList<TransferUnit>(maxAttempts);
		var seen = new HashSet<TransferUnit>();
		int skipped = 0;
		for (var entry : ledger.ownedChunks(session).entrySet()) {
			for (var chunk : entry.getValue()) {
				if (attempts.size() >= maxAttempts) return new Started(attempts, begun, skipped);
				var unit = units.unitOf(entry.getKey(), chunk);
				if (unit == null || !everyMemberOwnedBy(ledger, session, unit)) {
					skipped++;
					continue;
				}
				if (!seen.add(unit)) continue;
				var started = handovers.begin(unit, session, OwnershipLedger.RealServer.INSTANCE, now);
				if (started.isPresent()) {
					attempts.add(started.get().id());
					// The unit travels with its attempt so the caller can say what the destination looks like.
					begun.add(unit);
				} else {
					skipped++;
				}
			}
		}
		return new Started(attempts, begun, skipped);
	}

	/** Every member of the unit is committed to that session, so the unit can travel whole. */
	private static boolean everyMemberOwnedBy(OwnershipLedger ledger, OwnershipLedger.SubServer session,
			TransferUnit unit) {
		for (var member : unit.chunks()) {
			if (!session.equals(ledger.ownership(unit.dimension(), member).owner())) return false;
		}
		return true;
	}
}
