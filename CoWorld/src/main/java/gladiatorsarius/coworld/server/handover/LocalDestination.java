package gladiatorsarius.coworld.server.handover;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The real server's destination role for one hand-back attempt ({@code docs/handover.md}, "Role collapse").
 *
 * <p>When the real server is the destination, its peer handles the same payloads in process instead of addressing a
 * packet to itself, and readiness, the stop and the serialized commit/abort decision stay unchanged. This class is
 * that in-process destination: it takes the offer the coordinator sends it, remembers the attempt, and answers the
 * two attestations only the destination can give - {@code Ready} once the source's state is installed at a boundary,
 * and {@code Installed} once the final state is. It never answers a stop, a commit or an abort, which are the
 * source's and the coordinator's.
 *
 * <p>It consumes the offer and the relayed final marker and nothing else. The coordinator treats an inbound final
 * marker as the source's, so the destination's own copy must not reach it; and an offer addressed to the real server
 * is this class's to hold, not an attempt the coordinator is driving from a claim round.
 *
 * <p>It decides nothing about eligibility, installs nothing and grants no authority: the caller that installs the
 * state reports the boundary, and the ledger decides every phase. Server thread only.
 */
public final class LocalDestination {
	/** Where the two attestations go: the coordinator, as the destination's report. */
	private final Consumer<CustomPacketPayload> attest;
	/** Attempts whose offer this destination holds. Bounded, because an offer is cheap to send. */
	public static final int MAX_HELD = 64;

	private record Held(TransferUnit unit, Map<net.minecraft.world.level.ChunkPos, Long> sourceGenerations,
			HandoverPackets.FinalState finalState, boolean ready,
			Map<net.minecraft.world.level.ChunkPos, HandoverPackets.Frontier> installed,
			java.util.Set<net.minecraft.world.level.ChunkPos> finalInstalled) {
		private Held withInstalled(net.minecraft.world.level.ChunkPos member, HandoverPackets.Frontier frontier) {
			var next = new java.util.LinkedHashMap<>(installed);
			next.put(member, frontier);
			return new Held(unit, sourceGenerations, finalState, ready, next, finalInstalled);
		}

		private Held withFinalInstalled(net.minecraft.world.level.ChunkPos member) {
			var next = new java.util.LinkedHashSet<>(finalInstalled);
			next.add(member);
			return new Held(unit, sourceGenerations, finalState, ready, installed, next);
		}

		private boolean everyMemberInstalled() {
			return installed.keySet().containsAll(unit.chunks());
		}

		private boolean everyFinalMemberInstalled() {
			return finalInstalled.containsAll(unit.chunks());
		}
	}

	private final Map<Long, Held> held = new LinkedHashMap<>();

	public LocalDestination(Consumer<CustomPacketPayload> attest) {
		this.attest = Objects.requireNonNull(attest, "attest");
	}

	/**
	 * Take one payload the real server received as a destination. Returns true when this class consumed it, so the
	 * caller must not hand it to the coordinator.
	 */
	public boolean accept(CustomPacketPayload payload) {
		return switch (payload) {
			case HandoverPackets.Offer offer -> offer(offer);
			case HandoverPackets.FinalMarker marker -> finalMarker(marker);
			// The commit and the abort end the attempt: the destination holds nothing afterwards, and neither
			// payload is one the coordinator reads back from a destination.
			case HandoverPackets.Commit commit -> forgetHeld(commit.attemptId());
			case HandoverPackets.Abort abort -> forgetHeld(abort.attemptId());
			default -> false;
		};
	}

	/**
	 * The caller installed the source's state for this attempt at {@code boundary}. The destination's readiness goes
	 * out once per attempt; a second report changes nothing.
	 *
	 * @return whether readiness was sent
	 */
	public boolean stateInstalled(long attemptId, HandoverPackets.Boundary boundary) {
		var attempt = held.get(attemptId);
		if (attempt == null || attempt.ready() || boundary == null) return false;
		if (!boundary.chunks().keySet().equals(attempt.unit().chunks())) return false;
		held.put(attemptId, new Held(attempt.unit(), attempt.sourceGenerations(), attempt.finalState(), true,
			attempt.installed(), attempt.finalInstalled()));
		attest.accept(new HandoverPackets.Ready(attemptId, boundary));
		return true;
	}

