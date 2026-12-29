package gladiatorsarius.coworld.server.handover;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;

/**
 * The real server's install seam for a hand-back: it takes one member the intake admitted and the assembly completed,
 * writes it into the real server's own copy at a paused tick tail, verifies a write whose light the engine still had
 * queued, and attests each result to the destination role that commits on it.
 *
 * <p>Nothing here decides authority: the intake has already established that this session is the committed source of a
 * live attempt at that attempt's generation for that member, and the {@link LocalDestination} decides what an
 * attestation may say. This class owns the two things the intake deliberately does not: the write, at a boundary where
 * the level is not in the middle of its own tick, and the attestation that follows a write the seam could verify.
 *
 * <p>A member is written once. A write the engine defers ({@link HandBackMemberInstall.Outcome#PENDING_VERIFICATION})
 * is verified at later tails for a bounded number of them, and a member that never verifies is dropped rather than
 * retried forever; a refused write installs nothing and is dropped the same way, because the source can send a fresh
 * state. The seam never loads a chunk: a member whose level is missing or whose chunk is not resident is refused with
 * its reason, exactly as the install primitive refuses it.
 *
 * <p>An attempt's final state is the member's complete state at the completed tick the source's own marker named for
 * it. Whichever order those two arrive in, the state that lands on that tick is attested as the installation and every
 * earlier one as the preparation, so the coordinator's readiness and its installation confirmation describe the two
 * different things the protocol asks for. Nothing here polls: a write finds the marker, and a marker that arrives
 * after the write settles the members it names through {@link #stopped(long)}. Server thread only.
 */
public final class HandBackInstalls {
	/** Where a member's level comes from; null when this server holds no level of that dimension. */
	@FunctionalInterface
	public interface Levels {
		ServerLevel level(Identifier dimension);
	}

	/** The destination chunk's own entities, which the install's verification compares as part of the chunk. */
	@FunctionalInterface
	public interface Entities {
		List<? extends Entity> entities(ServerLevel level, ChunkPos position);
	}

	/** One member's write and the later verification of it. Production is {@link HandBackMemberInstall}. */
	public interface Member {
		HandBackMemberInstall.Result install(Identifier dimension, HandBackSnapshotAssembly.Assembled state);

		HandBackMemberInstall.Result verify(Identifier dimension, HandBackSnapshotAssembly.Assembled state);

		/** The real write: the adapter install at this server's own snapshot limits, in the member's own level. */
		static Member production(Levels levels, Entities entities) {
			return new Member() {
				@Override
				public HandBackMemberInstall.Result install(Identifier dimension,
						HandBackSnapshotAssembly.Assembled state) {
					return write(dimension, state, false);
				}

				@Override
				public HandBackMemberInstall.Result verify(Identifier dimension,
						HandBackSnapshotAssembly.Assembled state) {
					return write(dimension, state, true);
				}

				private HandBackMemberInstall.Result write(Identifier dimension,
						HandBackSnapshotAssembly.Assembled state, boolean verify) {
					ServerLevel level = levels.level(dimension);
					if (level == null) return refuse("no level for the member");
					var inChunk = entities.entities(level, state.chunk());
					return verify
						? HandBackMemberInstall.verify(level, state, CanonicalReader.SNAPSHOT_LIMITS, inChunk)
						: HandBackMemberInstall.install(level, state, CanonicalReader.SNAPSHOT_LIMITS, inChunk);
				}
			};
		}

		private static HandBackMemberInstall.Result refuse(String reason) {
			return new HandBackMemberInstall.Result(HandBackMemberInstall.Outcome.NOT_RESIDENT, null, reason);
		}
	}

	/** One member waiting for the next paused tail. */
	private record Waiting(OwnershipLedger.Offer offer, HandBackSnapshotAssembly.Assembled state) {
	}

	/** One member whose write landed and whose light the engine has not published yet. */
	private record Held(Waiting waiting, int attempts) {
	}

	/** One member of one attempt in one dimension. */
	private record Key(long attemptId, Identifier dimension, ChunkPos chunk) {
		private static Key of(Waiting waiting) {
			return new Key(waiting.offer().id(), waiting.state().dimension(), waiting.state().chunk());
		}
	}

	/**
	 * How many tails a deferred write may wait for the engine to publish its light. A backstop, not the ordinary
	 * bound: the attempt's own offer timeout (100 ticks by default) ends the attempt first, and a member the engine
	 * never publishes is dropped with the attempt rather than here.
	 */
	static final int MAX_VERIFY_ATTEMPTS = 100;
	/** How many members may wait for one tail. A unit's own size bounds one attempt; this bounds all of them. */
	public static final int MAX_WAITING = 1024;

	private final LocalDestination destination;
	private final Member member;
	private final ArrayDeque<Waiting> waiting = new ArrayDeque<>();
	private final Map<Key, Held> pending = new LinkedHashMap<>();
	/** The frontier each installed member was attested with, until the attempt's final state replaces it. */
	private final Map<Key, HandoverPackets.Frontier> installed = new LinkedHashMap<>();

	public HandBackInstalls(LocalDestination destination, Member member) {
		this.destination = Objects.requireNonNull(destination, "destination");
		this.member = Objects.requireNonNull(member, "member");
	}

