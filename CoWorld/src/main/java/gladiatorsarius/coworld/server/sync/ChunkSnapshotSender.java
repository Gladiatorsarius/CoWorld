package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * One session's next chunk snapshot: the ordering the docs require, the boundary the snapshot must name, and the packet
 * that carries it.
 *
 * <p>{@code docs/sync.md} fixes the order - ownership chunks, then view chunks, then background chunks, each by the
 * nearest-ring/movement-facing tuple - and {@link BackgroundSyncQueue} already implements it. This class drives that
 * queue for one session at a time and turns the chunk it selects into a {@link SnapshotPackets.Snapshot}: the completed
 * tick and version the real server holds the chunk at, the owner generation the snapshot names, and the canonical
 * bytes.
 *
 * <p>A plan stands until it is exhausted or its inputs move: the player's chunk, the direction they are
 * facing, or the chunk sets. A refresh replaces pending work only, so a snapshot already under way is never
 * restarted to reorder it.
 *
 * <p>Everything it cannot establish it refuses rather than sends. A chunk whose boundary the caller cannot state, or
 * whose capture produces nothing, is finished without a packet and comes back on the next replan if it is still
 * needed; it is never sent with a guessed tick, version or generation. One snapshot is in flight per session, so a
 * replan cannot reorder or restart a send that is already under way.
 *
 * <p>The capture and the boundary are the caller's: this class does not read a chunk, prove that a capture is the real
 * server's authoritative state, or decide that a session may receive a chunk. The caller sends the packet and owns the
 * failure handling.
 */
public final class ChunkSnapshotSender {
	/** The completed boundary a snapshot names: the tick and version the chunk is at, and its owner generation. */
	public record Boundary(long completedTick, long version, long generation) {
		public Boundary {
			if (completedTick < 0 || version < 0 || generation < 0) {
				throw new IllegalArgumentException("negative snapshot boundary");
			}
		}
	}

	/** The real server's own boundary for a chunk, or empty when it cannot state one. */
	public interface Boundaries {
		Optional<Boundary> boundaryOf(ChunkHashComparer.ChunkKey chunk);
	}

	/** The canonical snapshot bytes for a chunk at a boundary, or empty when it cannot capture them. */
	public interface Captures {
		/**
		 * What one capture attempt did. {@code canonical} is null when the attempt declined, {@code spent} says
		 * whether it had already read the chunk when it did - the caller's budget bounds that read, so only an attempt
		 * that read nothing may give the tick back - and {@code reason} names why it declined. The reason travels with
		 * the answer because a caller that reports it rather than acting on it has nothing else to say: a reader that
		 * only sees an empty result can tell a chunk that is not loaded from light the engine still holds.
		 */
		record Captured(byte[] canonical, boolean spent, String reason, List<UUID> identities) {
			public static Captured of(byte[] canonical) {
				return of(canonical, List.of());
			}

			/**
			 * A capture that also names the entity identities the unit carries. The sender compares them across the
			 * units it sends to one session, because a mob that crosses a chunk border between two unit captures is in
			 * both snapshots and the destination can only refuse the second one as an identity in use.
			 */
			public static Captured of(byte[] canonical, List<UUID> identities) {
				return new Captured(Objects.requireNonNull(canonical, "canonical"), true, null,
					List.copyOf(Objects.requireNonNull(identities, "identities")));
			}

			/** A decline: {@code spent} when the chunk had already been read and the read was refused. */
			public static Captured declined(boolean spent) {
				return declined(spent, null);
			}

			/** A decline that names its cause, for a caller that has to say more than "no value". */
			public static Captured declined(boolean spent, String reason) {
				return new Captured(null, spent, reason, List.of());
			}

			public Optional<byte[]> bytes() {
				return Optional.ofNullable(canonical);
			}

			/** Why the attempt declined, or empty when it did not decline or nothing recorded a cause. */
			public Optional<String> declinedBecause() {
				return Optional.ofNullable(reason);
			}
		}

		Captured capture(ChunkHashComparer.ChunkKey chunk, Boundary boundary);

		/**
		 * Capture one chunk of a unit that also carries entity groups. The members those groups carry travel in the
		 * group's own payload, so they must not appear in a chunk's entity list as well: a group is one transfer
		 * unit even when its members span chunks, and carrying a member twice would install it twice.
		 */
		default Captured capture(ChunkHashComparer.ChunkKey chunk, Boundary boundary,
				java.util.Set<java.util.UUID> carriedMembers) {
			return capture(chunk, boundary);
		}
	}

