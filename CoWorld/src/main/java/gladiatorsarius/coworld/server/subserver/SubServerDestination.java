package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The child's destination role for one handover attempt ({@code docs/handover.md}, "Role collapse").
 *
 * <p>The offer authorizes preparing a unit before any commit, and {@link SubServerOffers} answers exactly that: one
 * attempt, one chunk, one source generation. What it cannot answer is the question only the destination can, which is
 * whether the unit's state is here. This class holds that half: it takes the offer, records the boundary each member
 * was installed at, and answers {@code Ready} once every member of the unit has one, because {@code Ready} means the
 * destination holds the state the coordinator may then ask the source to stop at.
 *
 * <p>It is the child's half of what {@code LocalDestination} does for the real server's own destination role, and it
 * decides the same way: readiness goes out at most once per attempt, it names every member of the unit or it is not
 * sent, and a member outside the unit, a member of another dimension or a member whose generation is not the offered
 * one attests nothing. A boundary that would move a member back is ignored rather than recorded, because a chunk whose
 * install landed twice must keep the further of the two and the coordinator compares the boundary it is given with the
 * source's own frontier.
 *
 * <p>The attempt ends with the commit or the abort, and an aborted attempt is what an offer timeout produces, so
 * {@link #forget} is also the release: afterwards the attempt attests nothing, and a member that arrives late cannot
 * revive it. The link reader offers and forgets while a tail records members, so an abort can land between one tail's
 * read and its write and leave the attempt held; the worst that costs is one readiness for an attempt the coordinator
 * has already aborted, which it ignores as a late message. It installs nothing and grants no authority; the caller
 * installs and reports, and the ledger decides every phase. Server thread and link reader, like the offer book it sits
 * beside.
 */
public final class SubServerDestination {
	/** Attempts whose offer this destination holds. Bounded, because an offer is cheap to send. */
	public static final int MAX_HELD = 64;

	private record Held(TransferUnit unit, UUID destinationSession, Map<ChunkPos, Long> sourceGenerations,
			Map<ChunkPos, HandoverPackets.Frontier> installed, boolean ready) {
		private Held {
			unit = Objects.requireNonNull(unit, "unit");
			sourceGenerations = Map.copyOf(sourceGenerations);
			installed = Map.copyOf(installed);
		}

		private Held withInstalled(ChunkPos member, HandoverPackets.Frontier frontier) {
			var next = new LinkedHashMap<>(installed);
			next.put(member, frontier);
			return new Held(unit, destinationSession, sourceGenerations, next, ready);
		}

		private Held withReady() {
			return new Held(unit, destinationSession, sourceGenerations, installed, true);
		}

		private boolean everyMemberInstalled() {
			return installed.keySet().containsAll(unit.chunks());
		}
	}

	private final Map<Long, Held> held = new java.util.concurrent.ConcurrentHashMap<>();

	/**
	 * Remember one offer for this child's session.
	 *
	 * @return false when the attempt is already held, the offer names no destination session, it is addressed to
	 * 	another session, or the hold is full
	 */
	public boolean offer(HandoverPackets.Offer offer, UUID session) {
		Objects.requireNonNull(offer, "offer");
		if (session == null) return false;
		if (!session.equals(offer.destination().sessionId())) return false;
		if (held.containsKey(offer.attemptId())) return false;
		if (held.size() >= MAX_HELD) return false;
		held.put(offer.attemptId(), new Held(offer.unit(), session, offer.sourceGenerations(), Map.of(), false));
		return true;
	}

	/**
	 * One member of the unit is installed at this boundary. Readiness goes out by itself once every member of the
	 * attempt has one, and it names the boundary each member reported.
	 *
	 * @return the readiness this report sends, or empty when it sends none
	 */
	public Optional<HandoverPackets.Ready> memberInstalled(long attemptId, Identifier dimension, ChunkPos member,
			long generation, long completedTick, long version) {
		var attempt = held.get(attemptId);
		if (attempt == null || attempt.ready() || dimension == null || member == null) return Optional.empty();
		if (!attempt.unit().dimension().equals(dimension) || !attempt.unit().chunks().contains(member)) {
			return Optional.empty();
		}
		// The offer is what authorizes preparing this member, so a boundary at any other generation is not the state
		// this attempt was offered.
		if (!Long.valueOf(generation).equals(attempt.sourceGenerations().get(member))) return Optional.empty();
		var incoming = new HandoverPackets.Frontier(completedTick, version);
		var previous = attempt.installed().get(member);
		if (previous != null && !atOrAfter(incoming, previous)) return Optional.empty();
		var next = attempt.withInstalled(member, incoming);
		if (!next.everyMemberInstalled()) {
			held.put(attemptId, next);
			return Optional.empty();
		}
		held.put(attemptId, next.withReady());
		return Optional.of(new HandoverPackets.Ready(attemptId, new HandoverPackets.Boundary(next.installed())));
	}

	/** Whether this destination holds the attempt at all. */
	public boolean holding(long attemptId) {
		return held.containsKey(attemptId);
	}

	/** Whether this destination already answered readiness for the attempt. */
	public boolean ready(long attemptId) {
		var attempt = held.get(attemptId);
		return attempt != null && attempt.ready();
	}

	/** Forget an attempt, when it committed, aborted or timed out. It attests nothing afterwards. */
	public boolean forget(long attemptId) {
		return held.remove(attemptId) != null;
	}

	public int heldAttempts() {
		return held.size();
	}

	/** The boundary that moves a member forward, or holds it still: an install that landed twice keeps the further. */
	private static boolean atOrAfter(HandoverPackets.Frontier incoming, HandoverPackets.Frontier previous) {
		if (incoming.completedTick() != previous.completedTick()) {
			return incoming.completedTick() > previous.completedTick();
		}
		return incoming.version() >= previous.version();
	}
}
