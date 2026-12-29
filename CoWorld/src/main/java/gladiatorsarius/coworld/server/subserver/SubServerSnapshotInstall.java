package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.ResidentChunkBlockRestore;
import gladiatorsarius.coworld.common.hash.ResidentChunkGeneralInstall;
import gladiatorsarius.coworld.common.hash.SnapshotEnvelopeBatch;
import gladiatorsarius.coworld.common.hash.ResidentChunkSnapshotInstall;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.ScheduledTickClock;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.hash.SnapshotSlotDiff;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

/**
 * Installs one snapshot the real server sent into this child's copy of a chunk it owns.
 *
 * <p>The order is refusal first: the child must be authorized for the unit at exactly the generation the snapshot
 * names, the level must not be handling a tick, and the chunk must be a plain {@code LevelChunk}. Only then is any
 * state touched.
 *
 * <p>The install primitive accepts one differing block slot, so the destination finds that slot itself: the child
 * captures its own chunk, compares it with the incoming bytes, and asks {@link SnapshotSlotDiff} - which uses the
 * install's own index arithmetic - for the one slot. Equal bytes mean nothing to write and any slot will do; more
 * than one difference is refused, because the primitive would refuse it anyway and a refusal is not an install.
 *
 * <p>The chunk's random state comes from the snapshot's own {@code random} root, which the capture wrote from a
 * {@code RngCapture.PartitionState} and which reads back as one. Adopting the source's stream is what a destination
 * continuing the source's simulation does; inventing one would change the simulation.
 *
 * <p>Two clocks meet here. The snapshot's boundary is the real server's completed tick, and it is what the catch-up
 * session records, because deltas are sequenced against that clock. The install itself, and the anchor it reports,
 * run on this child's own completed tick: the native capture and restore read the level at the tick it just finished,
 * so the chunk's continuation starts on this level's clock, one tick per completed child tick. The canonical bytes do
 * not contain either clock, so the two never have to agree for the state to be the same state.
 *
 * <p>Server thread only, at a paused tail, like the primitive it calls.
 */
public final class SubServerSnapshotInstall {
	/** What one install attempt did. Only {@link #INSTALLED} means any state changed. */
	public enum Outcome {
		INSTALLED,
		/**
		 * Written, with its light queued: the engine publishes the light on its own thread, so the chunk is verified
		 * at a later paused tail before it counts as installed or is advertised as caught up.
		 */
		PENDING_VERIFICATION,
		/**
		 * Nothing was written: the capture that decides how this chunk installs could not be read, because the engine's
		 * worker held the light publication gate at this tail. That is a tail to try again at, not a verdict - the chunk
		 * is untouched and still this child's, so it must not be dropped.
		 */
		DEFERRED_PUBLICATION,
		/**
		 * Nothing was written, and the snapshot is not tried again either: the tail that would have retried it could not
		 * keep it (the deferral bound ran out, the intake filled up, or a newer snapshot for the same chunk took its
		 * place). The chunk is untouched and still this child's, so it is neither dropped nor halted; the snapshot is
		 * lost, and the real server's resend is what installs the chunk.
		 */
		DEFERRED_DROPPED,
		/** The child is not authorized for this unit at the generation the snapshot names. */
		REFUSED_NOT_OWNED,
		/** The level is handling a tick, so there is no paused tail to install at. */
		REFUSED_NOT_PAUSED,
		/** The chunk is not a plain level chunk; a mod's chunk subclass is not something this slice installs into. */
		REFUSED_NOT_A_PLAIN_CHUNK,
		/** The chunk differs from the snapshot in more than one block slot, or in something other than one slot. */
		REFUSED_NOT_ONE_SLOT,
		/** The one differing slot is a block pair the one-slot restore does not handle. */
		REFUSED_UNSUPPORTED_PAIR,
		/**
		 * A newer boundary is already installed for this chunk, so this snapshot's state is older than what the chunk
		 * holds. Nothing was written and the chunk is not dropped: it is the newer state, which its boundary names.
		 */
		REFUSED_STALE,
		/**
		 * The install wrote part of the snapshot and then could not verify it. The chunk is neither its old state nor
		 * the snapshot's, so it must not be ticked: the caller releases it and lets the real server reclaim.
		 */
		REFUSED_UNVERIFIED,
		/** The arguments or the snapshot's own bytes are unusable. */
		REFUSED_MALFORMED,
		/** The primitive threw; it installs all of a cycle or none of it, so nothing is installed. */
		FAILED
	}

	/**
	 * The boundary this child's copy of the chunk now continues from, on the source's logical timeline: the snapshot's
	 * completed tick, version and owner generation. The child level's own tick the install ran at is not part of it;
	 * the difference between the two clocks is the chunk's offset, and both advance one per completed child tick.
	 */
	public record Anchor(ChunkPos position, long completedTick, long version, long generation, BlockPos selected) {
		public Anchor {
			Objects.requireNonNull(position, "position");
			Objects.requireNonNull(selected, "selected");
		}
	}

