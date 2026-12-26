package gladiatorsarius.coworld.server.ownership;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * Real-server authority for single-source handovers. Use on one serialized server thread, including
 * reads. The caller owns eligibility, exact topology, authenticated sessions, snapshot/delta
 * verification and delivery of stop, abort and commit. This ledger does not run or install state.
 */
public final class OwnershipLedger {
	public sealed interface Owner permits RealServer, SubServer {}
	public enum RealServer implements Owner { INSTANCE }

	/** The accepted session ID, not the player ID, so reconnecting cannot inherit authority. */
	public record SubServer(UUID sessionId) implements Owner {
		public SubServer {
			Objects.requireNonNull(sessionId, "sessionId");
		}
	}

	public record Ownership(Owner owner, long generation) {}

	/** Attempt identity is never reused within this ledger. Generations identify the source chunks. */
	public record Offer(long id, TransferUnit unit, Owner source, Owner destination,
			Map<ChunkPos, Long> sourceGenerations, long offeredAt) {
		public Offer {
			sourceGenerations = Map.copyOf(sourceGenerations);
		}
	}

	/** A completed logical tick and the installed versions of every member, including unchanged chunks. */
	public record Boundary(long completedTick, Map<ChunkPos, Long> versions) {
		public Boundary {
			if (completedTick < 0) throw new IllegalArgumentException("negative completed tick");
			versions = Map.copyOf(versions);
			for (long version : versions.values()) {
				if (version < 0) throw new IllegalArgumentException("negative chunk version");
			}
		}
	}

	/**
	 * The source reports both the last completed tick when it received stop and the actual stopped
	 * boundary. The state ID correlates the exact marker and verified installed state; it is not an
	 * integrity check. The caller must bind it to verified state, never infer it from expected metadata.
	 */
	public record FinalState(long lastCompletedTickAtStop, Boundary boundary, UUID stateId) {
		public FinalState {
			Objects.requireNonNull(boundary, "boundary");
			Objects.requireNonNull(stateId, "stateId");
		}
	}

	public record Commit(Offer offer, Ownership ownership, FinalState installed, long nextLogicalTick) {}

	/**
	 * Retire the attempt at both endpoints. If cancelStop is set, cancel any pending stop or resume
	 * the old owner from its actual stopped state. The source may have stopped before its marker
	 * reached the ledger, so an absent marker does not remove the obligation to cancel that stop.
	 */
	public record Abort(Offer offer, boolean cancelStop, Optional<FinalState> stopped) {}

	private enum Phase { PREPARING, READY, STOP_REQUESTED, STOPPED }
	private record Chunk(Identifier dimension, ChunkPos position) {
		private Chunk {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
		}
	}
	private record Committed(Ownership ownership, long completedTick, long version) {}

	private static final Ownership INITIAL = new Ownership(RealServer.INSTANCE, 0);
	private final Map<Chunk, Committed> committed = new HashMap<>();
	private final Set<Chunk> reserved = new HashSet<>();
	private final Map<Long, Attempt> attempts = new LinkedHashMap<>();
	private final long timeoutTicks;
	private long lastId;

	public OwnershipLedger(long timeoutTicks) {
		if (timeoutTicks <= 0) throw new IllegalArgumentException("non-positive offer timeout");
		this.timeoutTicks = timeoutTicks;
	}

	/** The committed owner remains unchanged while stopped; only the source role may stop/resume ticks. */
	public Ownership ownership(Identifier dimension, ChunkPos position) {
		var current = committed.get(new Chunk(dimension, position));
		return current == null ? INITIAL : current.ownership();
	}

	/**
	 * Reserve every member and start the timeout when sending the first offer (not on retransmit).
	 * Pass nonnegative, nondecreasing real-server ticks throughout this ledger's lifetime. No offer
	 * is created for overlapping reservations, mixed sources, or a unit already at its destination.
	 */
	public Optional<Offer> offer(TransferUnit unit, Owner source, Owner destination, long now) {
		Objects.requireNonNull(unit, "unit");
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(destination, "destination");
		if (now < 0) throw new IllegalArgumentException("negative server tick");
		if (source.equals(destination)) return Optional.empty();
		var sourceGenerations = new HashMap<ChunkPos, Long>();
		long maxGeneration = 0;
		for (var position : unit.chunks()) {
			var chunk = new Chunk(unit.dimension(), position);
			if (reserved.contains(chunk)) return Optional.empty();
			var previous = committed.get(chunk);
			var current = previous == null ? INITIAL : previous.ownership();
			if (!source.equals(current.owner()) || current.generation() == Long.MAX_VALUE) return Optional.empty();
			sourceGenerations.put(position, current.generation());
			maxGeneration = Math.max(maxGeneration, current.generation());
		}
		lastId = Math.incrementExact(lastId);
		var offer = new Offer(lastId, unit, source, destination, sourceGenerations, now);
		var attempt = new Attempt(offer, maxGeneration + 1);
		attempts.put(offer.id(), attempt);
		for (var position : unit.chunks()) reserved.add(new Chunk(unit.dimension(), position));
		return Optional.of(offer);
	}

