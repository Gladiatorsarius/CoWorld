package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The real server's chunk snapshot chain: the versions, marks, boundaries, ordering, tracking and stepper one
 * session's snapshots come from, built once per server start and ticked once per server tick.
 *
 * <p>{@code docs/sync.md} fixes the path this joins, and every piece of it already exists; this class gives each of
 * them its production caller instead of adding a second implementation of one:
 * <ul>
 * <li>{@link ServerChunkMarks} reports the block, block-entity, entity and scheduled-tick changes into the versions
 * the snapshots name; the server entrypoint installs the instance this chain watches with, the way it installs the
 * border trigger, because a mixin cannot hold one.</li>
 * <li>{@link ServerChunkVersions} is anchored at the completed tick a chunk's first snapshot is taken at, and moves
 * one version for every tick in which a mark reports a change.</li>
 * <li>{@link ServerChunkBoundaries} states the tick, version and owner generation a snapshot names.</li>
 * <li>{@link ChunkSnapshotSender} orders a session's chunks, takes the server's one capture for this tick from
 * {@link ServerCaptureBudget}, and turns the next chunk into a packet.</li>
 * <li>{@link ServerChunkTracking} watches the chunks whose snapshot is in flight, so every later change moves their
 * version without a capture.</li>
 * <li>{@link SessionSnapshots} keeps each session's last authoritative sample and sends at most one snapshot per
 * session per tick.</li>
 * </ul>
 *
 * <p>The order inside one tick is fixed: every tracked chunk's version moves first, then each joined session's next
 * snapshot goes out. A change made in this tick is therefore part of the version a snapshot sent in the same tick
 * names. A chunk nothing has anchored yet is anchored at this completed tick with version zero, because a capture and
 * the version it starts from are one operation; without that anchor the sender would find no boundary for any chunk
 * and nothing would ever be sent.
 *
 * <p>A session's chunk sets are built once and kept until an input the docs name changes - its dimension, its centre
 * chunk, its ownership radius or its view distance - because {@code SessionChunkSets.around} walks the whole square and
 * a view square of the widest supported view distance is 4225 chunks to allocate every tick otherwise. What that costs
 * is stated rather than hidden: a chunk that changes class without moving the player keeps the class it was cached
 * with until the next recompute, which changes its ordering priority and never whether it is sent.
 *
 * <p>What it cannot see is stated in {@code docs/sync.md} and not hidden here: a change no mark covers keeps the
 * chunk's version, and the real server's own {@code Level.random} draws are not routed into a partition yet. A
 * snapshot leaves this class as one packet; {@code ServerSyncCoordinator.sendSnapshot} is what splits it into parts
 * and paces them, one part per session per tick.
 *
 * <p>Server thread only. It reads the sets, ownership and samples its caller states and sends nothing itself: the
 * caller's {@link SessionSnapshots.Sends} is the only thing that leaves this class.
 */
public final class ServerChunkSnapshotChain {
	/** Who owns a chunk, and the generation the owner holds it at. */
	public interface Ownership {
		Optional<UUID> ownerSessionOf(Identifier dimension, ChunkPos position);

		long generationOf(ChunkHashComparer.ChunkKey chunk);
	}

	/** What one joined session asks for, and where its authoritative sample comes from. */
	public interface Sessions {
		/** The session's requested ownership radius, or a negative number when it has no live session. */
		int ownershipRadius(UUID session);

		/** The session's view radius: its client's view distance capped by this server's own. Never negative. */
		int viewDistance(UUID session);

		/** The authoritative sample of this session's player at this completed tick, or null when it has none. */
		BackgroundSyncQueue.PlayerSample sampleOf(UUID session, long completedTick);

		/**
		 * The chunk set of each unit this session is preparing in one dimension, which a snapshot names as its unit's
		 * members. A session that tracks no units answers empty, and its snapshots then say nothing about their unit.
		 */
		default java.util.List<? extends java.util.Collection<ChunkPos>> preparingUnits(UUID session,
				Identifier dimension) {
			return java.util.List.of();
		}

		/**
		 * One chunk's entity identities as the level holds them now, which is what a snapshot's unit member list is
		 * built from: reading the captures taken so far would make the list depend on capture order.
		 */
		default List<UUID> identitiesOf(Identifier dimension, ChunkPos chunk) {
			return List.of();
		}

		/**
		 * The chunks this session holds an active offer for in one dimension: the unit it is preparing. Those come
		 * first in its plan, because nothing can be prepared before their snapshots arrive.
		 */
		default List<ChunkPos> preparing(UUID session, Identifier dimension) {
			return List.of();
		}
	}

