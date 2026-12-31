package gladiatorsarius.coworld.server.handover;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The destination's gate for a hand-back snapshot: a client may write real world chunks only as the committed
 * source of a live hand-back attempt, at that attempt's generation, for a chunk that attempt carries.
 *
 * <p>A serverbound snapshot payload is the one message that can overwrite the real server's own world, so every
 * check here is a refusal unless the attempt itself proves the authority: the payload names the session behind the
 * connection that sent it, that session still sources a live attempt on this ledger, the chunk is a member of that
 * attempt's unit, and the generation is the one the attempt recorded for that member. The offer's own timeout
 * bounds how long any of this stays true, and an attempt that committed or aborted stops answering at once.
 *
 * <p>The bytes a session may send for one attempt are bounded by that unit's own size: a member may not send more
 * than {@link SnapshotPackets#SNAPSHOT_LIMIT} across its chunk payload and its parts together, so a client cannot
 * use a small unit to buffer an unbounded stream. A member travels twice, though - its state while the source keeps
 * ticking, and the state at the completed tick the stop named - so the attempt's own allowance is
 * {@link #STATES_PER_MEMBER} states per member and nothing beyond that. A part's count bound is the payload's own
 * ({@link SnapshotPackets#MAX_PARTS}).
 *
 * <p>This class decides acceptance only. It installs nothing, so it does not attest a boundary and does not answer
 * readiness; the caller that holds the destination's install seam does that. Server thread only.
 */
public final class HandBackSnapshotIntake {
	/**
	 * How many complete states one member of an attempt may send: its preparation while the source still ticks, and
	 * the state at the completed tick the stop named. Nothing else is expected of a source, and the attempt's byte
	 * allowance is this many states per member.
	 */
	public static final int STATES_PER_MEMBER = 2;

	/** What the gate decided about one inbound payload. */
	public enum Decision {
		/** The payload comes from the source of a live attempt, at that attempt's generation, for one of its chunks. */
		ACCEPTED,
		/** The payload names a session other than the one behind the connection that sent it. */
		FOREIGN_SESSION,
		/** The session sources no live attempt, so it has no authority to write any chunk. */
		NO_LIVE_ATTEMPT,
		/** The chunk is not a member of any live attempt this session sources. */
		NOT_A_MEMBER,
		/** The generation is not the one the attempt recorded for this member. */
		WRONG_GENERATION,
		/**
		 * The boundary is behind the frontier the real server already installed for this member, so installing it
		 * would roll the chunk back to a state the server has already passed.
		 */
		WRONG_BOUNDARY,
		/** The attempt's unit is already spent: this session sent more than one member's worth for it. */
		OVER_BUDGET
	}

	/**
	 * One decision, with the attempt it was made against and, for an accepted payload, what the buffer did with it.
	 */
	public record Verdict(Decision decision, OwnershipLedger.Offer offer, HandBackSnapshotAssembly.Result stored) {
		public Verdict {
			Objects.requireNonNull(decision, "decision");
		}

		public Verdict(Decision decision, OwnershipLedger.Offer offer) {
			this(decision, offer, null);
		}

		public boolean accepted() {
			return decision == Decision.ACCEPTED;
		}

		/** Whether this payload completed one member, which the install seam may now take. */
		public boolean complete() {
			return stored == HandBackSnapshotAssembly.Result.COMPLETE;
		}
	}

	/**
	 * Where a consolidation attempt's own offer comes from. A consolidation holds the same kind of offer a hand-back
	 * does - a unit, its sources and the generation each member is held at - but it is not one of the ledger's
	 * ordinary offers, so the gate asks this for it instead of finding it in {@code liveAttempts}.
	 */
	@FunctionalInterface
	public interface ConsolidationMembers {
		/** The live consolidation attempt's offer covering this chunk at this generation, or empty when none does. */
		Optional<OwnershipLedger.Offer> offerFor(UUID session, Identifier dimension, ChunkPos chunk, long generation,
				long now);
	}

	private final OwnershipLedger ledger;
	private ConsolidationMembers consolidation = (session, dimension, chunk, generation, now) -> Optional.empty();
	private final HandBackSnapshotAssembly assembly = new HandBackSnapshotAssembly();
	/** Bytes each session has already been allowed for the attempt it is currently sending. */
	private final Map<UUID, Long> spent = new HashMap<>();
	private final Map<UUID, Long> spendingOn = new HashMap<>();

	public HandBackSnapshotIntake(OwnershipLedger ledger) {
		this.ledger = Objects.requireNonNull(ledger, "ledger");
	}

	/** One whole-chunk snapshot payload, as it arrived on the connection behind {@code connectionSession}. */
	public Verdict chunk(UUID connectionSession, UUID payloadSession, Identifier dimension, int x, int z,
			long completedTick, long version, long generation, byte[] canonical, long now) {
		var admitted = admit(connectionSession, payloadSession, dimension, x, z, generation,
			canonical == null ? 0 : canonical.length, now);
		if (!admitted.accepted()) return admitted;
		if (behindTheInstalledFrontier(dimension, x, z, completedTick, version)) {
			return new Verdict(Decision.WRONG_BOUNDARY, admitted.offer());
		}
		var stored = assembly.whole(admitted.offer(), dimension, x, z, completedTick, version, generation, canonical);
		return new Verdict(stored == HandBackSnapshotAssembly.Result.TOO_LARGE
			? Decision.OVER_BUDGET : Decision.ACCEPTED, admitted.offer(), stored);
	}

	/** One part of a chunk snapshot payload, as it arrived on the connection behind {@code connectionSession}. */
	public Verdict part(UUID connectionSession, UUID payloadSession, Identifier dimension, int x, int z, int index,
			int total, long completedTick, long version, long generation, byte[] part, long now) {
		if (total < 1 || total > SnapshotPackets.MAX_PARTS || index < 0 || index >= total) {
			return new Verdict(Decision.NOT_A_MEMBER, null);
		}
		var admitted = admit(connectionSession, payloadSession, dimension, x, z, generation,
			part == null ? 0 : part.length, now);
		if (!admitted.accepted()) return admitted;
		if (behindTheInstalledFrontier(dimension, x, z, completedTick, version)) {
			return new Verdict(Decision.WRONG_BOUNDARY, admitted.offer());
		}
		var stored = assembly.part(admitted.offer(), dimension, x, z, index, total, completedTick, version,
			generation, part);
		return new Verdict(stored == HandBackSnapshotAssembly.Result.TOO_LARGE
			? Decision.OVER_BUDGET : Decision.ACCEPTED, admitted.offer(), stored);
	}

	/**
	 * Whether the boundary a payload carries is behind what the real server already installed for that member. The
	 * source is the committed owner and is ahead of the server by definition, so a boundary below the installed
	 * frontier is either a stale replay or a lie; either way installing it would roll the chunk back.
	 */
	private boolean behindTheInstalledFrontier(Identifier dimension, int x, int z, long completedTick, long version) {
		var frontier = ledger.frontier(dimension, new ChunkPos(x, z));
		return completedTick < frontier.completedTick() || version < frontier.version();
	}

	/** Route a consolidation attempt's members through the same gate. Without one, only ordinary hand-backs pass. */
	public void consolidation(ConsolidationMembers consolidation) {
		this.consolidation = Objects.requireNonNull(consolidation);
	}

	/** The buffer the install seam takes a completed member from. */
	public HandBackSnapshotAssembly assembly() {
		return assembly;
	}

	/** Forget a session's budget and everything it buffered, when its attempt ended or its connection did. */
	public void forget(UUID sessionId) {
		if (sessionId == null) return;
		Long attempt = spendingOn.remove(sessionId);
		spent.remove(sessionId);
		if (attempt != null) assembly.forget(attempt);
	}

	/** Forget every session and every buffered member, when the server stops. */
	public void clear() {
		spent.clear();
		spendingOn.clear();
		assembly.clear();
	}

	private Verdict admit(UUID connectionSession, UUID payloadSession, Identifier dimension, int x, int z,
			long generation, int bytes, long now) {
		if (connectionSession == null || payloadSession == null || dimension == null) {
			return new Verdict(Decision.FOREIGN_SESSION, null);
		}
		if (!connectionSession.equals(payloadSession)) return new Verdict(Decision.FOREIGN_SESSION, null);
		if (bytes < 1) return new Verdict(Decision.NOT_A_MEMBER, null);
		var session = new OwnershipLedger.SubServer(connectionSession);
		var chunk = new ChunkPos(x, z);
		var live = ledger.liveAttempts(session, now);
		for (var offer : live) {
			var admitted = admit(connectionSession, offer, dimension, chunk, generation, bytes);
			if (admitted != null) return admitted;
		}
		// A consolidation attempt is the same shape of authority as a hand-back - one unit, its sources and the
		// generation each member is held at - so its members pass the same checks; only the book that finds it differs.
		var consolidating = consolidation.offerFor(connectionSession, dimension, chunk, generation, now).orElse(null);
		if (consolidating != null) {
			var admitted = admit(connectionSession, consolidating, dimension, chunk, generation, bytes);
			if (admitted != null) return admitted;
		}
		if (live.isEmpty() && consolidating == null) return new Verdict(Decision.NO_LIVE_ATTEMPT, null);
		return new Verdict(Decision.NOT_A_MEMBER, null);
	}

	/**
	 * Whether this one attempt carries the payload, and what it does with that attempt's byte allowance.
	 *
	 * @return the verdict when this attempt is the one that carries the chunk, or null when it does not
	 */
	private Verdict admit(UUID connectionSession, OwnershipLedger.Offer offer, Identifier dimension, ChunkPos chunk,
			long generation, int bytes) {
		TransferUnit unit = offer.unit();
		if (!unit.dimension().equals(dimension) || !unit.chunks().contains(chunk)) return null;
		Long recorded = offer.sourceGenerations().get(chunk);
		if (recorded == null || recorded != generation) return new Verdict(Decision.WRONG_GENERATION, offer);
		long allowance = (long) unit.chunks().size() * STATES_PER_MEMBER * SnapshotPackets.SNAPSHOT_LIMIT;
		long used = spendingOn.getOrDefault(connectionSession, -1L) == offer.id()
			? spent.getOrDefault(connectionSession, 0L) : 0L;
		if (used + bytes > allowance) {
			spendingOn.put(connectionSession, offer.id());
			spent.put(connectionSession, used);
			return new Verdict(Decision.OVER_BUDGET, offer);
		}
		spendingOn.put(connectionSession, offer.id());
		spent.put(connectionSession, used + bytes);
		return new Verdict(Decision.ACCEPTED, offer);
	}
}