	/** Record explicitly installed snapshot/deltas reported by the authenticated destination. */
	public boolean ready(Offer offer, Owner reporter, Boundary installed, long now) {
		var attempt = inPhase(offer, Phase.PREPARING, now);
		if (attempt == null || !offer.destination().equals(reporter) || installed == null
				|| !offer.unit().chunks().equals(installed.versions().keySet())) return false;
		for (var entry : installed.versions().entrySet()) {
			var previous = committed.get(new Chunk(offer.unit().dimension(), entry.getKey()));
			if (previous != null && (installed.completedTick() < previous.completedTick()
					|| entry.getValue() < previous.version()
					|| installed.completedTick() == previous.completedTick() && entry.getValue() != previous.version())) return false;
		}
		attempt.ready = installed;
		attempt.phase = Phase.READY;
		return true;
	}

	/** On success send stop once, after rechecking unit eligibility including the occupied-chunk rule. */
	public boolean requestStop(Offer offer, boolean eligible, long now) {
		var attempt = inPhase(offer, Phase.READY, now);
		if (!eligible || attempt == null) return false;
		attempt.phase = Phase.STOP_REQUESTED;
		return true;
	}

	/** Record the authenticated source's final marker after it processes this attempt's stop. */
	public boolean sourceStopped(Offer offer, Owner reporter, FinalState stopped, long now) {
		var attempt = inPhase(offer, Phase.STOP_REQUESTED, now);
		if (attempt == null || !offer.source().equals(reporter) || stopped == null) return false;
		var boundary = stopped.boundary();
		if (boundary.completedTick() == Long.MAX_VALUE || stopped.lastCompletedTickAtStop() < attempt.ready.completedTick()
				|| boundary.completedTick() - 1 != stopped.lastCompletedTickAtStop()
				|| !offer.unit().chunks().equals(boundary.versions().keySet())) return false;
		for (var entry : attempt.ready.versions().entrySet()) {
			if (boundary.versions().get(entry.getKey()) < entry.getValue()) return false;
		}
		attempt.stopped = stopped;
		attempt.phase = Phase.STOPPED;
		return true;
	}

	/**
	 * Commit only on the destination's explicit, exact install confirmation. All members change
	 * together on the server thread and receive a common generation newer than every source member.
	 */
	public Optional<Commit> destinationInstalled(Offer offer, Owner reporter, FinalState installed, long now) {
		var attempt = inPhase(offer, Phase.STOPPED, now);
		if (attempt == null || !offer.destination().equals(reporter) || !attempt.stopped.equals(installed)) {
			return Optional.empty();
		}
		var ownership = new Ownership(offer.destination(), attempt.nextGeneration);
		var boundary = installed.boundary();
		for (var entry : boundary.versions().entrySet()) {
			committed.put(new Chunk(offer.unit().dimension(), entry.getKey()),
				new Committed(ownership, boundary.completedTick(), entry.getValue()));
		}
		attempts.remove(offer.id());
		release(offer);
		return Optional.of(new Commit(offer, ownership, installed, boundary.completedTick() + 1));
	}

	public Optional<Abort> abort(Offer offer) {
		var attempt = find(offer);
		if (attempt == null) return Optional.empty();
		attempts.remove(offer.id());
		return Optional.of(retire(attempt));
	}

	/** Process on server ticks and dispatch every returned abort. Unsent expiry cannot authorize commit. */
	public List<Abort> expire(long now) {
		if (attempts.isEmpty()) return List.of();
		var iterator = attempts.values().iterator();
		ArrayList<Abort> expired = null;
		while (iterator.hasNext()) {
			var attempt = iterator.next();
			if (!expired(attempt, now)) break;
			if (expired == null) expired = new ArrayList<>();
			iterator.remove();
			expired.add(retire(attempt));
		}
		return expired == null ? List.of() : List.copyOf(expired);
	}

	private Attempt find(Offer offer) {
		if (offer == null) return null;
		var attempt = attempts.get(offer.id());
		return attempt != null && attempt.offer.equals(offer) ? attempt : null;
	}

	private Attempt inPhase(Offer offer, Phase phase, long now) {
		var attempt = find(offer);
		return attempt != null && attempt.phase == phase && now >= offer.offeredAt() && !expired(attempt, now)
			? attempt : null;
	}

	private boolean expired(Attempt attempt, long now) {
		return now >= attempt.offer.offeredAt() && now - attempt.offer.offeredAt() >= timeoutTicks;
	}

	private Abort retire(Attempt attempt) {
		release(attempt.offer);
		return new Abort(attempt.offer, attempt.phase == Phase.STOP_REQUESTED || attempt.phase == Phase.STOPPED,
			Optional.ofNullable(attempt.stopped));
	}

	private void release(Offer offer) {
		for (var position : offer.unit().chunks()) reserved.remove(new Chunk(offer.unit().dimension(), position));
	}

	private static final class Attempt {
		private final Offer offer;
		private final long nextGeneration;
		private Phase phase = Phase.PREPARING;
		private Boundary ready;
		private FinalState stopped;

		private Attempt(Offer offer, long nextGeneration) {
			this.offer = offer;
			this.nextGeneration = nextGeneration;
		}
	}
}