	/** No chunk is a session's: every chunk is the real server's, at generation zero. */
	public static final Ownership NO_OWNERSHIP = new Ownership() {
		@Override
		public Optional<UUID> ownerSessionOf(Identifier dimension, ChunkPos position) {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
			return Optional.empty();
		}

		@Override
		public long generationOf(ChunkHashComparer.ChunkKey chunk) {
			Objects.requireNonNull(chunk, "chunk");
			return 0L;
		}
	};

	/**
	 * The most chunks this tracks at once, which bounds what one server can be asked to remember. A view square of the
	 * widest supported view distance is 65 by 65 chunks, and this holds a whole square for every session the server
	 * may accept at once before a tracked chunk is refused.
	 */
	static final int MAX_TRACKED_CHUNKS = 65_536;

	private static final SessionChunkSets.Sets NO_CHUNKS = new SessionChunkSets.Sets(List.of(), List.of());

	private final ServerChunkBoundaries.Ticks ticks;
	private final ServerChunkVersions versions = new ServerChunkVersions();
	private final ServerChunkMarks marks;
	private final ServerCaptureBudget budget = new ServerCaptureBudget();
	private final ChunkSnapshotSender sender;
	private final ServerChunkTracking tracking;
	private final SessionSnapshots stepper;
	/** Where a sent chunk's boundary is reported, so a handover's source can start from the bytes it sent. */
	private Seeded seeded = (session, dimension, chunk, completedTick, version) -> { };
	private final Sessions sessions;
	private final Set<UUID> joined = new LinkedHashSet<>();
	private final Map<UUID, Built> built = new HashMap<>();

	/**
	 * Builds the chain around the pieces it joins.
	 *
	 * @param ticks the server's completed tick, which is the tick a snapshot may name
	 * @param captures the real server's capture of one chunk at one boundary
	 * @param ownership who owns a chunk and at which generation
	 * @param sessions what a joined session asks for and where its sample comes from
	 * @param marks the change marks this chain watches chunks with; the caller installs that instance
	 */
	public ServerChunkSnapshotChain(ServerChunkBoundaries.Ticks ticks, ChunkSnapshotSender.Captures captures,
			Ownership ownership, Sessions sessions, ServerChunkMarks marks) {
		this(ticks, captures, ownership, sessions, marks, ChunkSnapshotSender.Hashes.NEVER);
	}

	/**
	 * @param hashes whether a session already holds the capture this chain is about to send; a confirmed capture is
	 *               answered and not sent, per docs/rejoin.md
	 */
	public ServerChunkSnapshotChain(ServerChunkBoundaries.Ticks ticks, ChunkSnapshotSender.Captures captures,
			Ownership ownership, Sessions sessions, ServerChunkMarks marks, ChunkSnapshotSender.Hashes hashes) {
		this.ticks = Objects.requireNonNull(ticks, "ticks");
		Objects.requireNonNull(captures, "captures");
		Objects.requireNonNull(ownership, "ownership");
		this.sessions = Objects.requireNonNull(sessions, "sessions");
		this.marks = Objects.requireNonNull(marks, "marks");
		var boundaries = new ServerChunkBoundaries(ticks, versions, ownership::generationOf);
		this.sender = new ChunkSnapshotSender(chunk -> boundaryOf(boundaries, chunk), anchorScoped(captures), budget,
			ticks, hashes);
		this.tracking = new ServerChunkTracking(versions, marks, MAX_TRACKED_CHUNKS);
		this.stepper = new SessionSnapshots(sender, new SessionSnapshots.Chunks() {
			@Override
			public SessionChunkSets.Sets forSession(UUID session, Identifier dimension, ChunkPos center) {
				return chunkSets(session, dimension, center, ownership);
			}

			@Override
			public java.util.List<? extends java.util.Collection<ChunkPos>> preparingUnits(UUID session,
					Identifier dimension) {
				return ServerChunkSnapshotChain.this.preparingUnits(session, dimension);
			}

			@Override
			public List<UUID> identitiesOf(Identifier dimension, ChunkPos chunk) {
				return ServerChunkSnapshotChain.this.identitiesOf(dimension, chunk);
			}
		}, this::trackSent);
	}

	/** The plan the stepper uses, which is what the sender is handed: a test drives the same object. */
	SessionSnapshots.Chunks chunks() {
		return stepper.chunks();
	}

	/** The unit chunk sets this session is preparing, which the plan hands to the sender for a snapshot's members. */
	java.util.List<? extends java.util.Collection<ChunkPos>> preparingUnits(UUID session, Identifier dimension) {
		return sessions.preparingUnits(session, dimension);
	}

