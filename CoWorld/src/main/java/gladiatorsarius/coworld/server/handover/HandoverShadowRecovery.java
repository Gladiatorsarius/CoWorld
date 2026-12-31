package gladiatorsarius.coworld.server.handover;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.HandoverShadowPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The recovery a detected shadow mismatch selects (docs/handover.md, "Optional verification").
 *
 * <p>A shadow keeps the state the real server held at the compared boundary K. When a report disagrees, that state is
 * installed back into the real server's own copy and the current owner's generation for the unit is revoked, so the
 * results it publishes afterwards cannot reach the restored copy. This is deliberately not a hand-back: a hand-back
 * commits the source's stop tick, and a recovery commits K with a version newer than any the unit published.
 *
 * <p>The order is the one the doc states. The owner is told first ({@link HandoverShadowPackets.ShadowRecovery}), so a
 * unit it drops is not simulated for a tick against a generation that is already gone; the members are then installed
 * at a paused tick tail, because a world is only written there; and the ownership moves last, so a failed install
 * leaves the owner where it was rather than granting the real server a state it does not hold.
 *
 * <p>Only a unit whose every member has a kept state is recovered. A member the real server could not capture at the
 * boundary is a mismatch this class cannot repair, and a partial restore would combine two ticks, which the doc
 * forbids. Such a mismatch keeps today's behaviour: it is reported and nothing moves.
 *
 * <p>Server thread only, like the ledger and the install it drives.
 */
public final class HandoverShadowRecovery {
	/** One member's install at the boundary the recovery commits, answering whether the state landed. */
	@FunctionalInterface
	public interface Install {
		boolean install(long attemptId, Identifier dimension, ChunkPos member, long completedTick, long version,
				long generation, byte[] state);
	}

	/** Where the revocation goes: the peer of the owner whose generation is revoked. */
	@FunctionalInterface
	public interface Revoke {
		void send(OwnershipLedger.Owner owner, HandoverShadowPackets.ShadowRecovery message);
	}

	/** The version one member is installed at, which must be newer than any version the unit published. */
	@FunctionalInterface
	public interface Versions {
		long next(Identifier dimension, ChunkPos member);
	}

	/** One recovery the real server started: the message it sent, its kept state and what is left to install. */
	private record Pending(HandoverShadowPackets.ShadowRecovery message, OwnershipLedger.Owner owner,
			Map<ChunkPos, byte[]> state, Map<ChunkPos, Long> versions, List<ChunkPos> waiting) {
		private Pending installed(ChunkPos member) {
			var rest = new ArrayList<>(waiting);
			rest.remove(member);
			return new Pending(message, owner, state, versions, List.copyOf(rest));
		}
	}

	/** What one recovery came to: the ownership it moved and how many members it installed. */
	public record Finished(HandoverShadowPackets.ShadowRecovery message, OwnershipLedger.ReclaimedUnit ownership,
			int installed) {
		public Finished {
			Objects.requireNonNull(message, "message");
			Objects.requireNonNull(ownership, "ownership");
		}
	}

	private final Map<Long, Pending> pending = new LinkedHashMap<>();

	/**
	 * Select the recovery for a detected mismatch, send the revocation and remember what has to be installed.
	 *
	 * @param revokedGeneration the generation the unit was committed at, which the owner is told is revoked
	 * @return what was started, or empty when the shadow cannot be recovered because a member has no kept state
	 */
	public Optional<HandoverShadowPackets.ShadowRecovery> selected(HandoverShadowVerification.Shadow shadow,
			long revokedGeneration, Revoke revoke) {
		Objects.requireNonNull(shadow, "shadow");
		Objects.requireNonNull(revoke, "revoke");
		if (!shadow.state().keySet().containsAll(shadow.unit().chunks())) {
			CoWorldLog.warn("[handover] shadow mismatch has no complete state to install attempt={} members={} kept={}",
				shadow.attemptId(), shadow.unit().chunks().size(), shadow.state().size());
			return Optional.empty();
		}
		var message = new HandoverShadowPackets.ShadowRecovery(shadow.attemptId(), shadow.unit(), shadow.boundary(),
			revokedGeneration);
		revoke.send(shadow.newOwner(), message);
		pending.put(message.attemptId(), new Pending(message, shadow.newOwner(), shadow.state(), new LinkedHashMap<>(),
			List.copyOf(sortedMembers(shadow.unit()))));
		CoWorldLog.warn("[handover] shadow recovery selected attempt={} members={} revoked={}",
			message.attemptId(), message.unit().chunks().size(), revokedGeneration);
		return Optional.of(message);
	}

	/**
	 * Install what the selected recoveries still owe, one pass per tick tail, and move the ownership of a unit whose
	 * every member landed. A member that cannot be installed keeps its unit where it is and is tried again next tail;
	 * the owner has already been told, so it is not simulating a generation it still holds.
	 */
	public List<Finished> tick(Install install, Versions versions, OwnershipLedger ledger) {
		Objects.requireNonNull(install, "install");
		Objects.requireNonNull(versions, "versions");
		Objects.requireNonNull(ledger, "ledger");
		if (pending.isEmpty()) return List.of();
		var finished = new ArrayList<Finished>();
		for (var entry : List.copyOf(pending.entrySet())) {
			var recovery = entry.getValue();
			var remaining = new ArrayList<>(recovery.waiting());
			var fresh = new LinkedHashMap<ChunkPos, Long>();
			fresh.putAll(recovery.versions());
			for (var member : remaining) {
				var boundary = recovery.message().boundary().get(member);
				long version = fresh.computeIfAbsent(member,
					ignored -> versions.next(recovery.message().unit().dimension(), member));
				long completedTick = boundary.completedTick() + 1;
				if (!install.install(recovery.message().attemptId(), recovery.message().unit().dimension(), member,
						completedTick, version, recovery.message().revokedGeneration(), recovery.state().get(member))) {
					continue;
				}
				recovery = recovery.installed(member);
				remaining.remove(member);
			}
			recovery = new Pending(recovery.message(), recovery.owner(), recovery.state(), fresh,
				List.copyOf(remaining));
			if (!remaining.isEmpty()) {
				pending.put(entry.getKey(), recovery);
				continue;
			}
			pending.remove(entry.getKey());
			var moved = ledger.reclaimUnit(recovery.owner(), recovery.message().unit());
			finished.add(new Finished(recovery.message(), moved, recovery.message().unit().chunks().size()));
			CoWorldLog.info("[handover] shadow recovery installed attempt={} members={} reclaimed={} kept={}",
				recovery.message().attemptId(), moved.reclaimed().size(), moved.kept().size(),
				recovery.message().unit().chunks().size());
		}
		return List.copyOf(finished);
	}

	/** How many recoveries are still installing. */
	public int pending() {
		return pending.size();
	}

	/** Forget every recovery, when the server stops. */
	public void clear() {
		pending.clear();
	}

	private static List<ChunkPos> sortedMembers(TransferUnit unit) {
		var members = new ArrayList<>(unit.chunks());
		members.sort(java.util.Comparator.comparingInt(ChunkPos::x).thenComparingInt(ChunkPos::z));
		return members;
	}
}