	/**
	 * Take one member the assembly completed. A refusal is the seam's only full answer: the buffer has already dropped
	 * the member, so one refused here costs a fresh state from the source.
	 *
	 * @return whether the member was taken
	 */
	public boolean accept(OwnershipLedger.Offer offer, HandBackSnapshotAssembly.Assembled state) {
		if (offer == null || state == null) return false;
		if (waiting.size() >= MAX_WAITING) {
			CoWorldLog.debug("[handover] hand-back member not installed chunk={},{},{} attempt={} reason={}",
				state.dimension(), state.chunk().x(), state.chunk().z(), offer.id(), "the seam is full");
			return false;
		}
		waiting.addLast(new Waiting(offer, state));
		return true;
	}

	/** How many members wait for the next paused tail. */
	public int waiting() {
		return waiting.size();
	}

	/**
	 * The tail's work, in the order the halves depend on each other: a write deferred at an earlier tail is verified
	 * first, so a member whose light has published is attested at the earliest tail that can prove it, and only then
	 * are the members that arrived since written.
	 */
	public void tick() {
		verifyPending();
		drainWaiting();
	}

	/**
	 * The attempt's source stopped and its marker is held, so a member that already landed at the tick the marker names
	 * is now the installation. A marker that arrives before the write needs nothing here: the write finds it.
	 */
	public void stopped(long attemptId) {
		for (var entry : Map.copyOf(installed).entrySet()) {
			var key = entry.getKey();
			if (key.attemptId() != attemptId) continue;
			OptionalLong stopped = destination.stoppedTick(attemptId, key.chunk());
			if (stopped.isEmpty() || stopped.getAsLong() != entry.getValue().completedTick()) continue;
			attestFinal(key, entry.getValue());
		}
	}

	/** Drop everything one attempt holds, when it committed or aborted. */
	public void forget(long attemptId) {
		waiting.removeIf(entry -> entry.offer().id() == attemptId);
		pending.keySet().removeIf(key -> key.attemptId() == attemptId);
		installed.keySet().removeIf(key -> key.attemptId() == attemptId);
	}

	/** Forget everything, when the server stops. */
	public void clear() {
		waiting.clear();
		pending.clear();
		installed.clear();
	}

	private void verifyPending() {
		if (pending.isEmpty()) return;
		var iterator = pending.entrySet().iterator();
		while (iterator.hasNext()) {
			var entry = iterator.next();
			var key = entry.getKey();
			var held = entry.getValue();
			var result = member.verify(key.dimension(), held.waiting().state());
			if (result.installed()) {
				iterator.remove();
				attest(held.waiting(), result.frontier());
				continue;
			}
			if (result.pending() && held.attempts() + 1 < MAX_VERIFY_ATTEMPTS) {
				entry.setValue(new Held(held.waiting(), held.attempts() + 1));
				continue;
			}
			iterator.remove();
			refused(key, result.pending() ? "the light was never published" : describe(result));
		}
	}

	private void drainWaiting() {
		if (waiting.isEmpty()) return;
		var taken = new ArrayList<Waiting>(waiting);
		waiting.clear();
		for (var entry : taken) {
			install(entry);
		}
	}

	private void install(Waiting entry) {
		var key = Key.of(entry);
		// The gate checked the attempt when the payload arrived; the write is later, and an attempt that committed or
		// aborted in between has no state here to install. The destination drops an attempt the moment it ends, so it
		// is also the liveness fact this tail can read.
		if (!destination.holding(key.attemptId())) {
			refused(key, "the attempt ended before the write");
			return;
		}
		var result = member.install(key.dimension(), entry.state());
		if (result.installed()) {
			attest(entry, result.frontier());
			return;
		}
		if (result.pending()) {
			pending.put(key, new Held(entry, 0));
			return;
		}
		refused(key, describe(result));
	}

	/** The install's verdict and its own reason, which is the only place the adapter says why it refused. */
	private static String describe(HandBackMemberInstall.Result result) {
		var reason = result.reason();
		return reason == null || reason.isBlank()
			? String.valueOf(result.outcome()) : result.outcome() + ": " + reason;
	}

	/**
	 * Attest one installed member. A member at the completed tick the source's marker named is the final state, and
	 * every other one is the preparation the destination answers readiness with.
	 */
	private void attest(Waiting entry, HandoverPackets.Frontier frontier) {
		var key = Key.of(entry);
		if (frontier == null) {
			refused(key, "the install named no frontier");
			return;
		}
		installed.put(key, frontier);
		OptionalLong stopped = destination.stoppedTick(key.attemptId(), key.chunk());
		if (stopped.isPresent() && stopped.getAsLong() == frontier.completedTick()) {
			attestFinal(key, frontier);
			return;
		}
		boolean ready = destination.memberInstalled(key.attemptId(), key.chunk(), frontier);
		CoWorldLog.debug("[handover] hand-back member installed chunk={},{},{} attempt={} tick={} version={} ready={}",
			key.dimension(), key.chunk().x(), key.chunk().z(), key.attemptId(), frontier.completedTick(),
			frontier.version(), ready);
	}

	private void attestFinal(Key key, HandoverPackets.Frontier frontier) {
		if (!destination.finalMemberInstalled(key.attemptId(), key.chunk())) return;
		installed.remove(key);
		CoWorldLog.debug("[handover] hand-back member final chunk={},{},{} attempt={} tick={} version={}",
			key.dimension(), key.chunk().x(), key.chunk().z(), key.attemptId(), frontier.completedTick(),
			frontier.version());
	}

	private void refused(Key key, String reason) {
		CoWorldLog.debug("[handover] hand-back member not installed chunk={},{},{} attempt={} reason={}",
			key.dimension(), key.chunk().x(), key.chunk().z(), key.attemptId(), reason);
	}
}