	/** One chunk's entity identities as the level holds them now, which the plan hands to the sender as its reader. */
	List<UUID> identitiesOf(Identifier dimension, ChunkPos chunk) {
		return sessions.identitiesOf(dimension, chunk);
	}

	/** The sets one session was last given, and the inputs they were built from. */
	private record Built(Identifier dimension, ChunkPos center, int ownershipRadius, int viewDistance,
			List<ChunkPos> preparing, SessionChunkSets.Sets sets) {
		private boolean matches(Identifier dimension, ChunkPos center, int ownershipRadius, int viewDistance,
				List<ChunkPos> preparing) {
			return this.ownershipRadius == ownershipRadius && this.viewDistance == viewDistance
				&& this.dimension.equals(dimension) && this.center.equals(center)
				&& this.preparing.equals(preparing);
		}
	}

	/**
	 * The version bookkeeping every snapshot boundary and every installed owner cycle goes through. There is one such
	 * object per server, and the caller that installs a cycle has to use this one: a second instance would let a
	 * snapshot name a boundary the installed state has already moved past.
	 */
	public long completedTick() {
		return ticks.completedTick();
	}

	/** The version bookkeeping every snapshot boundary and every installed owner cycle goes through. */
	public ServerChunkVersions versions() {
		return versions;
	}

	/** A session that may receive chunk snapshots: the handshake accepted it for a live connection. */
	public void join(UUID session) {
		joined.add(Objects.requireNonNull(session, "session"));
	}

	/** Its connection ended: its sample, its plan and the chunks it tracked go with it. */
	public void leave(UUID session) {
		if (session == null || !joined.remove(session)) return;
		stepper.retire(session);
		tracking.releaseSession(session);
		built.remove(session);
	}

	/**
	 * One server tick: move every tracked chunk's version, then send at most one snapshot per joined session.
	 *
	 * @param sends where each snapshot goes; the caller owns the connection and its failure handling
	 */
	public void tick(SessionSnapshots.Sends sends) {
		Objects.requireNonNull(sends, "sends");
		long completedTick = ticks.completedTick();
		tracking.tickAll(completedTick);
		for (UUID session : joined) {
			BackgroundSyncQueue.PlayerSample sample = sessions.sampleOf(session, completedTick);
			if (sample != null) tickSession(session, sample, sends);
		}
	}

	/** The server stopped: nothing is tracked or planned any more, and a restart starts with a free capture budget. */
	public void stop() {
		for (UUID session : List.copyOf(joined)) leave(session);
		budget.reset();
	}

	private void tickSession(UUID session, BackgroundSyncQueue.PlayerSample sample, SessionSnapshots.Sends sends) {
		stepper.tick(session, sample, sends);
	}

	/**
	 * Starts tracking a chunk the moment its snapshot goes out: the boundary it was captured at is the version every
	 * later change advances, and every change from the next tick on is marked while the snapshot is in flight.
	 *
	 * <p>The stepper reports it after a successful send, so a snapshot that never went out tracks nothing.
	 */
	private void trackSent(UUID session, Identifier dimension, ChunkPos chunk, long completedTick, long version) {
		tracking.track(new ChunkHashComparer.ChunkKey(dimension, chunk), session, completedTick);
		seeded.seeded(session, dimension, chunk, completedTick, version);
	}

	/**
	 * Settle one chunk a session has declared, now rather than when the plan next offers it. See
	 * {@link ChunkSnapshotSender#settle}.
	 */
	public void settleDeclared(UUID session, Identifier dimension, ChunkPos chunk) {
		if (session == null || dimension == null || chunk == null) return;
		sender.settle(session, dimension, chunk);
	}

	/**
	 * One chunk's snapshot has to reach this session again on its next tick: the recovery delta-sync.md names when a
	 * tick's change cannot be stated as a record. It goes through this chain rather than a second sender, so the child
	 * installs it the way it installed the first one and the boundary and version it names are this server's own
	 * bookkeeping.
	 */
	/**
	 * The destination reported that it dropped one snapshot: offer that chunk again, if it is one this session was
	 * sent and the report is not inside the spacing window. Returns whether anything was cleared.
	 */
	/**
	 * Tell the sender which chunks a session's catch-up relay already carries, so it does not send them again on its
	 * own timer. See {@link ChunkSnapshotSender.Carried}.
	 */
	public void carriedByRelay(ChunkSnapshotSender.Carried carried) {
		sender.carriedByRelay(carried);
	}

