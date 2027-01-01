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
 * <p>One state of one member is written once. A write the engine defers
 * ({@link HandBackMemberInstall.Outcome#PENDING_VERIFICATION}) is verified at later tails for a bounded number of them,
 * and a state that never verifies is dropped rather than retried forever; a refused write installs nothing and is
 * dropped the same way, because the source can send a fresh state. A state whose chunk has not loaded its own entities
 * yet ({@link HandBackMemberInstall.Outcome#DEFERRED}) wrote nothing, so it is offered again at the next tail for as
 * long as the attempt's own offer timeout lasts. Two states of one member can be in hand at once - the source's
 * preparation and its final state - so a state is never written after a newer state of the same member has landed, and
 * a newer state queued behind an older one drops it: the chunk must not be put back to the state the source has left.
 * Newer is the intake gate's own order, the completed tick and then the version. The seam never loads a chunk: a member whose level is missing or whose chunk is not resident is refused with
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

	/** One member waiting for the next paused tail, with how many tails it has waited for its chunk's entities. */
	private record Waiting(OwnershipLedger.Offer offer, HandBackSnapshotAssembly.Assembled state, int deferrals) {
		private Waiting(OwnershipLedger.Offer offer, HandBackSnapshotAssembly.Assembled state) {
			this(offer, state, 0);
		}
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
	/** How many tails a state may wait for its chunk's own entities: the attempt's offer timeout, and no second answer. */
	private final long deferBudget;
	private final ArrayDeque<Waiting> waiting = new ArrayDeque<>();
	private final Map<Key, Held> pending = new LinkedHashMap<>();
	/** The frontier each installed member was attested with, until the attempt's final state replaces it. */
	private final Map<Key, HandoverPackets.Frontier> installed = new LinkedHashMap<>();
	/**
	 * The newest state written for each member, whatever became of it: attested, or waiting for the engine to publish
	 * its light. Kept until the attempt is forgotten, because {@link #installed} drops a member at its final
	 * attestation and a stale state arriving afterwards must still be recognised as older than what landed.
	 */
	private final Map<Key, HandoverPackets.Frontier> newestWritten = new LinkedHashMap<>();

	/**
	 * @param offerTimeoutTicks the attempt's own offer timeout, which is how long a state may wait for its chunk's
	 *                          entities: the attempt ends before a member can outlast it, so the seam takes its bound
	 *                          from the ledger rather than answering the same question a second time
	 */
	public HandBackInstalls(LocalDestination destination, Member member, long offerTimeoutTicks) {
		this.destination = Objects.requireNonNull(destination, "destination");
		this.member = Objects.requireNonNull(member, "member");
		this.deferBudget = Math.max(1, offerTimeoutTicks);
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
		enqueue(new Waiting(offer, state));
		return true;
	}

	/**
	 * Queue one state of one member, dropping a queued state of the same member that it is newer than.
	 *
	 * <p>The source sends a member's preparation and its final state, and both can be in the queue at once. The newer
	 * one is the state the source has moved to, so a queued older one is dropped rather than written after it: a
	 * preparation state carrying members can defer while the final state carrying none installs in the same tail, and
	 * without this the preparation would install afterwards and put the chunk back to a state the source has left.
	 */
	private void enqueue(Waiting entry) {
		var key = Key.of(entry);
		waiting.removeIf(queued -> Key.of(queued).equals(key)
			&& older(queued.state().completedTick(), queued.state().version(),
				entry.state().completedTick(), entry.state().version()));
		waiting.addLast(entry);
	}

	/**
	 * Whether one state is older than another: the completed tick first, then the version, so a state at the same tick
	 * with a lower version is the older one and naming the tick alone would let it through both of this class's ordering
	 * rules.
	 *
	 * <p>This is a refinement of the intake's own gate, not the same rule. {@code behindTheInstalledFrontier} refuses a
	 * payload when either field is below the installed frontier, which is stricter: a state with a higher tick and a
	 * lower version is refused there and is newer here. That is deliberate. The intake has already gated every payload
	 * against what the ledger says was installed, so what reaches this class is a state that gate let through, and the
	 * question here is only which of two states in hand is the past.
	 */
	private static boolean older(long tick, long version, long otherTick, long otherVersion) {
		return tick < otherTick || (tick == otherTick && version < otherVersion);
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
		newestWritten.keySet().removeIf(key -> key.attemptId() == attemptId);
	}

	/** Forget everything, when the server stops. */
	public void clear() {
		waiting.clear();
		pending.clear();
		installed.clear();
		newestWritten.clear();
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
		// A newer state of this member already landed - the final state, while this one was still waiting, or a state
		// the engine has yet to publish the light of - so this one is the past: writing it would put the chunk back to
		// where the source no longer is, and the pending verification would then refuse the chunk. The memory is
		// `newestWritten` and not `installed`, because a state that landed and is waiting for its light is not in
		// `installed`, and because `installed` drops a member at its final attestation.
		var written = newestWritten.get(key);
		if (written != null && older(entry.state().completedTick(), entry.state().version(),
				written.completedTick(), written.version())) {
			refused(key, "older than the one that landed: tick=" + entry.state().completedTick()
				+ " version=" + entry.state().version() + " landed_tick=" + written.completedTick()
				+ " landed_version=" + written.version());
			return;
		}
		var result = member.install(key.dimension(), entry.state());
		if (result.installed()) {
			recordWritten(key, entry, result.frontier());
			attest(entry, result.frontier());
			return;
		}
		if (result.pending()) {
			recordWritten(key, entry, result.frontier());
			pending.put(key, new Held(entry, 0));
			return;
		}
		// Nothing was written, so the member is offered again at the next tail rather than dropped: the chunk's own
		// entities are still on their way into the level, and a write now would replace a set it cannot read.
		if (result.deferred()) {
			if (entry.deferrals() + 1 >= deferBudget) {
				refused(key, "the chunk's own entities did not load within the offer timeout");
				return;
			}
			enqueue(new Waiting(entry.offer(), entry.state(), entry.deferrals() + 1));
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

	/** Remember the newest state this member was written at, whichever outcome the write had. */
	private void recordWritten(Key key, Waiting entry, HandoverPackets.Frontier frontier) {
		long tick = frontier == null ? entry.state().completedTick() : frontier.completedTick();
		long version = frontier == null ? entry.state().version() : frontier.version();
		var known = newestWritten.get(key);
		if (known == null || older(known.completedTick(), known.version(), tick, version)) {
			newestWritten.put(key, new HandoverPackets.Frontier(tick, version));
		}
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
