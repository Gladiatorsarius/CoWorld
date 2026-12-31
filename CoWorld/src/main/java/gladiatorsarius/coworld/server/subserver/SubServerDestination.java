package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;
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
			Map<ChunkPos, HandoverPackets.Frontier> installed, boolean ready,
			HandoverPackets.FinalState finalState, boolean installationAttested) {
		private Held {
			unit = Objects.requireNonNull(unit, "unit");
			sourceGenerations = Map.copyOf(sourceGenerations);
			installed = Map.copyOf(installed);
		}

		private Held withInstalled(ChunkPos member, HandoverPackets.Frontier frontier) {
			var next = new LinkedHashMap<>(installed);
			next.put(member, frontier);
			return new Held(unit, destinationSession, sourceGenerations, next, ready, finalState,
				installationAttested);
		}

		private Held withReady() {
			return new Held(unit, destinationSession, sourceGenerations, installed, true, finalState,
				installationAttested);
		}

		private Held withFinalState(HandoverPackets.FinalState state) {
			return new Held(unit, destinationSession, sourceGenerations, installed, ready, state,
				installationAttested);
		}

		private Held withInstallationAttested() {
			return new Held(unit, destinationSession, sourceGenerations, installed, ready, finalState, true);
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
		held.put(offer.attemptId(), new Held(offer.unit(), session, offer.sourceGenerations(), Map.of(), false, null,
			false));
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

	/**
	 * The state the source stopped at, as the final marker names it. The installation is attested against exactly
	 * these numbers and nothing else.
	 *
	 * @return false when this destination does not hold the attempt, or the marker is empty
	 */
	public boolean finalState(long attemptId, HandoverPackets.FinalState state) {
		var attempt = held.get(attemptId);
		if (attempt == null || state == null) return false;
		held.put(attemptId, attempt.withFinalState(state));
		return true;
	}

	/**
	 * Where this child's copy of one member stands, or null when it holds none. The caller answers from what it has
	 * actually applied, so a destination that followed the source's results says so and one that did not says nothing.
	 */
	@FunctionalInterface
	public interface Reached {
		HandoverPackets.Frontier reached(Identifier dimension, ChunkPos member);
	}

	/**
	 * Attest the installation once this child holds every member of the unit at or after the frontier the marker
	 * names. All of it or none of it: a member short of its frontier attests nothing, because the coordinator commits
	 * on this answer and a commit it takes is a simulation this child would then run from a state it does not have.
	 *
	 * @return the installation this report sends, or empty when it sends none
	 */
	public Optional<HandoverPackets.Installed> finalInstalled(long attemptId, Reached reached) {
		var attempt = held.get(attemptId);
		if (attempt == null || reached == null || attempt.finalState() == null || attempt.installationAttested()) {
			return Optional.empty();
		}
		var state = attempt.finalState();
		for (var member : attempt.unit().chunks()) {
			var target = state.boundary().chunks().get(member);
			var held = reached.reached(attempt.unit().dimension(), member);
			if (target == null || held == null) {
				// A silent refusal here is the chain's last stall: the child holds the unit, the marker names it, and
				// nothing says which of the two is missing. The line names the member and which side is absent.
				CoWorldLog.info("[subserver] installation refused attempt={} member={} reason={}",
					attemptId, member.x() + "," + member.z(),
					target == null ? "the marker names no frontier for this member" : "no copy of it was followed");
				return Optional.empty();
			}
			// The frontier the marker names is one tick past the stop, because the child goes on completing ticks past
			// M; the copy this child reports is the last tick it actually applied. So an exactly current destination
			// holds M itself, and comparing it with M+1 refused a copy that was current - the case a chain hits every
			// time a child applies the stop's own tick. The stop tick travels beside the frontier in the same marker,
			// so this needs nothing new on the wire; a marker that names only a frontier is read as M = frontier - 1.
			var stopped = state.lastCompletedTicksAtStop();
			long stopTick = stopped.containsKey(member) ? stopped.get(member) : target.completedTick() - 1;
			boolean atOrAfter = held.completedTick() > stopTick
				|| (held.completedTick() == stopTick && held.version() >= target.version());
			if (!atOrAfter) {
				CoWorldLog.info("[subserver] installation refused attempt={} member={} reason={} target={}/{} reached={}/{}",
					attemptId, member.x() + "," + member.z(), "the copy is behind the frontier the marker names",
					stopTick, target.version(), held.completedTick(), held.version());
				return Optional.empty();
			}
		}
		held.put(attemptId, attempt.withInstallationAttested());
		// The attestation echoes the numbers the coordinator commits on and nothing else: the bookkeeping is the
		// source's to send and this child does not read it.
		return Optional.of(new HandoverPackets.Installed(attemptId,
			new HandoverPackets.FinalState(state.lastCompletedTicksAtStop(), state.boundary(), state.stateId())));
	}

	/**
	 * The installation answers this destination owes, one per attempt whose state is now here. The caller sends each
	 * and asks again on its next tail.
	 *
	 * <p>The marker and the state it names travel separately, and the state can arrive after the marker: the source's
	 * cycle for the boundary it reports leaves on the source's own tick tail, while the marker goes through the
	 * coordinator, so nothing orders the two. A destination that answered only when the marker arrived would stay
	 * silent for an attempt it can still answer, and the coordinator would time out a transfer whose state is here one
	 * tail later. The tail asks this every tick instead, so the answer goes out at the first tail that holds the state,
	 * and an attempt the commit or the abort ended is not here to answer for.
	 */
	public java.util.List<HandoverPackets.Installed> attest(Reached reached) {
		if (held.isEmpty()) return java.util.List.of();
		var answers = new java.util.ArrayList<HandoverPackets.Installed>(1);
		for (var attempt : held.keySet()) {
			finalInstalled(attempt, reached).ifPresent(answers::add);
		}
		return answers;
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