	/**
	 * What a deferred install needs to finish at a later tail: the snapshot it came from, the bytes it has to equal,
	 * and the bookkeeping that only becomes true once the verification passes.
	 */
	public record Pending(SnapshotPackets.Snapshot snapshot, byte[] wanted, CompoundTag root,
			CanonicalReader.Limits limits, ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary boundary,
			RngCapture.Partitions partitions, RngCapture.PartitionState partition, ChunkCatchUpSession session,
			SubServerChunkRandoms randoms, BlockPos selected) {
		public Pending {
			// These four are read before the verification runs, so they are always the installer's own.
			Objects.requireNonNull(snapshot, "snapshot");
			Objects.requireNonNull(wanted, "wanted");
			Objects.requireNonNull(root, "root");
			Objects.requireNonNull(session, "session");
		}

		public ChunkPos position() {
			return new ChunkPos(snapshot.x(), snapshot.z());
		}
	}

	/** One attempt's answer: the outcome, the anchor only when something was installed, and the state a deferred
	 * install still needs. */
	public record Result(Outcome outcome, Anchor anchor, Pending pending) {
		public Result {
			Objects.requireNonNull(outcome, "outcome");
		}

		public Result(Outcome outcome, Anchor anchor) {
			this(outcome, anchor, null);
		}

		public boolean installed() {
			return outcome == Outcome.INSTALLED && anchor != null;
		}

		/** Whether the chunk is written and waiting for its light to publish before the verification. */
		public boolean awaitsVerification() {
			return outcome == Outcome.PENDING_VERIFICATION && pending != null;
		}

		/** Whether nothing was written and the snapshot should be tried again at a later paused tail. */
		public boolean deferred() {
			return outcome == Outcome.DEFERRED_PUBLICATION;
		}
	}

	/**
	 * What authorizes an install into one chunk at one generation.
	 *
	 * <p>Two things authorize preparation, and they are different questions. After a commit the child owns the unit,
	 * so its own ownership at the snapshot's generation is the authority. Before a commit it owns nothing there, and
	 * the offer it is preparing is the authority: an offer names the attempt, the unit, the destination session and
	 * the source generation of every chunk in it, so it authorizes exactly that unit at exactly that generation.
	 */
	@FunctionalInterface
	public interface Authority {
		boolean authorizes(Identifier dimension, ChunkPos chunk, long generation);
	}

	/** Authority from this child's own committed ownership only. */
	public static Authority ownership(SubServerOwnership ownership) {
		Objects.requireNonNull(ownership, "ownership");
		return (dimension, chunk, generation) ->
			ownership.generationOf(dimension, chunk).orElse(Long.MIN_VALUE) == generation;
	}

	/** Authority from a commit, or from the offer this child is preparing a unit under before its commit. */
	public static Authority ownedOrOffered(SubServerOwnership ownership, SubServerOffers offers) {
		Objects.requireNonNull(ownership, "ownership");
		Objects.requireNonNull(offers, "offers");
		return (dimension, chunk, generation) -> {
			if (ownership.generationOf(dimension, chunk).orElse(Long.MIN_VALUE) == generation) return true;
			var session = ownership.session();
			return session.isPresent() && offers.authorizedAttempt(session.get(), chunk, generation).isPresent();
		};
	}

	private SubServerSnapshotInstall() {
	}