	/**
	 * Whether the capture this sender is about to send is already what the session holds.
	 *
	 * <p>docs/rejoin.md lets a matching declared hash confirm a snapshot "without resending its payload". The capture
	 * taken here is that snapshot, so the caller hashes this one capture and answers: true means the session's copy is
	 * current and nothing is sent, false means this same capture goes out. One capture per chunk either way.
	 */
	public interface Hashes {
		/** Every capture is sent: no session declares anything. */
		Hashes NEVER = (session, chunk, canonical) -> false;

		boolean reuse(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] canonical);

		/**
		 * The same verdict from the digest this server sent for the chunk, for a declaration that arrives after the
		 * chunk was streamed: no capture is taken to answer it.
		 */
		default boolean reuseDigest(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] digest) {
			return false;
		}

		/**
		 * The chunks this session declared in this dimension and nothing has settled yet. They are the chunks the client
		 * is holding still for, and the plan only ever reaches the ones inside the session's view square, so the sender
		 * settles these itself before the plan takes the tick.
		 */
		default java.util.List<net.minecraft.world.level.ChunkPos> declared(UUID session, Identifier dimension) {
			return java.util.List.of();
		}
	}

	private final Boundaries boundaries;
	private final Captures captures;
	private final ServerCaptureBudget budget;
	private final ServerChunkBoundaries.Ticks ticks;
	private final Hashes hashes;
	private final Map<UUID, BackgroundSyncQueue> queues = new HashMap<>();
	/**
	 * The digest this server sent for each streamed snapshot, per session and chunk, bounded per session. A declaration
	 * that arrives after its chunk was streamed is answered from here instead of from a fresh capture: the capture
	 * budget is one full capture per tick server-wide, so settling 24 declared chunks with captures would stall every
	 * other session's snapshots for 24 ticks.
	 */
	private static final int MAX_REMEMBERED_DIGESTS = 8192;
	private final Map<UUID, Map<ChunkHashComparer.ChunkKey, byte[]>> streamed = new HashMap<>();

	/** The entity identities each session's units have carried, so two units of one session can be compared. */
	private final CrossUnitIdentities carriedIdentities = new CrossUnitIdentities();
	/**
	 * The members of each remembered capture, kept only while debug is on. A declaration answered from the remembered
	 * digest has no canonical left to describe, and a replacement says only that two values differ, so this is the one
	 * way the server's side of that comparison can be read against the child's own member line.
	 */
	private final Map<UUID, Map<ChunkHashComparer.ChunkKey, String>> streamedMembers = new HashMap<>();
	/**
	 * When each offered chunk was last sent to a session. A unit is prepended every tick while it is being prepared, so
	 * without this it would be sent again and again, and a destination whose intake is busy would spend its room on
	 * the same column. It is not sent only once either: a snapshot the destination refuses is one it never installs, so
	 * a unit's chunk is offered again after {@link #RESEND_TICKS}. Cleared once the session is preparing nothing.
	 */
	private final Map<UUID, Map<ChunkHashComparer.ChunkKey, Long>> delivered = new HashMap<>();

	/** How long a unit's chunk waits before it is offered again, in case the destination refused the first one. */
	static final int RESEND_TICKS = 20;

	/** The inputs each session's pending plan was built from, so a plan is replaced only when they move. */
	private final Map<UUID, Planned> planned = new HashMap<>();

	public ChunkSnapshotSender(Boundaries boundaries, Captures captures, ServerCaptureBudget budget,
			ServerChunkBoundaries.Ticks ticks) {
		this(boundaries, captures, budget, ticks, Hashes.NEVER);
	}

	public ChunkSnapshotSender(Boundaries boundaries, Captures captures, ServerCaptureBudget budget,
			ServerChunkBoundaries.Ticks ticks, Hashes hashes) {
		this.boundaries = Objects.requireNonNull(boundaries, "boundaries");
		this.captures = Objects.requireNonNull(captures, "captures");
		this.budget = Objects.requireNonNull(budget, "budget");
		this.ticks = Objects.requireNonNull(ticks, "ticks");
		this.hashes = Objects.requireNonNull(hashes, "hashes");
	}

	/**
	 * Offer one chunk to this session again on its next tick, whatever the resend window says.
	 *
	 * <p>A unit chunk is otherwise offered again only after {@link #RESEND_TICKS}, which is right for a plan that is
	 * merely slow and wrong for a destination whose copy has to keep up with a tick that cannot be stated as a record:
	 * the recovery delta-sync.md names is a fresh snapshot at the tick it could not state, so the window is cleared for
	 * that chunk and the next call prepends it. A chunk this session was never sent has nothing to clear and is in the
	 * plan anyway.
	 */
	public void resend(UUID sessionId, Identifier dimension, ChunkPos chunk) {
		Objects.requireNonNull(sessionId, "session");
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(chunk, "chunk");
		var sent = delivered.get(sessionId);
		if (sent != null) sent.remove(new ChunkHashComparer.ChunkKey(dimension, chunk));
	}

	/**
	 * Plan this session's pending chunks and produce the next snapshot, if one is ready.
	 *
	 * <p>The caller supplies the same ordering inputs the docs name: the two authoritative player samples, the
	 * session's ownership and view chunks in the current dimension, and the stored background chunks per dimension.
	 */
	public Optional<SnapshotPackets.Snapshot> next(UUID sessionId, BackgroundSyncQueue.PlayerSample previous,
			BackgroundSyncQueue.PlayerSample current, Collection<ChunkPos> ownership, Collection<ChunkPos> view,
			Map<Identifier, ? extends Collection<ChunkPos>> background) {
		return next(sessionId, previous, current, ownership, view, background, List.of());
	}

	/**
	 * The same plan, with the chunks a unit being prepared needs first.
	 *
	 * @param preparing the chunks of this session's active offers, which go to the front of the plan
	 */
	public Optional<SnapshotPackets.Snapshot> next(UUID sessionId, BackgroundSyncQueue.PlayerSample previous,
			BackgroundSyncQueue.PlayerSample current, Collection<ChunkPos> ownership, Collection<ChunkPos> view,
			Map<Identifier, ? extends Collection<ChunkPos>> background, Collection<ChunkPos> preparing) {
		Objects.requireNonNull(sessionId, "session");
		Objects.requireNonNull(current, "current sample");
		Objects.requireNonNull(ownership, "ownership chunks");
		Objects.requireNonNull(view, "view chunks");
		Objects.requireNonNull(background, "background chunks");
		Objects.requireNonNull(preparing, "preparing chunks");
		// A declaration the plan cannot reach is settled here, before the plan takes the tick. The client that declared
		// those chunks is holding still for every one of them, and the plan only ever offers the chunks inside the
		// session's view square: a declared chunk outside it used to wait for an answer that could not come (run
		// 53091391774: 31 declared, 27 answered, 4 with no comparison and no line). Settling spends the tick's capture,
		// so the plan's own chunk waits for the next tick, which is the cost of answering a client that is waiting.
		if (settleDeclaredBeforeThePlan(sessionId, current)) return Optional.empty();
		BackgroundSyncQueue queue = queues.computeIfAbsent(sessionId, key -> new BackgroundSyncQueue());
		// A replan replaces the pending order and leaves the in-flight chunk alone, so planning again when the inputs
		// have moved is safe; it is not free, which is why the trigger is a change and not every call. It comes before
		// the prepend below, because a replan replaces pending work and would otherwise drop a unit's chunks.
		Planned inputs = new Planned(previous, current, ownership, view);
		boolean replanned = false;
		if (!inputs.matches(planned.get(sessionId))) {
			queue.replan(previous, current, ownership, view, background);
			planned.put(sessionId, inputs);
			replanned = true;
		}
		// A unit being prepared does not wait for the rest of the plan: the destination can prepare nothing else, and
		// the plan already holds hundreds of chunks the destination will refuse because it was offered none of them.
		var sent = delivered.computeIfAbsent(sessionId, key -> new java.util.HashMap<>());
		if (preparing.isEmpty()) {
			sent.clear();
		} else {
			long now = ticks.completedTick();
			var fresh = new java.util.ArrayList<ChunkPos>();
			for (var position : preparing) {
				if (position == null) continue;
				var key = new ChunkHashComparer.ChunkKey(current.dimension(), position);
				var last = sent.get(key);
				if (last != null && now - last < RESEND_TICKS) continue;
				sent.put(key, now);
				fresh.add(position);
			}
			queue.prepend(current.dimension(), fresh);
		}
		Optional<BackgroundSyncQueue.Chunk> next = queue.beginNext();
		if (next.isEmpty() && !replanned) {
			queue.replan(previous, current, ownership, view, background);
			next = queue.beginNext();
		}
		// A unit of this attempt that is older than another unit of the same attempt still waiting for this session gives
		// its turn to the newer one and takes that unit's place in the plan. The newer capture is the one that says where
		// a member that moved ended up, so the destination installs it from that unit; sending the older one first would
		// put the member where it no longer is and leave the newer unit's copy refused as an identity already in use.
		//
		// Only the attempt's own units are compared. docs/sync.md fixes the ring order for everything else, and a chunk
		// this session is not being offered has no capture in this attempt to conflict with, so holding a unit against
		// it would reorder the plan and buy nothing. The held unit is swapped into the newer unit's place rather than
		// sent to the back of the plan: a unit pushed behind a whole view square can lose its turn for thousands of
		// ticks, while a swap moves it one place and takes one newer unit out of the plan, so a unit is held at most
		// once per newer unit of its attempt and then goes out.
		if (next.isPresent() && !preparing.isEmpty()) {
			var attempt = attemptUnits(current.dimension(), preparing);
			for (int heldBack = 0; heldBack < attempt.size(); heldBack++) {
				var newer = newerWaiting(queue, next.get(), attempt);
				if (newer.isEmpty()) break;
				// The swap first and the line after it: a chunk that could not take the turn leaves the plan as it was, and a
				// line written before the queue agreed would describe a hold that never happened.
				if (!queue.promote(newer.get())) break;
				CoWorldLog.info("[sync] unit held back for a newer unit session={} chunk={},{} tick={} version={}"
						+ " newer={},{} newer_tick={} newer_version={}", sessionId, next.get().position().x(),
					next.get().position().z(), boundaryTick(next.get()), boundaryVersion(next.get()),
					newer.get().position().x(), newer.get().position().z(), boundaryTick(newer.get()),
					boundaryVersion(newer.get()));
				next = Optional.of(newer.get());
			}
		}
		if (next.isEmpty()) return Optional.empty();
		BackgroundSyncQueue.Chunk chunk = next.get();
		try {
			var key = new ChunkHashComparer.ChunkKey(chunk.dimension(), chunk.position());
			Optional<Boundary> boundary = boundaries.boundaryOf(key);
			if (boundary.isEmpty()) return Optional.empty();
			// One full capture per server tick is the server-wide limit; a session refused here keeps its turn and
			// its snapshot waits for the next tick rather than being dropped from the plan. The tick is read once: a
			// refund has to name the tick the capture was taken for, and the clock can roll over while the capture
			// runs.
			long tick = ticks.completedTick();
			if (!budget.tryTake(tick, sessionId)) {
				queue.requeueFront(chunk);
				return Optional.empty();
			}
			var attempt = captures.capture(key, boundary.get());
			if (attempt.canonical() == null) {
				// Unlike the budget refusal above, this chunk does not keep its turn: it is done for this pass and the
				// next plan reaches it again, so a run of columns the engine cannot read cannot stall the sessions
				// behind them.
				// Only an attempt that read nothing gives the tick's capture back. One that declined after reading the
				// chunk has already spent the work this budget bounds, and refunding it would let a busy engine put one
				// capture per session into a single tick.
				if (!attempt.spent()) budget.refund(tick);
				return Optional.empty();
			}
			byte[] canonical = attempt.canonical();
			// The session's declared hash confirms this capture or not: either way it is the one and only capture
			// taken for this chunk, and a confirmed one is not sent.
			if (hashes.reuse(sessionId, key, canonical)) return Optional.empty();
			remember(sessionId, key, canonical);
			carriedIdentities.report(sessionId, key, boundary.get(), attempt.identities())
				.ifPresent(shared -> CoWorldLog.info("[sync] unit carries an identity another unit carries session={}"
					+ " uuid={} chunk={},{} tick={} version={} other={},{} other_tick={} other_version={}",
					sessionId, shared.identity(), shared.key().position().x(), shared.key().position().z(),
					boundary.get().completedTick(), boundary.get().version(),
					shared.other().key().position().x(), shared.other().key().position().z(),
					shared.other().tick(), shared.other().version()));
			return Optional.of(new SnapshotPackets.Snapshot(sessionId, key.dimension(), key.position().x(),
				key.position().z(), boundary.get().completedTick(), boundary.get().version(),
				boundary.get().generation(), canonical));
		} finally {
			queue.finish(chunk);
		}
	}

	/**
	 * The waiting unit with the newest boundary, when that boundary is newer than the one this unit names and the unit
	 * is one of this attempt's own.
	 *
	 * <p>Only a boundary comparison: what a unit carries is not known until it is captured, and capturing ahead to
	 * find out would spend the server's one-capture-a-tick budget on units that are not being sent. A unit with no
	 * boundary yet is not newer than anything, because there is nothing to compare. A chunk the session is not being
	 * offered is not part of the attempt: its capture is not one of the two that can carry the same moved member, and
	 * letting it hold a unit back would reorder the plan docs/sync.md fixes.
	 */
	private Optional<BackgroundSyncQueue.Chunk> newerWaiting(BackgroundSyncQueue queue,
			BackgroundSyncQueue.Chunk chosen, java.util.Set<BackgroundSyncQueue.Chunk> attempt) {
		var mine = boundaries.boundaryOf(new ChunkHashComparer.ChunkKey(chosen.dimension(), chosen.position()));
		if (mine.isEmpty()) return Optional.empty();
		BackgroundSyncQueue.Chunk best = null;
		Boundary bestBoundary = null;
		for (var candidate : queue.waiting()) {
			if (candidate.equals(chosen)) continue;
			if (!attempt.contains(candidate)) continue;
			var boundary = boundaries.boundaryOf(new ChunkHashComparer.ChunkKey(candidate.dimension(),
				candidate.position()));
			if (boundary.isEmpty()) continue;
			if (boundary.get().completedTick() < mine.get().completedTick()) continue;
			if (boundary.get().completedTick() == mine.get().completedTick()
				&& boundary.get().version() <= mine.get().version()) continue;
			if (bestBoundary == null || boundary.get().completedTick() > bestBoundary.completedTick()
				|| (boundary.get().completedTick() == bestBoundary.completedTick()
					&& boundary.get().version() > bestBoundary.version())) {
				best = candidate;
				bestBoundary = boundary.get();
			}
		}
		return Optional.ofNullable(best);
	}

	/** The chunks of this session's active offers in this dimension, as the queue names them: one attempt's units. */
	private static java.util.Set<BackgroundSyncQueue.Chunk> attemptUnits(Identifier dimension,
			Collection<ChunkPos> preparing) {
		var attempt = new java.util.HashSet<BackgroundSyncQueue.Chunk>(Math.max(4, preparing.size() * 2));
		for (var position : preparing) {
			if (position != null) attempt.add(new BackgroundSyncQueue.Chunk(dimension, position));
		}
		return attempt;
	}

	private long boundaryTick(BackgroundSyncQueue.Chunk chunk) {
		return boundaries.boundaryOf(new ChunkHashComparer.ChunkKey(chunk.dimension(), chunk.position()))
			.map(Boundary::completedTick).orElse(-1L);
	}

	private long boundaryVersion(BackgroundSyncQueue.Chunk chunk) {
		return boundaries.boundaryOf(new ChunkHashComparer.ChunkKey(chunk.dimension(), chunk.position()))
			.map(Boundary::version).orElse(-1L);
	}

	/**
	 * Settle one declared chunk now, without waiting for the plan to offer it again.
	 *
	 * <p>A declaration can arrive after its chunk has already been streamed, and the plan only reaches a chunk again
	 * when the resend window opens: the declared hash is then never compared and the session waits for a verdict that
	 * cannot come (run 52938942369: `declared=24 kept=24` and no ChunkAnswers in 3600 ticks). The digest this server sent
	 * for the chunk is remembered, and it is compared as it stands: no capture is taken for a declaration and the capture
	 * budget is untouched, and the answer goes out on the same callback.
	 *
	 * <p>A chunk this session was never streamed has no remembered digest, and it is answered from a capture taken now
	 * instead of being left to the plan. That path is the one this method was missing: a declared chunk the plan never
	 * reached produced no comparison, no line and no answer, and the client waited out its whole window (run 53091391774).
	 *
	 * <p>Nothing is sent from here: a chunk that turns out to be replaced is left to the plan, which offers it on its
	 * own schedule.
	 *
	 * @return whether the declaration was answered at all; false means it waits for the plan, and the reason is logged
	 */
	public boolean settle(UUID sessionId, Identifier dimension, ChunkPos chunk) {
		Objects.requireNonNull(sessionId, "session");
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(chunk, "chunk");
		var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
		var sent = streamed.get(sessionId);
		byte[] remembered = sent == null ? null : sent.get(key);
		if (remembered == null) {
			// Nothing is remembered for this chunk, which means this server never streamed it to this session - the
			// client kept it from an earlier one. The declaration still has to be answered: the only honest answers are
			// REUSE or REPLACEMENT from a comparison, and silence is what a waiting client cannot read (run 53091391774:
			// `declared=31 kept=31`, 27 answers, and four chunks that produced no line at all because the plan never
			// reached them inside the client's window). So the comparison is made from a capture taken now, exactly as
			// the send path makes it for a chunk it is about to send. The cost is one capture per never-streamed
			// declared chunk, bounded by the declaration the client sent, and it is paid only for a chunk the plan has
			// not already answered from its own capture.
			return settleByCapture(sessionId, key);
		}
		if (CoWorldLog.isDebugEnabled()) {
			// The child logged the same members for the copy it holds, so the two lines name what differs when this
			// declaration is answered REPLACEMENT from the digest this server sent before it arrived.
			var members = streamedMembers.getOrDefault(sessionId, Map.of()).get(key);
			if (members != null) {
				CoWorldLog.debug("[rejoin] capture chunk={},{} members={}",
					chunk.x(), chunk.z(), members);
			}
		}
		hashes.reuseDigest(sessionId, key, remembered);
		return true;
	}

	/**
	 * Settle as many of this session's pending declared chunks as the tick allows, oldest first, and say whether any of
	 * them was settled.
	 *
	 * <p>A chunk with a remembered digest costs no capture, so a declaration that arrived after its chunks were streamed
	 * settles here without touching the budget. The first chunk that needs a capture spends the tick, and the loop stops
	 * there: the rest are settled on the following ticks, which is what keeps a rejoin from taking one capture per
	 * declared chunk in a single tick.
	 */
	private boolean settleDeclaredBeforeThePlan(UUID sessionId, BackgroundSyncQueue.PlayerSample current) {
		if (current == null) return false;
		boolean settled = false;
		for (var position : hashes.declared(sessionId, current.dimension())) {
			if (!settle(sessionId, current.dimension(), position)) break;
			settled = true;
		}
		return settled;
	}

	/**
	 * Answer a declared chunk this server never streamed by capturing it now, the way the send path captures the chunk it
	 * is about to send: the same one capture per chunk, compared against what the client declared.
	 *
	 * <p>A capture that cannot be taken leaves the declaration unanswered, and that is now a named line rather than
	 * silence: the chunk waits for the plan, which is the rule this method exists to stop depending on.
	 */
	private boolean settleByCapture(UUID sessionId, ChunkHashComparer.ChunkKey key) {
		var boundary = boundaries.boundaryOf(key);
		if (boundary.isEmpty()) {
			CoWorldLog.debug("[rejoin] declaration unanswered session={} chunk={},{} reason={}", sessionId,
				key.position().x(), key.position().z(), "no-boundary");
			return false;
		}
		long tick = ticks.completedTick();
		if (!budget.tryTake(tick, sessionId)) {
			CoWorldLog.debug("[rejoin] declaration unanswered session={} chunk={},{} reason={}", sessionId,
				key.position().x(), key.position().z(), "budget");
			return false;
		}
		var attempt = captures.capture(key, boundary.get());
		if (attempt.canonical() == null) {
			// The same rule as the send path: only an attempt that read nothing gives the tick's capture back.
			if (!attempt.spent()) budget.refund(tick);
			CoWorldLog.debug("[rejoin] declaration unanswered session={} chunk={},{} reason={}", sessionId,
				key.position().x(), key.position().z(), "not-captured");
			return false;
		}
		// The answer goes out from the caller's own comparison path, and a chunk it turns out the client must replace is
		// left to the plan, which sends it on its own schedule - the same rule the digest path follows.
		hashes.reuse(sessionId, key, attempt.canonical());
		// Remembered so a second declaration for the chunk settles from memory instead of a second capture.
		remember(sessionId, key, attempt.canonical());
		return true;
	}

	/**
	 * Keep the digest of one streamed snapshot, bounded per session.
	 *
	 * <p>It is the comparison digest, which is what a declaration carries: a client compares a chunk it kept across
	 * sessions, and the canonical's level-global sub-tick counter would otherwise make every one of those comparisons
	 * differ. The digest kept here and the one the child answers with are the same function, so a declaration that
	 * arrives after its chunk was streamed is settled on the same terms as one that arrives before.
	 */
	private void remember(UUID sessionId, ChunkHashComparer.ChunkKey key, byte[] canonical) {
		var sent = streamed.computeIfAbsent(sessionId, ignored -> new java.util.LinkedHashMap<>());
		if (sent.size() >= MAX_REMEMBERED_DIGESTS) sent.clear();
		sent.put(key, gladiatorsarius.coworld.common.hash.CanonicalChunkHasher.comparison(canonical));
		if (!CoWorldLog.isDebugEnabled()) return;
		var members = streamedMembers.computeIfAbsent(sessionId, ignored -> new java.util.LinkedHashMap<>());
		if (members.size() >= MAX_REMEMBERED_DIGESTS) members.clear();
		members.put(key, gladiatorsarius.coworld.common.hash.CanonicalMemberDigests.line(canonical));
	}

	/** Drop this session's queue and its place in the capture budget; it will receive nothing more. */
	public void retire(UUID sessionId) {
		queues.remove(Objects.requireNonNull(sessionId, "session"));
		delivered.remove(sessionId);
		planned.remove(Objects.requireNonNull(sessionId, "session"));
		streamed.remove(Objects.requireNonNull(sessionId, "session"));
		streamedMembers.remove(sessionId);
		carriedIdentities.forget(sessionId);
		budget.release(sessionId);
	}

	/** How many sessions this sender is planning for. */
	public int sessionCount() {
		return queues.size();
	}

	/**
	 * The inputs one session's current plan was built from.
	 *
	 * <p>{@code docs/sync.md} refreshes the pending queue when the player's chunk, the direction they are moving, or the
	 * requested areas change, which is exactly these fields: the chunk the sample falls in, the sign of the movement on
	 * each horizontal axis, and the two chunk sets. The vector itself is not the trigger - it changes on almost every
	 * tick a player walks, and a re-sort of a full view square measures about 0.5 ms, so a per-tick re-sort would cost
	 * more than the ordering it buys.
	 *
	 * <p>The two chunk sets are compared by what they contain, not by which collection holds it. A replan replaces the
	 * pending order and leaves the in-flight chunk alone, so a caller whose equal set is a new collection every tick
	 * would replan every tick and send the head of the plan again and again instead of ever reaching the rest of it. The
	 * chain caches its sets, so production takes the identity fast path and pays nothing; a caller that rebuilds an
	 * equal set pays one linear scan, which is still far below the re-sort it avoids.
	 */
	private static final class Planned {
		private final Identifier dimension;
		private final int centerX;
		private final int centerZ;
		private final int facingX;
		private final int facingZ;
		private final Collection<ChunkPos> ownership;
		private final Collection<ChunkPos> view;

		private Planned(BackgroundSyncQueue.PlayerSample previous, BackgroundSyncQueue.PlayerSample current,
				Collection<ChunkPos> ownership, Collection<ChunkPos> view) {
			this.dimension = current.dimension();
			this.centerX = chunkCoordinate(current.x());
			this.centerZ = chunkCoordinate(current.z());
			boolean moving = previous != null && previous.tick() == current.tick() - 1
				&& previous.dimension().equals(current.dimension())
				&& !previous.discontinuous() && !current.discontinuous();
			this.facingX = moving ? (int) Math.signum(current.x() - previous.x()) : 0;
			this.facingZ = moving ? (int) Math.signum(current.z() - previous.z()) : 0;
			this.ownership = ownership;
			this.view = view;
		}

		private boolean matches(Planned other) {
			return other != null
				&& facingX == other.facingX && facingZ == other.facingZ
				&& centerX == other.centerX && centerZ == other.centerZ
				&& dimension.equals(other.dimension)
				&& sameChunks(ownership, other.ownership)
				&& sameChunks(view, other.view);
		}

		/** The same chunks in the same order, whether or not the caller handed the same collection back. */
		private static boolean sameChunks(Collection<ChunkPos> one, Collection<ChunkPos> other) {
			if (one == other) return true;
			if (one.size() != other.size()) return false;
			return one.equals(other);
		}
	}

	/** The chunk a block position falls in, using the same rounding the ordering queue uses. */
	private static int chunkCoordinate(double blocks) {
		return (int) Math.floor(Math.floor(blocks) / 16.0);
	}
}