	/**
	 * The caller installed the final state this attempt's source reported. Installation is attested only after the
	 * readiness this destination already gave and only with the exact final state it holds.
	 *
	 * @return whether the installation was attested
	 */
	public boolean finalStateInstalled(long attemptId) {
		var attempt = held.get(attemptId);
		if (attempt == null || !attempt.ready() || attempt.finalState() == null) return false;
		held.remove(attemptId);
		// The attestation echoes the numbers the coordinator commits on and nothing else. The bookkeeping is the source's
		// to send and this class does not read it, so echoing it would put up to the whole frame bound on the wire for
		// no one.
		var installed = attempt.finalState();
		attest.accept(new HandoverPackets.Installed(attemptId, new HandoverPackets.FinalState(
			installed.lastCompletedTicksAtStop(), installed.boundary(), installed.stateId())));
		return true;
	}

	/**
	 * One member of the unit is installed at this boundary. Readiness goes out by itself once every member has one,
	 * with the boundary each member reported, which is the attestation the coordinator reads.
	 *
	 * @return whether this report sent readiness
	 */
	public boolean memberInstalled(long attemptId, net.minecraft.world.level.ChunkPos member,
			HandoverPackets.Frontier frontier) {
		var attempt = held.get(attemptId);
		if (attempt == null || frontier == null || !attempt.unit().chunks().contains(member)) return false;
		var next = attempt.withInstalled(member, frontier);
		held.put(attemptId, next);
		if (next.ready() || !next.everyMemberInstalled()) return false;
		return stateInstalled(attemptId, new HandoverPackets.Boundary(next.installed()));
	}

	/**
	 * One member's final state is installed. Installation is attested once every member is, with the exact final state
	 * the source reported.
	 *
	 * @return whether this report attested the installation
	 */
	public boolean finalMemberInstalled(long attemptId, net.minecraft.world.level.ChunkPos member) {
		var attempt = held.get(attemptId);
		if (attempt == null || !attempt.unit().chunks().contains(member)) return false;
		var next = attempt.withFinalInstalled(member);
		held.put(attemptId, next);
		if (!next.everyFinalMemberInstalled()) return false;
		return finalStateInstalled(attemptId);
	}

	/**
	 * The completed tick this attempt's source named for one member when it stopped, or empty while no final marker is
	 * held for the attempt or the member is not in its unit. The install seam compares a state it wrote against it: the
	 * state at that tick is the attempt's final state, and every earlier one is preparation.
	 */
	public java.util.OptionalLong stoppedTick(long attemptId, net.minecraft.world.level.ChunkPos member) {
		var attempt = held.get(attemptId);
		if (attempt == null || attempt.finalState() == null || member == null) return java.util.OptionalLong.empty();
		if (!attempt.unit().chunks().contains(member)) return java.util.OptionalLong.empty();
		Long stopped = attempt.finalState().lastCompletedTicksAtStop().get(member);
		return stopped == null ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(stopped);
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

	/** Forget an attempt, when it committed or aborted. */
	public void forget(long attemptId) {
		held.remove(attemptId);
	}

	/** Forget every attempt, when the server stops. */
	public void clear() {
		held.clear();
	}

	public int heldAttempts() {
		return held.size();
	}

	private boolean offer(HandoverPackets.Offer offer) {
		if (!isRealServer(offer.destination())) return false;
		if (isRealServer(offer.source())) return false;
		if (held.size() >= MAX_HELD && !held.containsKey(offer.attemptId())) return false;
		held.put(offer.attemptId(), new Held(offer.unit(), Map.copyOf(offer.sourceGenerations()), null, false,
			Map.of(), java.util.Set.of()));
		return true;
	}

	private boolean finalMarker(HandoverPackets.FinalMarker marker) {
		var attempt = held.get(marker.attemptId());
		if (attempt == null) return false;
		// The marker's per-member bookkeeping is dropped, not kept: this destination installs from the snapshot the
		// attempt carried and reads the marker for the tick and the frontier only, so holding up to the frame bound of
		// bytes per attempt against a bounded hold table would buy nothing.
		var state = marker.state();
		held.put(marker.attemptId(), new Held(attempt.unit(), attempt.sourceGenerations(),
			new HandoverPackets.FinalState(state.lastCompletedTicksAtStop(), state.boundary(), state.stateId()),
			attempt.ready(), attempt.installed(), attempt.finalInstalled()));
		return true;
	}

	/** Drop an attempt this destination held, and say whether it held one. */
	private boolean forgetHeld(long attemptId) {
		return held.remove(attemptId) != null;
	}

	private static boolean isRealServer(HandoverPackets.OwnerRef owner) {
		return owner == null || owner.equals(HandoverPackets.OwnerRef.REAL_SERVER);
	}
}