	/**
	 * Installs the snapshot into this child's chunk at a paused tail.
	 *
	 * @param entities the chunk's own entities, which the capture compares as part of the chunk
	 * @param randoms the child's random partitions, which take the installed baseline's own stream on success
	 */
	public static Result install(ServerLevel level, Authority authority, SnapshotPackets.Snapshot snapshot,
								 ChunkCatchUpSession session, CanonicalReader.Limits limits,
								 List<? extends Entity> entities, SubServerChunkRandoms randoms) {
		if (level == null || authority == null || snapshot == null || session == null || limits == null
				|| entities == null || randoms == null) {
			return new Result(Outcome.REFUSED_MALFORMED, null);
		}
		var position = new ChunkPos(snapshot.x(), snapshot.z());
		if (!level.dimension().identifier().equals(snapshot.dimension())) {
			return refuse(Outcome.REFUSED_MALFORMED, snapshot, "another dimension");
		}
		if (!authority.authorizes(snapshot.dimension(), position, snapshot.generation())) {
			return refuse(Outcome.REFUSED_NOT_OWNED, snapshot, "not authorized at this generation");
		}
		if (level.isHandlingTick()) {
			return refuse(Outcome.REFUSED_NOT_PAUSED, snapshot, "the level is handling a tick");
		}
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		if (chunk.getClass() != LevelChunk.class) {
			return refuse(Outcome.REFUSED_NOT_A_PLAIN_CHUNK, snapshot, "not a plain level chunk");
		}
		if (session.state() != ChunkCatchUpSession.State.AWAITING_SNAPSHOT) {
			return refuse(Outcome.REFUSED_MALFORMED, snapshot, "the session is not awaiting a snapshot");
		}
		try {
			// The catch-up boundary is the real server's clock; the capture, the restore and the anchor run on this
			// level's own completed tick.
			var boundary = new ChunkCatchUp.Boundary(snapshot.completedTick(), snapshot.version());
			var scope = new ChunkCatchUp.Scope(session.attempt(), snapshot.dimension(), position, snapshot.generation());
			long captureTick = level.getGameTime();
			// The decode below is a full pass over every block row, and the capture that follows it refuses this tail
			// when the engine is publishing. Look at the gate first, so a busy tail costs one look instead of a decode,
			// a shift and possibly an encode of the whole snapshot.
			try {
				ChunkSnapshotCapture.requireFreeLightGate(level);
			} catch (PublishedLightGate.Busy busy) {
				return deferred(position, busy);
			}
			// The snapshot states its scheduled due times on the source's logical clock; this level reads them on its
			// own, so they move by the offset this install fixes: logical = child tick + offset. The root is decoded once
			// and moved in place: a shift that re-encoded the whole chunk only to decode it again would pay for two
			// passes over every block row to change a handful of due times.
			long offset = Math.subtractExact(snapshot.completedTick(), captureTick);
			var wantedRoot = SnapshotAdapter.decodeRoot(snapshot.canonical(), limits, snapshot.dimension(), position);
			boolean shifted = ScheduledTickClock.shift(wantedRoot, -offset);
			// Only a due time that actually moved needs the bytes rewritten; without one the snapshot's own bytes are
			// the clock-corrected bytes, and re-encoding them would be the same document at the cost of a full pass.
			byte[] wanted = shifted ? ScheduledTickClock.encode(wantedRoot) : snapshot.canonical();
			var partition = RngCapture.PartitionState.read(wantedRoot.getCompound("random")
				.orElseThrow(() -> new IllegalArgumentException("the snapshot carries no random root")));
			var partitions = new RngCapture.Partitions();
			partitions.install(position, partition);
			// The capture that decides how this chunk installs reads the light, and that read takes the engine's
			// publication gate: a publication in progress makes this a tail to try again at, not a refusal. The catch
			// is scoped to this call so a light read after a write can never be mistaken for one before it.
			byte[] before;
			try {
				before = ChunkSnapshotCapture.captureAtTickTail(level, chunk, captureTick, entities, partitions);
			} catch (PublishedLightGate.Busy busy) {
				return deferred(position, busy);
			}
			BlockPos slot;
			if (Arrays.equals(before, wanted)) {
				slot = new BlockPos(position.getMinBlockX(), level.getMinY(), position.getMinBlockZ());
			} else {
				var beforeRoot = SnapshotAdapter.decodeRoot(before, limits, snapshot.dimension(), position);
				var wantedBlocks = wantedRoot.getList("blocks")
					.orElseThrow(() -> new IllegalArgumentException("the snapshot carries no block list"));
				var beforeBlocks = beforeRoot.getList("blocks")
					.orElseThrow(() -> new IllegalArgumentException("the chunk capture carries no block list"));
				var only = SnapshotSlotDiff.between(level, position, beforeBlocks, wantedBlocks).only().orElse(null);
				if (only == null) {
					// More than one slot differs, so this destination never held the source's state: the general
					// install replaces terrain, block entities, metadata, scheduled queues and light instead.
					return generalInstall(level, chunk, position, snapshot, session, limits, entities, randoms,
						wanted, wantedRoot, captureTick, scope, boundary);
				}
				slot = only.slot();
			}
			var expected = new ResidentChunkSnapshotInstall.ExpectedBaseline(session.attempt(), scope, boundary, slot,
				chunk.getBlockState(slot));
			try {
				ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, session, expected,
					snapshot.generation(), boundary, captureTick, wanted, limits, entities, partitions);
			} catch (PublishedLightGate.Busy busy) {
				// This is not only the deciding capture before the write: a verification capture after it can meet a
				// publication too. The deferral is safe because the block restore rolls the write back and rethrows the
				// refusal as itself, so the destination is the state this retry expects to find.
				return deferred(position, busy);
			}
			// The baseline's streams are the ones this chunk now draws from; a partition from the state it replaced
			// belongs to that state and is handed back rather than kept beside it.
			var dimension = snapshot.dimension().toString();
			if (randoms.holds(dimension, position)) {
				randoms.release(dimension, position);
			}
			randoms.adopt(dimension, position, partition);
			return new Result(Outcome.INSTALLED,
				new Anchor(position, snapshot.completedTick(), snapshot.version(), snapshot.generation(), slot));
		} catch (ResidentChunkBlockRestore.UnsupportedBlockPairException unsupported) {
			return refuse(Outcome.REFUSED_UNSUPPORTED_PAIR, snapshot,
				"the one-slot restore does not handle this block pair");
		} catch (RuntimeException failure) {
			CoWorldLog.warn("[subserver] snapshot install failed chunk={} reason={}",
				position.x() + "," + position.z(), failure);
			return new Result(Outcome.FAILED, null);
		}
	}

	/**
	 * The general step for a destination that never held the source's state. It writes the snapshot's terrain, block
	 * entities, metadata, scheduled queues and light, then verifies by recapturing the chunk, and only a verified
	 * install publishes the catch-up session and adopts the baseline's streams.
	 */
	private static Result generalInstall(ServerLevel level, LevelChunk chunk, ChunkPos position,
			SnapshotPackets.Snapshot snapshot, ChunkCatchUpSession session, CanonicalReader.Limits limits,
			List<? extends Entity> entities, SubServerChunkRandoms randoms, byte[] wanted, CompoundTag wantedRoot,
			long captureTick, ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary boundary) {
		var unit = new TransferUnit(snapshot.dimension(), Set.of(position));
		var envelope = new SnapshotEnvelopeBatch.Envelope(position, captureTick, snapshot.version(),
			snapshot.generation(), wantedRoot);
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(envelope));
		var partitions = new RngCapture.Partitions();
		var partition = RngCapture.PartitionState.read(wantedRoot.getCompound("random")
			.orElseThrow(() -> new IllegalArgumentException("the snapshot carries no random root")));
		partitions.install(position, partition);
		var pending = new Pending(snapshot, wanted, wantedRoot, limits, scope, boundary, partitions, partition, session,
			randoms, new BlockPos(position.getMinBlockX(), level.getMinY(), position.getMinBlockZ()));
		var outcome = ResidentChunkGeneralInstall.installAtPausedTickTail(level, chunk, wantedRoot, wanted, batch,
			limits, entities, partitions);
		if (outcome == ResidentChunkGeneralInstall.Outcome.PENDING_VERIFICATION) {
			// The light is queued and the engine publishes it on its own thread, so this chunk is not the snapshot's
			// yet: nothing is published, anchored or adopted until a later tail verifies it.
			return new Result(Outcome.PENDING_VERIFICATION, null, pending);
		}
		if (outcome != ResidentChunkGeneralInstall.Outcome.INSTALLED) {
			CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}",
				position.x() + "," + position.z(), outcome);
			// Terrain is staged before the first write, so only a refusal there leaves the chunk untouched. Every
			// later one has already changed it, and a chunk that is neither state must not be ticked.
			return new Result(outcome == ResidentChunkGeneralInstall.Outcome.REFUSED_TERRAIN
				? Outcome.REFUSED_NOT_ONE_SLOT : Outcome.REFUSED_UNVERIFIED, null);
		}
		return verified(pending);
	}

	/**
	 * Finishes a deferred install at a paused tail. While the engine has not published the queued light the chunk
	 * stays pending; once it has, the recapture either anchors the chunk or drops it.
	 */
	public static Result verify(ServerLevel level, Pending pending) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(pending, "pending");
		var position = pending.position();
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		// The batch states the boundary the state belongs to, and the verification runs at a later tick than the
		// install did: every step that checks that boundary needs this tail's tick, not the install's.
		var unit = new TransferUnit(pending.snapshot().dimension(), Set.of(position));
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(position,
			level.getGameTime(), pending.snapshot().version(), pending.snapshot().generation(), pending.root())));
		// The entities a capture compares are the chunk's own at this tail, not the list the install was given: the
		// restore replaced that set with the snapshot's, so the install-time list is stale here.
		var entities = level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class),
			entity -> entity.chunkPosition().equals(position));
		var outcome = ResidentChunkGeneralInstall.verifyAtPausedTickTail(level, chunk, pending.root(),
			pending.wanted(), batch, pending.limits(), entities, pending.partitions());
		if (outcome == ResidentChunkGeneralInstall.Outcome.PENDING_VERIFICATION) {
			return new Result(Outcome.PENDING_VERIFICATION, null, pending);
		}
		if (outcome != ResidentChunkGeneralInstall.Outcome.INSTALLED) {
			CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}",
				position.x() + "," + position.z(), outcome);
			return new Result(Outcome.REFUSED_UNVERIFIED, null);
		}
		return verified(pending);
	}

	/** The bookkeeping a verified install leaves behind: the session's boundary, the anchor and the chunk's streams. */
	private static Result verified(Pending pending) {
		var position = pending.position();
		if (!pending.session().noteInstalled(pending.scope(), pending.boundary())) {
			throw new IllegalStateException("resident snapshot session changed during install; keep the destination paused");
		}
		var dimension = pending.snapshot().dimension().toString();
		if (pending.randoms().holds(dimension, position)) {
			pending.randoms().release(dimension, position);
		}
		pending.randoms().adopt(dimension, position, pending.partition());
		var snapshot = pending.snapshot();
		return new Result(Outcome.INSTALLED, new Anchor(position, snapshot.completedTick(), snapshot.version(),
			snapshot.generation(), pending.selected()));
	}

	/**
	 * The answer to a capture the engine's publication gate refused: nothing has been written, so this is a tail to
	 * try again at rather than a refusal of the snapshot or a chunk to drop.
	 */
	private static Result deferred(ChunkPos position, PublishedLightGate.Busy busy) {
		CoWorldLog.debug("[subserver] snapshot deferred chunk={} reason={}",
			position.x() + "," + position.z(), busy.getMessage());
		return new Result(Outcome.DEFERRED_PUBLICATION, null);
	}

	private static Result refuse(Outcome outcome, SnapshotPackets.Snapshot snapshot, String reason) {
		CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}", snapshot.x() + "," + snapshot.z(), reason);
		return new Result(outcome, null);
	}

	/**
	 * The child's snapshot intake: frames arrive on the link's reader thread, and every install happens at the paused
	 * tail of the child's own tick.
	 *
	 * <p>Two decisions are made here, and both are refusals before anything is touched. A snapshot is this child's
	 * only when it names the session the real server accepted for this connection, so a frame for another session is
	 * dropped rather than installed. A snapshot is installed only when {@link Authority} allows that chunk at the
	 * generation it names, so an unowned, unoffered or wrong-generation snapshot never reaches the primitive.
	 *
	 * <p>What a successful install leaves behind is the bookkeeping the producing side reads: the chunk's boundary in
	 * {@link SubServerChunkVersions}, which is the completed tick and version its next cycle steps from. The random
	 * partition the baseline carries is adopted by the install itself, which is where that baseline's own root is
	 * read. Nothing here ticks a chunk, publishes a result or decides that a chunk is caught up; the caller owns the
	 * tail, and the install primitive owns the paused write.
	 */
	public static final class Intake {
		/** One chunk this intake installed, with the anchor the caller needs to start producing from it. */
		public record Installed(SnapshotPackets.Snapshot snapshot, Anchor anchor) {
			public Installed {
				Objects.requireNonNull(snapshot, "snapshot");
				Objects.requireNonNull(anchor, "anchor");
			}
		}

		/** What one snapshot in a drain became: an install, or the outcome that refused it. */
		public record Attempt(SnapshotPackets.Snapshot snapshot, Installed installed, Outcome refusal) {
			public Attempt {
				Objects.requireNonNull(snapshot, "snapshot");
			}

			/** Whether the refusal came after the chunk had already been written, so it must not be ticked. */
			public boolean untrustworthy() {
				return installed == null && (refusal == Outcome.REFUSED_UNVERIFIED || refusal == Outcome.FAILED);
			}
		}

		/** Installs one authorized snapshot at this paused tail. The implementation owns the level and its entities. */
		@FunctionalInterface
		public interface Installer {
			Result install(SnapshotPackets.Snapshot snapshot, ChunkCatchUpSession session);
		}

		/**
		 * Finishes one deferred install at this paused tail. The state is the one the installer handed back, so the
		 * same caller that installs is the one that verifies, and nobody else can produce or interpret it.
		 */
		@FunctionalInterface
		public interface Verifier {
			Result verify(Object state);
		}

		/** What a pending install is keyed by: one chunk of one dimension. */
		private final SubServerOwnership ownership;
		private final Authority authority;
		private final SubServerChunkVersions versions;
		private final int capacity;
		private final ArrayDeque<Waiting> waiting = new ArrayDeque<>();
		/** Installs that wrote their chunk and are waiting for the engine to publish the light they queued. */
		private final Map<Chunk, Held> pending = new LinkedHashMap<>();
		/**
		 * The snapshots a drain has taken and the tails they had been deferred for. A drain empties the queue before it
		 * installs, so without this a resend that arrives during the drain sees a chunk with nothing queued, starts the
		 * deferral count again, and supersedes the deferred copy - a client that resends on every tick could then defer a
		 * chunk for as long as it liked.
		 */
		private final Map<Chunk, Waiting> drained = new HashMap<>();
		/**
		 * How many tails a pending install may wait for the engine to publish its light. One verification runs per
		 * tail, so this is also the number of ticks: a worker that never publishes must not hold a chunk forever.
		 */
		static final int MAX_VERIFY_ATTEMPTS = 100;

		/** One pending install and how many tails it has been waiting. */
		private record Held(Object state, int attempts) {
		}

		/** One queued snapshot and how many tails its install has been deferred for. */
		private record Waiting(SnapshotPackets.Snapshot snapshot, int deferrals) {
		}

		/**
		 * How many tails a queued snapshot may be deferred for before it is dropped. A deferral costs one look at
		 * the gate on the entry capture, and a full capture and a rollback on the one-slot path, so the bound is set for a
		 * condition that is transient by nature rather than for the cost of retrying: a minute of tails at twenty per
		 * second, which only a worker that never lets go of the gate reaches.
		 */
		static final int MAX_DEFERRALS = 1200;

		public Intake(SubServerOwnership ownership, SubServerOffers offers, SubServerChunkVersions versions,
				int capacity) {
			this.ownership = Objects.requireNonNull(ownership, "ownership");
			this.authority = ownedOrOffered(ownership, offers);
			this.versions = Objects.requireNonNull(versions, "versions");
			if (capacity < 1) throw new IllegalArgumentException("an intake needs room for one snapshot");
			this.capacity = capacity;
		}

		/**
		 * One snapshot from the link's reader thread. A snapshot for another session, a repeat of one still waiting or
		 * already installed, and one that arrives when the queue is full are refused: a refused snapshot costs a
		 * fresh attempt, while a queue that grows without a bound would cost the child its memory.
		 */
		public synchronized boolean accept(SnapshotPackets.Snapshot snapshot) {
			if (snapshot == null) return false;
			var session = ownership.session();
			if (session.isEmpty() || !session.get().equals(snapshot.sessionId())) {
				return refuse(snapshot, "another session");
			}
			var key = keyOf(snapshot);
			for (var queued : waiting) {
				if (sameBoundary(queued.snapshot(), snapshot)) return false;
			}
			// A snapshot a drain is installing right now is neither queued nor pending, so a resend of it would start its
			// deferral count again. It is not lost - the drain puts it back - so the resend is refused and the count it has
			// already reached stands.
			var inFlight = drained.get(key);
			if (inFlight != null && sameBoundary(inFlight.snapshot(), snapshot)) return false;
			if (installed(snapshot)) return false;
			// A snapshot for a chunk this child is still verifying supersedes that attempt: the chunk is written again
			// from the newer snapshot, and the older one's verification would judge state it no longer holds. The other
			// way round it does not: a snapshot the chunk already holds, or an older one, is refused here rather than
			// dropping the verification, which would leave the chunk written with nothing left to vouch for it.
			var held = pending.get(key);
			if (held != null) {
				var verifying = snapshotOf(held.state());
				if (verifying != null && !olderThan(verifying, snapshot)) {
					return refuse(snapshot, "a newer snapshot is still being verified");
				}
				pending.remove(key);
			}
			// A newer snapshot supersedes the one still queued for the same chunk, for the same reason the pending
			// attempt is dropped: installing the older one afterwards would write stale terrain over the newer state, and
			// the boundary would refuse to move back, leaving the chunk producing from a state its boundary does not name.
			// The other order does not supersede anything: an older snapshot that arrives while a newer one is queued is
			// refused here, because it would install after the newer one and write stale terrain over it.
			for (var queued : waiting) {
				if (sameChunk(queued.snapshot(), snapshot) && olderThan(snapshot, queued.snapshot())) {
					return refuse(snapshot, "a newer snapshot is already queued");
				}
			}
			waiting.removeIf(queued -> sameChunk(queued.snapshot(), snapshot) && olderThan(queued.snapshot(), snapshot));
			if (waiting.size() >= capacity) {
				return refuse(snapshot, "the intake is full");
			}
			waiting.addLast(new Waiting(snapshot, 0));
			return true;
		}

		/** How many snapshots are waiting for the next tail. */
		public synchronized int waiting() {
			return waiting.size();
		}

		/**
		 * Every waiting snapshot, in arrival order, installed at this paused tail on the server thread. A refused
		 * install changes nothing and does not stop the snapshots behind it, because each one is its own attempt.
		 */
		public List<Attempt> drainAtTickTail(Installer installer) {
			Objects.requireNonNull(installer, "installer");
			var taken = new ArrayList<Waiting>();
			synchronized (this) {
				taken.addAll(waiting);
				// Recorded before the queue is emptied, so a resend that arrives while this drain runs is recognised as a
				// repeat of a snapshot that is still on its way to an answer.
				for (var queued : taken) drained.put(keyOf(queued.snapshot()), queued);
				waiting.clear();
			}
			var attempts = new ArrayList<Attempt>(taken.size());
			for (var queued : taken) {
				attempts.add(installOne(queued, installer));
			}
			return attempts;
		}

		private Attempt installOne(Waiting queued, Installer installer) {
			try {
				return installOneAtTickTail(queued, installer);
			} finally {
				synchronized (this) {
					drained.remove(keyOf(queued.snapshot()), queued);
				}
			}
		}

		private Attempt installOneAtTickTail(Waiting queued, Installer installer) {
			var snapshot = queued.snapshot();
			var session = ownership.session();
			if (session.isEmpty() || !session.get().equals(snapshot.sessionId())) {
				refuse(snapshot, "another session");
				return new Attempt(snapshot, null, Outcome.REFUSED_MALFORMED);
			}
			var position = new ChunkPos(snapshot.x(), snapshot.z());
			if (!authority.authorizes(snapshot.dimension(), position, snapshot.generation())) {
				refuse(snapshot, "not authorized at this generation");
				return new Attempt(snapshot, null, Outcome.REFUSED_NOT_OWNED);
			}
			var installedBoundary = versions.boundary(snapshot.dimension().toString(), position);
			if (installedBoundary.isPresent() && installedBoundary.get().generation() == snapshot.generation()
				&& olderThan(snapshot, installedBoundary.get())) {
				// A newer state is already installed here. Writing this older one would leave the chunk producing from
				// a state its boundary does not name, so it is refused before anything is touched.
				refuse(snapshot, "a newer boundary is already installed");
				return new Attempt(snapshot, null, Outcome.REFUSED_STALE);
			}
			// The same rule at the other end of the window: a newer snapshot can reach the pending map after this one was
			// queued (it was drained while this one waited, or it arrived during that drain), and installing this older
			// one would replace state a newer snapshot has already written and is still verifying.
			synchronized (this) {
				var held = pending.get(keyOf(snapshot));
				var verifying = held == null ? null : snapshotOf(held.state());
				if (verifying != null && olderThan(snapshot, verifying)) {
					refuse(snapshot, "a newer snapshot is still being verified");
					return new Attempt(snapshot, null, Outcome.REFUSED_STALE);
				}
			}
			var catchUp = new ChunkCatchUpSession(UUID.randomUUID());
			Result result = installer.install(snapshot, catchUp);
			if (result != null && result.deferred()) {
				return requeueAfterDeferral(snapshot, queued, position, result);
			}
			if (result != null && result.awaitsVerification()) {
				synchronized (this) {
					pending.put(keyOf(snapshot), new Held(result.pending(), 0));
				}
				CoWorldLog.debug("[subserver] snapshot pending verification chunk={} tick={}",
					snapshot.x() + "," + snapshot.z(), snapshot.completedTick());
				return new Attempt(snapshot, null, Outcome.PENDING_VERIFICATION);
			}
			if (result == null || !result.installed()) {
				var outcome = result == null ? Outcome.REFUSED_MALFORMED : result.outcome();
				refuse(snapshot, result == null ? "no answer" : outcome.toString());
				return new Attempt(snapshot, null, outcome);
			}
			var anchor = result.anchor();
			if (!versions.anchor(snapshot.dimension().toString(), position, anchor.completedTick(), anchor.version(),
				anchor.generation())) {
				// The boundary for this chunk and dimension already moved past this anchor in the same generation, so the
				// chunk holds a newer state than this snapshot names and the install has just written stale state over it:
				// the caller must not keep ticking it. The checks above make this unreachable; it is a net, and it halts
				// the child.
				CoWorldLog.warn("[subserver] snapshot anchored behind the chunk's boundary chunk={} tick={} version={}",
					snapshot.x() + "," + snapshot.z(), anchor.completedTick(), anchor.version());
				return new Attempt(snapshot, null, Outcome.REFUSED_UNVERIFIED);
			}
			CoWorldLog.debug("[subserver] snapshot installed chunk={} tick={} version={} generation={}",
				snapshot.x() + "," + snapshot.z(), anchor.completedTick(), anchor.version(), anchor.generation());
			return new Attempt(snapshot, new Installed(snapshot, anchor), null);
		}

		/**
		 * Puts a snapshot the tail could not read back at the front of the queue, or says why it is not going back.
		 *
		 * <p>Nothing was written, so the chunk was never touched and the snapshot is not dropped for this: it keeps its
		 * place and is installed at the next tail. Three things stop that. A deferral bound reached means every tail
		 * refused a readable capture, and this child cannot produce from a state it never installed. A queue the link
		 * refilled in the meantime has no room for it. And a newer snapshot for the same chunk that is already queued is
		 * the one that installs, so this one is not tried again - nothing was written and the newer state wins.
		 */
		private Attempt requeueAfterDeferral(SnapshotPackets.Snapshot snapshot, Waiting queued, ChunkPos position,
				Result result) {
			var deferrals = queued.deferrals() + 1;
			if (deferrals >= MAX_DEFERRALS) {
				// Nothing was written in any of those tails, so the chunk is untouched and still this child's: dropping
				// the snapshot costs a resend, while calling it untrustworthy would halt a child over a chunk that was
				// never written.
				CoWorldLog.warn("[subserver] snapshot dropped after {} tails without a readable capture chunk={}",
					deferrals, position.x() + "," + position.z());
				return new Attempt(snapshot, null, Outcome.DEFERRED_DROPPED);
			}
			synchronized (this) {
				// The queue was drained for this tail, so the link can have filled it again since: this snapshot goes
				// back in front only if there is room and nothing queued for its chunk has superseded it.
				if (waiting.size() >= capacity) {
					CoWorldLog.warn("[subserver] snapshot dropped because the intake is full chunk={}",
						position.x() + "," + position.z());
					return new Attempt(snapshot, null, Outcome.DEFERRED_DROPPED);
				}
				if (superseded(snapshot)) {
					CoWorldLog.debug("[subserver] snapshot superseded while deferred chunk={}",
						position.x() + "," + position.z());
					return new Attempt(snapshot, null, Outcome.DEFERRED_DROPPED);
				}
				waiting.addFirst(new Waiting(snapshot, deferrals));
			}
			return new Attempt(snapshot, null, result.outcome());
		}

		/**
		 * Every deferred install, verified at this paused tail. A chunk whose light the engine has not published stays
		 * pending; one that verifies is anchored and becomes an install; one that refuses is dropped. A pending chunk
		 * whose session has changed is dropped without touching it, because this child no longer owns it.
		 */
		public List<Attempt> verifyAtTickTail(Verifier verifier) {
			Objects.requireNonNull(verifier, "verifier");
			List<Map.Entry<Chunk, Held>> taken;
			synchronized (this) {
				taken = new ArrayList<>(pending.entrySet());
			}
			var settled = new ArrayList<Attempt>();
			for (var entry : taken) {
				var held = entry.getValue();
				var state = held.state();
				var snapshot = snapshotOf(state);
				var session = ownership.session();
				if (snapshot == null || session.isEmpty() || !session.get().equals(snapshot.sessionId())) {
					synchronized (this) {
						pending.remove(entry.getKey(), held);
					}
					continue;
				}
				if (held.attempts() >= MAX_VERIFY_ATTEMPTS) {
					// The engine never published the light this install queued, so the chunk can never be shown to
					// hold the snapshot: it is dropped like any other unverified install rather than waiting forever.
					synchronized (this) {
						pending.remove(entry.getKey(), held);
					}
					CoWorldLog.warn("[subserver] chunk abandoned after {} tails without a published light chunk={}",
						held.attempts(), entry.getKey().x() + "," + entry.getKey().z());
					settled.add(new Attempt(snapshot, null, Outcome.REFUSED_UNVERIFIED));
					continue;
				}
				Result result = verifier.verify(state);
				if (result != null && result.awaitsVerification()) {
					synchronized (this) {
						pending.put(entry.getKey(), new Held(state, held.attempts() + 1));
					}
					continue;
				}
				synchronized (this) {
					pending.remove(entry.getKey(), held);
				}
				if (result == null || !result.installed()) {
					var outcome = result == null ? Outcome.REFUSED_MALFORMED : result.outcome();
					CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}",
						entry.getKey().x() + "," + entry.getKey().z(), outcome);
					settled.add(new Attempt(snapshot, null, outcome));
					continue;
				}
				var anchor = result.anchor();
				if (!versions.anchor(entry.getKey(), anchor.completedTick(),
					anchor.version(), anchor.generation())) {
					// The boundary moved past this anchor while the light was publishing, so this chunk holds a newer
					// state than the verified one and must not be produced from under this boundary.
					CoWorldLog.warn("[subserver] verified snapshot anchored behind the chunk's boundary chunk={}"
							+ " tick={} version={}", entry.getKey().x() + "," + entry.getKey().z(),
						anchor.completedTick(), anchor.version());
					settled.add(new Attempt(snapshot, null, Outcome.REFUSED_UNVERIFIED));
					continue;
				}
				CoWorldLog.debug("[subserver] snapshot verified chunk={} tick={} version={}",
					entry.getKey().x() + "," + entry.getKey().z(), anchor.completedTick(),
					anchor.version());
				settled.add(new Attempt(snapshot, new Installed(snapshot, anchor), null));
			}
			return settled;
		}

		/** How many installs are waiting for their light to publish and their verification. */
		public synchronized int pendingCount() {
			return pending.size();
		}

		/** Drop one chunk's deferred install: this child released it, or the session it belonged to ended. */
		public synchronized boolean dropPending(String dimension, ChunkPos position) {
			return pending.remove(new Chunk(dimension, position.x(), position.z())) != null;
		}

		/** Drop every deferred install, for a session that stopped or a commit that supersedes them. */
		public synchronized int dropAllPending() {
			int dropped = pending.size();
			pending.clear();
			return dropped;
		}

		/** The snapshot a pending state came from, or null when it is not one this intake stored. */
		private static SnapshotPackets.Snapshot snapshotOf(Object state) {
			return state instanceof Pending pendingState ? pendingState.snapshot() : null;
		}

		/** The key one snapshot's chunk is queued, verified and anchored under. */
		/**
		 * Refuses one snapshot for one reason, on the one line every refusal uses: the caller reads as the checks in
		 * order, and a reason added later cannot pick a different shape for the message.
		 */
		private static boolean refuse(SnapshotPackets.Snapshot snapshot, String reason) {
			CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}",
				snapshot.x() + "," + snapshot.z(), reason);
			return false;
		}

		private static Chunk keyOf(SnapshotPackets.Snapshot snapshot) {
			return new Chunk(snapshot.dimension().toString(), snapshot.x(), snapshot.z());
		}

		/** A snapshot this child already installed: same chunk, generation, boundary and version. */
		private boolean installed(SnapshotPackets.Snapshot snapshot) {
			var position = new ChunkPos(snapshot.x(), snapshot.z());
			var boundary = versions.boundary(snapshot.dimension().toString(), position);
			return boundary.isPresent() && boundary.get().completedTick() == snapshot.completedTick()
				&& boundary.get().version() == snapshot.version()
				&& ownership.generationOf(snapshot.dimension(), position).orElse(Long.MIN_VALUE)
					== snapshot.generation();
		}

		private static boolean sameChunk(SnapshotPackets.Snapshot first, SnapshotPackets.Snapshot second) {
			return first.x() == second.x() && first.z() == second.z()
				&& first.dimension().equals(second.dimension());
		}

		/** Whether a snapshot queued for this chunk has already superseded this one. */
		private boolean superseded(SnapshotPackets.Snapshot snapshot) {
			for (var queued : waiting) {
				if (!sameChunk(queued.snapshot(), snapshot)) continue;
				if (sameBoundary(queued.snapshot(), snapshot) || olderThan(snapshot, queued.snapshot())) return true;
			}
			return false;
		}

		/** Whether this snapshot's state is older than a boundary already recorded for its chunk. */
		private static boolean olderThan(SnapshotPackets.Snapshot snapshot, SubServerChunkVersions.Boundary boundary) {
			return snapshot.completedTick() < boundary.completedTick() || snapshot.version() < boundary.version();
		}

		/** Whether the first snapshot's state is older than the second's. */
		private static boolean olderThan(SnapshotPackets.Snapshot first, SnapshotPackets.Snapshot second) {
			return first.completedTick() < second.completedTick() || first.version() < second.version();
		}

		private static boolean sameBoundary(SnapshotPackets.Snapshot first, SnapshotPackets.Snapshot second) {
			return first.x() == second.x() && first.z() == second.z()
				&& first.dimension().equals(second.dimension())
				&& first.completedTick() == second.completedTick()
				&& first.version() == second.version()
				&& first.generation() == second.generation();
		}
	}
}
