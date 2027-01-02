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

	/**
	 * The fewest ticks between two refusal-driven re-sends of the same chunk. A destination that reports the same
	 * refusal every tick must not be able to drive a capture loop on the server: one report clears one record, and the
	 * next one for that chunk is ignored until this window has passed.
	 */
	static final int REFUSAL_RESEND_TICKS = RESEND_TICKS;
	/**
	 * How many refusal-driven captures one session may have inside one resend window. The spacing bounds one chunk; this
	 * bounds a child that refuses every chunk it is sent, so its reports cannot spend the capture budget the other
	 * sessions are waiting on.
	 */
	static final int MAX_REFUSAL_RESENDS_PER_WINDOW = 4;

	/** When each chunk was last re-sent because the destination said it dropped the snapshot. */
	private final Map<UUID, Map<ChunkHashComparer.ChunkKey, Long>> refusedResent = new HashMap<>();
	/** The start of each session's current window and how many refusal-driven captures it has had in it. */
	private final Map<UUID, long[]> refusalWindow = new HashMap<>();

	/**
	 * Whether a session's catch-up relay already carries this chunk. A carried chunk is one the destination is fed tick
	 * by tick from the boundary its snapshot opened at, so the twenty-tick window must not send it again: a second
	 * snapshot installs at a newer boundary, moves the destination's readiness past the relay's baseline and leaves
	 * every later final marker refused as behind it. Set by the caller that owns both; absent, every chunk behaves as
	 * it did before.
	 */
	private Carried carried = (session, dimension, chunk) -> false;

	/** One session's relay set, as the snapshot sender needs to ask about it. */
	@FunctionalInterface
	public interface Carried {
		boolean carried(UUID session, Identifier dimension, ChunkPos chunk);
	}

	/** Tell the sender which chunks a session's catch-up relay already carries. */
	public void carriedByRelay(Carried carried) {
		this.carried = carried == null ? (session, dimension, chunk) -> false : carried;
	}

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
	 * Offer one chunk again because the destination reported that it dropped the snapshot, and say whether anything was
	 * cleared.
	 *
	 * <p>Two checks stand between a report and a capture. The chunk has to be one this session was actually sent - a
	 * report for a chunk with no delivery record is a report about something this server never sent, and acting on it
	 * would let a child choose what the server captures. And two reports for the same chunk inside
	 * {@link #REFUSAL_RESEND_TICKS} clear one record between them, so a destination that repeats itself costs one
	 * re-send rather than one per report.
	 */
	public boolean resendOnRefusal(UUID sessionId, Identifier dimension, ChunkPos chunk) {
		Objects.requireNonNull(sessionId, "session");
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(chunk, "chunk");
		var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
		// A chunk the session's relay carries is already being fed to the destination tick by tick from the boundary
		// its snapshot opened at. Offering it again installs at a newer boundary and moves the destination's readiness
		// out from under the relay, which is the divergence this whole change exists to prevent - and the relay's own
		// resend is what rebaselines it. So a report for a carried chunk clears nothing and the chunk is not re-sent.
		if (carried.carried(sessionId, dimension, chunk)) return false;
		var sent = delivered.get(sessionId);
		if (sent == null || !sent.containsKey(key)) return false;
		var resent = refusedResent.computeIfAbsent(sessionId, ignored -> new HashMap<>());
		long now = ticks.completedTick();
		var last = resent.get(key);
		if (last != null && now - last < REFUSAL_RESEND_TICKS) return false;
		// Per chunk the spacing above already bounds the rate; across a session it does not, and a child that refuses
		// every chunk it is sent would otherwise drive a capture for each of them and spend the budget the other
		// sessions' captures come out of. One window's worth of reports per session is the cap; the rest wait for the
		// next window.
		var window = refusalWindow.computeIfAbsent(sessionId, ignored -> new long[]{now, 0L});
		if (now - window[0] >= REFUSAL_RESEND_TICKS) {
			window[0] = now;
			window[1] = 0L;
		}
		if (window[1] >= MAX_REFUSAL_RESENDS_PER_WINDOW) return false;
		window[1]++;
		resent.put(key, now);
		sent.remove(key);
		return true;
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
		return next(sessionId, previous, current, ownership, view, background, preparing, List.of(),
			chunk -> List.of());
	}

	/**
	 * The same plan, naming the units being prepared and reading each chunk's entity identities from the level.
	 *
	 * <p>A snapshot names its unit's member identities, because the install is per chunk and a destination cannot
	 * otherwise tell a reference to a member of a chunk it has not received yet from a reference to something outside
	 * the unit. The set has to be the whole unit's and it has to be read now, from the level: a set built from the
	 * captures taken so far would depend on the order the chunks happen to be captured in, which is the order
	 * dependence the field exists to remove.
	 *
	 * @param preparingUnits the chunk set of each unit this session is preparing
	 * @param identitiesOf   one chunk's entity identities as the level holds them now
	 */
	public Optional<SnapshotPackets.Snapshot> next(UUID sessionId, BackgroundSyncQueue.PlayerSample previous,
			BackgroundSyncQueue.PlayerSample current, Collection<ChunkPos> ownership, Collection<ChunkPos> view,
			Map<Identifier, ? extends Collection<ChunkPos>> background, Collection<ChunkPos> preparing,
			Collection<? extends Collection<ChunkPos>> preparingUnits,
			java.util.function.Function<ChunkPos, List<UUID>> identitiesOf) {
		Objects.requireNonNull(sessionId, "session");
		Objects.requireNonNull(current, "current sample");
		Objects.requireNonNull(ownership, "ownership chunks");
		Objects.requireNonNull(view, "view chunks");
		Objects.requireNonNull(background, "background chunks");
		Objects.requireNonNull(preparing, "preparing chunks");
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
				// A chunk the session's own relay carries is not offered again on this timer: the relay is that
				// chunk's carrier, and its own recovery path asks for a fresh snapshot through resend() when it cannot
				// state a tick. Without this, every preparing attempt re-captured and re-sent its unit's chunk every
				// twenty ticks, and each send moved the destination's boundary away from the relay's baseline.
				if (last != null && carried.carried(sessionId, current.dimension(), position)) continue;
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
				boundary.get().generation(), canonical, unitMembers(key.position(), preparingUnits, identitiesOf)));
		} finally {
			queue.finish(chunk);
		}
	}

	/**
	 * The member identities of the unit this chunk belongs to, read from the level now.
	 *
	 * <p>Empty when the plan named no unit for the chunk, which is what a caller that tracks none passes: the snapshot
	 * then says nothing about its unit, and the destination installs it with only its own rows to go on.
	 */
	private static List<UUID> unitMembers(ChunkPos chunk, Collection<? extends Collection<ChunkPos>> preparingUnits,
			java.util.function.Function<ChunkPos, List<UUID>> identitiesOf) {
		if (preparingUnits == null || identitiesOf == null) return List.of();
		for (var unit : preparingUnits) {
			if (unit == null || !unit.contains(chunk)) continue;
			var members = new java.util.LinkedHashSet<UUID>();
			for (var member : unit) {
				if (member == null) continue;
				var identities = identitiesOf.apply(member);
				if (identities != null) members.addAll(identities);
				// A unit that has grown past the bound is not named at all: the snapshot then says nothing about its
				// members, which is the behaviour of a sender that knows none, and the install keeps the refusal it had
				// rather than throwing inside the tick. Dropped items, experience orbs and arrows count towards this,
				// so the bound is a real one and not a mob count.
				if (members.size() > SnapshotPackets.MAX_UNIT_MEMBERS) {
					CoWorldLog.info("[sync] unit names more members than a snapshot may carry members={} bound={}"
						+ " chunk={},{}", members.size(), SnapshotPackets.MAX_UNIT_MEMBERS, chunk.x(), chunk.z());
					return List.of();
				}
			}
			return List.copyOf(members);
		}
		return List.of();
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
	 * <p>Nothing is sent from here: a chunk that turns out to be replaced is left to the plan, which offers it on its
	 * own schedule.
	 */
	public void settle(UUID sessionId, Identifier dimension, ChunkPos chunk) {
		Objects.requireNonNull(sessionId, "session");
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(chunk, "chunk");
		var key = new ChunkHashComparer.ChunkKey(dimension, chunk);
		var sent = streamed.get(sessionId);
		byte[] remembered = sent == null ? null : sent.get(key);
		// Nothing remembered means this server never streamed the chunk to this session: there is nothing to confirm,
		// and the plan settles it when it offers the chunk.
		if (remembered == null) return;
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
		refusedResent.remove(sessionId);
		// The window goes with the session: a session id that comes back must not inherit the count of the one that
		// retired, or it would start its first window with captures already spent.
		refusalWindow.remove(sessionId);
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