	public boolean resendOnRefusal(UUID session, Identifier dimension, ChunkPos chunk) {
		return sender.resendOnRefusal(session, dimension, chunk);
	}

	public void resend(UUID session, Identifier dimension, ChunkPos chunk) {
		if (session == null || dimension == null || chunk == null) return;
		sender.resend(session, dimension, chunk);
	}

	/** Told the moment one chunk's snapshot has gone out, with the tick it was captured at. */
	@FunctionalInterface
	public interface Seeded {
		/**
		 * @param completedTick the tick the snapshot was captured at, which is the boundary it named
		 * @param version the version that boundary carries; a relay re-seeded from it starts its records from this
		 * 	number, because the destination anchors the chunk here and refuses anything it reads as older
		 */
		void seeded(UUID session, Identifier dimension, ChunkPos chunk, long completedTick, long version);
	}

	/** Where that is reported; the default reports nothing. */
	public void onSeeded(Seeded listener) {
		seeded = listener == null ? (session, dimension, chunk, completedTick, version) -> { } : listener;
	}

	/**
	 * The boundary a snapshot of this chunk names: the one the version bookkeeping already holds, or - for a chunk
	 * nothing has anchored yet - this completed tick at version zero, which is the state the capture is about to be
	 * taken from.
	 */
	private Optional<ChunkSnapshotSender.Boundary> boundaryOf(ServerChunkBoundaries boundaries,
			ChunkHashComparer.ChunkKey chunk) {
		Optional<ChunkSnapshotSender.Boundary> stated = boundaries.boundaryOf(chunk);
		if (stated.isPresent()) return stated;
		versions.anchor(chunk, ticks.completedTick(), 0L);
		return boundaries.boundaryOf(chunk);
	}

	/**
	 * The real server's capture, with the anchor this chain states for a chunk it has not sent dropped again when the
	 * capture produces nothing.
	 *
	 * <p>A capture and the version it starts from are one operation, so the anchor is stated before the capture. An
	 * anchor that outlives a refused capture would name the tick of an attempt that never happened, and every later
	 * attempt would be refused for a tick the level has long moved past - which is the state a chunk that was not
	 * resident when its turn came would otherwise stay in forever. A chunk whose snapshot is already in flight keeps
	 * its anchor: that version belongs to the send, not to this attempt. A capture that throws is refused here rather
	 * than thrown through the server's tick, because the chunk comes back on the next plan.
	 */
	private ChunkSnapshotSender.Captures anchorScoped(ChunkSnapshotSender.Captures captures) {
		return (chunk, boundary) -> {
			ChunkSnapshotSender.Captures.Captured captured;
			try {
				captured = captures.capture(chunk, boundary);
			} catch (RuntimeException unreadable) {
				dropUnsentAnchor(chunk);
				CoWorldLog.warn("[sync] chunk snapshot capture threw chunk={},{} error={}", chunk.position().x(),
					chunk.position().z(), unreadable.toString());
				return ChunkSnapshotSender.Captures.Captured.declined(false, unreadable.toString());
			}
			if (captured.bytes().isEmpty()) dropUnsentAnchor(chunk);
			return captured;
		};
	}

	/** Drops the anchor of a chunk no send owns, so its next attempt is anchored at the tick it is taken at. */
	private void dropUnsentAnchor(ChunkHashComparer.ChunkKey chunk) {
		if (tracking.tracks(chunk)) return;
		versions.drop(chunk);
	}

	/**
	 * The two ordered classes this session's snapshots start from, at the centre the caller sampled.
	 *
	 * <p>The square is kept until one of its four inputs changes. {@code docs/sync.md} refreshes the pending queue when
	 * the player's chunk, its movement or the requested areas change, which are exactly those inputs.
	 */
	private SessionChunkSets.Sets chunkSets(UUID session, Identifier dimension, ChunkPos center, Ownership ownership) {
		int ownershipRadius = sessions.ownershipRadius(session);
		if (ownershipRadius < 0) return NO_CHUNKS;
		int viewDistance = sessions.viewDistance(session);
		Built cached = built.get(session);
		var preparing = sessions.preparing(session, dimension);
		if (cached != null && cached.matches(dimension, center, ownershipRadius, viewDistance, preparing)) {
			return cached.sets();
		}
		var sets = SessionChunkSets.around(dimension, center, ownershipRadius, viewDistance, session,
			ownership::ownerSessionOf, (preparedDimension, prepared) -> preparing);
		built.put(session, new Built(dimension, center, ownershipRadius, viewDistance, preparing, sets));
		return sets;
	}
}
