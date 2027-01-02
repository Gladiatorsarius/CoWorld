package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.ResidentChunkBlockRestore;
import gladiatorsarius.coworld.common.hash.ResidentChunkGeneralInstall;
import gladiatorsarius.coworld.common.hash.SnapshotEnvelopeBatch;
import gladiatorsarius.coworld.common.hash.SnapshotEntityRestore;
import gladiatorsarius.coworld.common.hash.SnapshotReferencePrune;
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
import gladiatorsarius.coworld.server.sync.ChunkEntityLoad;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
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
		/** The child is not authorized for this unit at the generation the snapshot names. */
		REFUSED_NOT_OWNED,
		/**
		 * A newer snapshot for this chunk is already installed here, or written and waiting for its verification, so
		 * this one is stale: nothing was written, and installing it would move the chunk's boundary backwards.
		 */
		REFUSED_SUPERSEDED,
		/** The level is handling a tick, so there is no paused tail to install at. */
		REFUSED_NOT_PAUSED,
		/** The chunk is not a plain level chunk; a mod's chunk subclass is not something this slice installs into. */
		REFUSED_NOT_A_PLAIN_CHUNK,
		/** The chunk differs from the snapshot in more than one block slot, or in something other than one slot. */
		REFUSED_NOT_ONE_SLOT,
		/** The one differing slot is a block pair the one-slot restore does not handle. */
		REFUSED_UNSUPPORTED_PAIR,
		/**
		 * The install wrote part of the snapshot and then could not verify it. The chunk is neither its old state nor
		 * the snapshot's, so it must not be ticked: the caller releases it and lets the real server reclaim.
		 */
		REFUSED_UNVERIFIED,
		/** The arguments or the snapshot's own bytes are unusable. */
		REFUSED_MALFORMED,
		/**
		 * A member's identity is known to the level and its own lookup cannot find the copy, so the snapshot's copy was
		 * refused instead of being added beside it. Retryable: the manager registers a move on a later tick than the one
		 * that made it, and a later attempt can relocate the copy.
		 */
		REFUSED_IDENTITY_UNREACHABLE,
		/**
		 * The adapter has no mapping for this chunk's own state, so the capture the install and its verification both
		 * need cannot be read. Unlike {@link #FAILED} this is not a throw of unknown kind: the mapping is a property of
		 * the adapter and the state, so the same state is unreadable at every later attempt and the unit can never
		 * install here.
		 */
		REFUSED_UNREADABLE_STATE,
		/**
		 * The primitive threw. That is not the same as "nothing was written": a cycle that throws before its first
		 * write leaves the chunk as it was, and one that throws after it leaves the chunk part of the snapshot's, which
		 * is why {@code untrustworthy()} treats this outcome the way it treats a refused verification.
		 */
		FAILED
	}

	/**
	 * The anchors one child's install compares against: the boundary it installed a chunk at, the boundary a pending
	 * install wrote there, and whether it owns the chunk at all.
	 *
	 * <p>The anchor comes first because it is the boundary the chunk reached; a pending install has no anchor yet, since
	 * the anchor is recorded when the verification passes, so the boundary that install wrote is the fallback. Ownership
	 * is the third answer and is not a boundary at all: a chunk this child gave back is the source's, and a release drops
	 * its anchor with the ownership.
	 */
	public static SnapshotEntityRestore.Anchors anchors(SubServerChunkVersions versions, Intake snapshots,
			SubServerOwnership ownership, Identifier dimension) {
		Objects.requireNonNull(versions, "versions");
		Objects.requireNonNull(snapshots, "snapshots");
		Objects.requireNonNull(ownership, "ownership");
		Objects.requireNonNull(dimension, "dimension");
		return new SnapshotEntityRestore.Anchors() {
			@Override
			public Optional<SnapshotEntityRestore.Boundary> installedAt(ChunkPos position) {
				return versions.installedAnchor(dimension, position)
					.map(installed -> new SnapshotEntityRestore.Boundary(installed.completedTick(),
						installed.version()))
					.or(() -> snapshots.writtenBoundary(dimension, position));
			}

			@Override
			public boolean owns(ChunkPos position) {
				return ownership.generationOf(dimension, position).isPresent();
			}
		};
	}

	/**
	 * The slot a chunk with nothing to write is anchored at.
	 *
	 * <p>Any slot will do when the bytes already match, but not literally any: the source track refuses a slot on the
	 * chunk's edge, because a capture there is not interior to the chunk it claims, and the chunk's own minimum corner
	 * is on two edges at once. That refused the tracking of nearly every unit chunk that installed with nothing to
	 * write, so the anchor sits in the middle of the chunk instead.
	 */
	static BlockPos interiorSlot(ChunkPos position, int y) {
		return new BlockPos(position.getMinBlockX() + 8, y, position.getMinBlockZ() + 8);
	}

	/**
	 * Whether two captures disagree in the block list and nowhere else.
	 *
	 * <p>The one-slot step writes exactly one block slot and then compares the whole chunk with the snapshot, so every
	 * other field has to be the source's already. A destination that differs in one block slot by coincidence - a chunk
	 * loaded from a world save whose entities, extra metadata or random partition are its own - would be routed to that
	 * step and refused only after its write, which drops the chunk. This decides the routing from the two roots the
	 * caller already holds, so a destination that agrees in blocks and nowhere else takes the general install instead.
	 */
	static boolean differsOnlyInBlocks(CompoundTag before, CompoundTag wanted) {
		for (String key : wanted.keySet()) {
			if (!key.equals("blocks") && !Objects.equals(before.get(key), wanted.get(key))) return false;
		}
		for (String key : before.keySet()) {
			if (!key.equals("blocks") && !wanted.contains(key)) return false;
		}
		return true;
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
			List<? extends Entity> entities, SnapshotEnvelopeBatch batch, CanonicalReader.Limits limits,
			ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary boundary, RngCapture.Partitions partitions,
			RngCapture.PartitionState partition, ChunkCatchUpSession session, SubServerChunkRandoms randoms,
			BlockPos selected) {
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

		/**
		 * Whether the snapshot was not read at all: nothing was written and nothing was compared, so the caller may
		 * offer the same snapshot again at a later tail. A pending result with no pending state is exactly that.
		 */
		public boolean deferredBeforeReading() {
			return outcome == Outcome.PENDING_VERIFICATION && pending == null;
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

		/**
		 * The generation this child holds for the chunk, or {@link Long#MIN_VALUE} when it holds none. Only for the
		 * refusal line: an authority that says no has to say what it holds instead, or a generation mismatch and a
		 * unit this child was never offered look the same in the log.
		 */
		default long held(Identifier dimension, ChunkPos chunk) {
			return Long.MIN_VALUE;
		}
	}

	/** Authority from this child's own committed ownership only. */
	public static Authority ownership(SubServerOwnership ownership) {
		Objects.requireNonNull(ownership, "ownership");
		return new Authority() {
			@Override
			public boolean authorizes(Identifier dimension, ChunkPos chunk, long generation) {
				return ownership.generationOf(dimension, chunk).orElse(Long.MIN_VALUE) == generation;
			}

			@Override
			public long held(Identifier dimension, ChunkPos chunk) {
				return ownership.generationOf(dimension, chunk).orElse(Long.MIN_VALUE);
			}
		};
	}

	/** Authority from a commit, or from the offer this child is preparing a unit under before its commit. */
	public static Authority ownedOrOffered(SubServerOwnership ownership, SubServerOffers offers) {
		Objects.requireNonNull(ownership, "ownership");
		Objects.requireNonNull(offers, "offers");
		return new Authority() {
			@Override
			public boolean authorizes(Identifier dimension, ChunkPos chunk, long generation) {
				if (ownership.generationOf(dimension, chunk).orElse(Long.MIN_VALUE) == generation) return true;
				var session = ownership.session();
				return session.isPresent() && offers.authorizedAttempt(session.get(), chunk, generation).isPresent();
			}

			@Override
			public long held(Identifier dimension, ChunkPos chunk) {
				return ownership.generationOf(dimension, chunk).orElse(Long.MIN_VALUE);
			}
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
		return install(level, authority, snapshot, session, limits, entities, randoms,
			SnapshotEntityRestore.Anchors.NONE);
	}

	/**
	 * Installs the snapshot into this child's chunk at a paused tail, with the boundary this child installed each chunk at.
	 *
	 * @param anchors the install anchor per chunk, so a member this child holds live in another chunk is compared with
	 *                this snapshot's boundary and moved rather than refused as a duplicate; {@code Anchors.NONE} keeps
	 *                the refusal for a caller that tracks no anchors
	 */
	public static Result install(ServerLevel level, Authority authority, SnapshotPackets.Snapshot snapshot,
								 ChunkCatchUpSession session, CanonicalReader.Limits limits,
								 List<? extends Entity> entities, SubServerChunkRandoms randoms,
								 SnapshotEntityRestore.Anchors anchors) {
		if (level == null || authority == null || snapshot == null || session == null || limits == null
				|| entities == null || randoms == null || anchors == null) {
			return new Result(Outcome.REFUSED_MALFORMED, null);
		}
		var position = new ChunkPos(snapshot.x(), snapshot.z());
		if (!level.dimension().identifier().equals(snapshot.dimension())) {
			return refuse(Outcome.REFUSED_MALFORMED, snapshot, "another dimension");
		}
		// A player is not part of a chunk's entity set, and this is where a caller's list is first copied into a capture:
		// the pre-step capture below, the one-slot path and the delta path all copy it verbatim, and the entity graph
		// rejects a player row. Filtered here so a player-bearing list is a no-op rather than a refused install.
		entities = entities.stream()
			.filter(entity -> !(entity instanceof net.minecraft.world.entity.player.Player)).toList();
		if (!authority.authorizes(snapshot.dimension(), position, snapshot.generation())) {
			// Both numbers, because a child that owns the chunk at another generation and a child that was never
			// offered the unit are the same refusal and completely different faults.
			return refuse(Outcome.REFUSED_NOT_OWNED, snapshot, "not authorized at this generation snapshot_generation="
				+ snapshot.generation() + " held_generation=" + authority.held(snapshot.dimension(), position));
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
			// when the engine is publishing. Look at the gate first, through the same entry the guarded reads use, so a
			// busy tail costs one look instead of a decode, a shift and possibly an encode of the whole snapshot.
			try {
				if (level.getLightEngine() instanceof PublishedLightGate.Access access) {
					access.coworld$lightPublicationGate().read(() -> null);
				}
			} catch (PublishedLightGate.Busy busy) {
				CoWorldLog.debug("[subserver] snapshot deferred before reading chunk={} reason={}",
					position.x() + "," + position.z(), busy.getMessage());
				return new Result(Outcome.PENDING_VERIFICATION, null, null);
			}
			// The snapshot states its scheduled due times on the source's logical clock; this level reads them on its
			// own, so they move by the offset this install fixes: logical = child tick + offset. The root is decoded once
			// and moved in place: a shift that re-encoded the whole chunk only to decode it again would pay for two
			// passes over every block row to change a handful of due times.
			long offset = Math.subtractExact(snapshot.completedTick(), captureTick);
			var wantedRoot = SnapshotAdapter.decodeRoot(snapshot.canonical(), limits, snapshot.dimension(), position);
			if (ChunkEntityLoad.pending(level, position, wantedRoot)) {
				// The chunk's own entities are not in the level yet and this snapshot carries members, so the entity
				// replace would read a chunk that looks empty, add the snapshot's members beside copies of the
				// destination's, and refuse the chunk for a count it created itself (run 53043957112: `count expected=1
				// captured=16`, 510 item entities the scan never saw). Nothing is written and nothing compared, so this
				// is the deferral the intake already has: the snapshot goes back to the front and the next tail tries
				// again, bounded, and a chunk whose entities never load is abandoned with a warning rather than cycling
				// forever. The question is asked in `ChunkEntityLoad`, which the hand-back member install asks too, so
				// the ordering rule has one home. The same wait serves the cache round trip: a saved entity the engine
				// loads after the install placed its own is refused one identity at a time (`UUID of added entity already
				// exists`) in runs that pass, and both cases want that load finished before the set is replaced.
				// Normal level, because this is a wait and not a detail: a chunk whose entities never load turns the
				// install into a deferral the intake abandons, and a run that says nothing about it reads as a snapshot
				// that vanished.
				CoWorldLog.info("[subserver] snapshot waits for the chunk's entities chunk={} tick={}",
					snapshot.x() + "," + snapshot.z(), snapshot.completedTick());
				return new Result(Outcome.PENDING_VERIFICATION, null, null);
			}
			boolean shifted = ScheduledTickClock.shift(wantedRoot, -offset);
			// Only a due time that actually moved needs the bytes rewritten; without one the snapshot's own bytes are
			// the clock-corrected bytes, and re-encoding them would be the same document at the cost of a full pass.
			byte[] wanted = shifted ? ScheduledTickClock.encode(wantedRoot) : snapshot.canonical();
			var partition = RngCapture.PartitionState.read(wantedRoot.getCompound("random")
				.orElseThrow(() -> new IllegalArgumentException("the snapshot carries no random root")));
			var partitions = new RngCapture.Partitions();
			partitions.install(position, partition);
			byte[] before = null;
			try {
				before = ChunkSnapshotCapture.captureAtTickTail(level, chunk, captureTick, entities, partitions);
			} catch (PublishedLightGate.Busy busy) {
				if (!busy.queuedColumn()) {
					// The engine's worker holds the publication gate, or the publication moved under the read: this
					// column cannot be read at this tail and the next one can. Nothing has been written and nothing
					// compared, so the caller offers the snapshot again rather than dropping the chunk, which is what
					// FAILED from here used to do through untrustworthy().
					CoWorldLog.debug("[subserver] snapshot deferred before reading chunk={} reason={}",
						position.x() + "," + position.z(), busy.getMessage());
					return new Result(Outcome.PENDING_VERIFICATION, null, null);
				}
				// This column's own rows are queued and the engine has not published them. Waiting for a later tail is
				// the wrong answer here, because nothing guarantees one: a chunk this child generated itself can hold
				// queued light its unloaded neighbours never let the engine reconcile, and a reader then defers every
				// tail until the snapshot is abandoned and re-offered, forever. This step is not only a reader - the
				// general install replaces the column's light - so what is queued is work the install supersedes.
				CoWorldLog.debug("[subserver] snapshot not compared chunk={} reason={}",
					position.x() + "," + position.z(), busy.getMessage());
			}
			if (before == null) {
				// Nothing was read, so there is nothing to compare against: a destination whose own light has not
				// settled cannot be shown to hold the source's state, and the general step is the install for it.
				return generalInstall(level, chunk, position, snapshot, session, limits, entities, randoms,
					wanted, wantedRoot, captureTick, scope, boundary, anchors);
			}
			BlockPos slot;
			if (Arrays.equals(before, wanted)) {
				slot = interiorSlot(position, level.getMinY());
			} else {
				var beforeRoot = SnapshotAdapter.decodeRoot(before, limits, snapshot.dimension(), position);
				var wantedBlocks = wantedRoot.getList("blocks")
					.orElseThrow(() -> new IllegalArgumentException("the snapshot carries no block list"));
				var beforeBlocks = beforeRoot.getList("blocks")
					.orElseThrow(() -> new IllegalArgumentException("the chunk capture carries no block list"));
				var only = SnapshotSlotDiff.between(level, position, beforeBlocks, wantedBlocks).only().orElse(null);
				if (only == null || !differsOnlyInBlocks(beforeRoot, wantedRoot)) {
					// Either more than one slot differs, or the captures disagree outside the blocks as well. Both are
					// a destination that does not hold the source's state: the one-slot step writes one block and
					// compares the whole chunk afterwards, so a difference it does not write can only fail there -
					// after the write, which costs the chunk. The general install replaces terrain, block entities,
					// metadata, scheduled queues and light instead, and is the step that reaches the snapshot.
					return generalInstall(level, chunk, position, snapshot, session, limits, entities, randoms,
						wanted, wantedRoot, captureTick, scope, boundary, anchors);
				}
				slot = only.slot();
			}
			var expected = new ResidentChunkSnapshotInstall.ExpectedBaseline(session.attempt(), scope, boundary, slot,
				chunk.getBlockState(slot));
			ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, session, expected,
				snapshot.generation(), boundary, captureTick, wanted, limits, entities, partitions);
			// The baseline's streams are the ones this chunk now draws from; a partition from the state it replaced
			// belongs to that state and is handed back rather than kept beside it.
			if (randoms.holds(snapshot.dimension(), position)) {
				randoms.release(snapshot.dimension(), position);
			}
			randoms.adopt(snapshot.dimension(), position, partition);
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
			long captureTick, ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary boundary,
			SnapshotEntityRestore.Anchors anchors) {
		// The references this handover cannot carry are taken out before anything is created, so the restore and the
		// recapture comparison below work on the same rows: the destination has to equal the snapshot as pruned, and
		// everything the prune did not touch still has to match byte for byte.
		// Only a snapshot that names its unit's members can be pruned safely: with no member list, a reference to a
		// member of a chunk this destination has not received yet is indistinguishable from a reference to something
		// outside the unit, and pruning it would lose a reference the handover does carry. A snapshot that names none
		// keeps the refusal it had.
		var references = snapshot.unitMembers().isEmpty() ? null
			: SnapshotReferencePrune.installContext(level, position, java.util.Set.copyOf(snapshot.unitMembers()));
		if (references != null && SnapshotReferencePrune.pruneRoot(wantedRoot, position, references)) {
			var writer = new gladiatorsarius.coworld.common.hash.CanonicalWriter().rootCompound();
			gladiatorsarius.coworld.common.hash.CanonicalNbt.putAll(wantedRoot, writer);
			wanted = writer.end().toByteArray();
		}
		var unit = new TransferUnit(snapshot.dimension(), Set.of(position));
		var envelope = new SnapshotEnvelopeBatch.Envelope(position, captureTick, snapshot.version(),
			snapshot.generation(), wantedRoot);
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(envelope));
		var partitions = new RngCapture.Partitions();
		var partition = RngCapture.PartitionState.read(wantedRoot.getCompound("random")
			.orElseThrow(() -> new IllegalArgumentException("the snapshot carries no random root")));
		partitions.install(position, partition);
		var pending = new Pending(snapshot, wanted, wantedRoot, entities, batch, limits, scope, boundary, partitions,
			partition, session, randoms, interiorSlot(position, level.getMinY()));
		var outcome = ResidentChunkGeneralInstall.installAtPausedTickTail(level, chunk, wantedRoot, wanted, batch,
			limits, entities, partitions, anchors);
		if (outcome == ResidentChunkGeneralInstall.Outcome.PENDING_VERIFICATION) {
			// The light is queued and the engine publishes it on its own thread, so this chunk is not the snapshot's
			// yet: nothing is published, anchored or adopted until a later tail verifies it.
			return new Result(Outcome.PENDING_VERIFICATION, null, pending);
		}
		if (outcome != ResidentChunkGeneralInstall.Outcome.INSTALLED) {
			CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}",
				position.x() + "," + position.z(), outcome);
			// Terrain is staged before the first write, so only a refusal there leaves the chunk untouched. Every
			// later one has already changed it, and a chunk that is neither state must not be ticked. A step that threw
			// is not a refusal that names a section: it is reported as itself, because nothing was compared.
			var refused = outcome == ResidentChunkGeneralInstall.Outcome.REFUSED_IDENTITY_UNREACHABLE
				? Outcome.REFUSED_IDENTITY_UNREACHABLE
				: outcome == ResidentChunkGeneralInstall.Outcome.REFUSED_UNREADABLE_STATE
					? Outcome.REFUSED_UNREADABLE_STATE
				: outcome == ResidentChunkGeneralInstall.Outcome.REFUSED_TERRAIN
					? Outcome.REFUSED_NOT_ONE_SLOT
					: outcome == ResidentChunkGeneralInstall.Outcome.FAILED
						? Outcome.FAILED : Outcome.REFUSED_UNVERIFIED;
			return new Result(refused, null);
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
		// A player is not part of a chunk's entity set here either: the capture never carries one, so a comparison that
		// counted the destination's own player would differ from every snapshot.
		var entities = level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class),
			entity -> entity.chunkPosition().equals(position)
				&& !(entity instanceof net.minecraft.world.entity.player.Player));
		var outcome = ResidentChunkGeneralInstall.verifyAtPausedTickTail(level, chunk, pending.root(),
			pending.wanted(), batch, pending.limits(), entities, pending.partitions());
		if (outcome == ResidentChunkGeneralInstall.Outcome.PENDING_VERIFICATION) {
			return new Result(Outcome.PENDING_VERIFICATION, null, pending);
		}
		if (outcome != ResidentChunkGeneralInstall.Outcome.INSTALLED) {
			CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}",
				position.x() + "," + position.z(), outcome);
			return new Result(outcome == ResidentChunkGeneralInstall.Outcome.REFUSED_UNREADABLE_STATE
				? Outcome.REFUSED_UNREADABLE_STATE
				: outcome == ResidentChunkGeneralInstall.Outcome.FAILED
					? Outcome.FAILED : Outcome.REFUSED_UNVERIFIED, null);
		}
		return verified(pending);
	}

	/** The bookkeeping a verified install leaves behind: the session's boundary, the anchor and the chunk's streams. */
	private static Result verified(Pending pending) {
		var position = pending.position();
		if (!pending.session().noteInstalled(pending.scope(), pending.boundary())) {
			throw new IllegalStateException("resident snapshot session changed during install; keep the destination paused");
		}
		if (pending.randoms().holds(pending.snapshot().dimension(), position)) {
			pending.randoms().release(pending.snapshot().dimension(), position);
		}
		pending.randoms().adopt(pending.snapshot().dimension(), position, pending.partition());
		var snapshot = pending.snapshot();
		return new Result(Outcome.INSTALLED, new Anchor(position, snapshot.completedTick(), snapshot.version(),
			snapshot.generation(), pending.selected()));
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
				return installed == null && (refusal == Outcome.REFUSED_UNVERIFIED || refusal == Outcome.FAILED
					|| refusal == Outcome.REFUSED_UNREADABLE_STATE || refusal == Outcome.REFUSED_IDENTITY_UNREACHABLE);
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
		private record Key(String dimension, ChunkPos position) {
		}

		private final SubServerOwnership ownership;
		private final SubServerOffers offers;
		private final Authority authority;
		private final SubServerChunkVersions versions;
		private final int capacity;
		private final ArrayDeque<SnapshotPackets.Snapshot> waiting = new ArrayDeque<>();
		/** Installs that wrote their chunk and are waiting for the engine to publish the light they queued. */
		private final Map<Key, Held> pending = new LinkedHashMap<>();
		/**
		 * Snapshots whose chunk could not be read at the tail they were offered at. Nothing was written for them, so
		 * they are offered again rather than dropped, and the count is what stops a column the engine never publishes
		 * from cycling forever.
		 */
		private final Map<Key, Integer> deferrals = new HashMap<>();
		/**
		 * Deferred snapshots that are waiting for a slot to try again in. They are not in {@link #waiting} and do not
		 * count against {@link #capacity}: a chunk that cannot be read yet must not take room from the unit the client is
		 * still trying to send, because that is the snapshot the whole chain is waiting on (run 53055053711: 184
		 * `the intake is full` refusals across the view square, and the unit's own chunk refused 19 times behind them).
		 */
		private final Map<Key, SnapshotPackets.Snapshot> parked = new LinkedHashMap<>();
		/**
		 * Told how many snapshots are waiting whenever an arrival is refused because the queue is full. A full queue is
		 * the one moment the client must hear about, and it happens on the link's reader thread, which is exactly when the
		 * tail that would otherwise report it is busy installing.
		 */
		private final java.util.function.IntConsumer roomSink;
		/**
		 * Told with the snapshot and the reason when this intake drops one a re-send could still deliver. The real
		 * server's own re-send waits twenty ticks and cannot tell a refusal from an install, so a report here is what
		 * lets it send the chunk again on demand instead of on a timer - and what keeps it from re-sending a chunk a
		 * destination already holds. Null when the caller keeps no such book.
		 */
		private final java.util.function.BiConsumer<SnapshotPackets.Snapshot, String> refusalSink;
		/**
		 * How many tails a pending install may wait for the engine to publish its light. One verification runs per
		 * tail, so this is also the number of ticks: a worker that never publishes must not hold a chunk forever.
		 */
		static final int MAX_VERIFY_ATTEMPTS = 100;

		/** One pending install and how many tails it has been waiting. */
		private record Held(Object state, int attempts) {
		}

		/**
		 * The boundary a pending install wrote for this chunk, or empty when nothing is waiting there.
		 *
		 * <p>An install that has written its chunk and not yet had its verdict has no install anchor: the anchor is
		 * recorded when the verification passes. Its boundary is still the boundary this child wrote there, so a copy held
		 * in that chunk is older than any snapshot newer than this one, and the comparison that decides a held copy can use
		 * it instead of refusing for want of an anchor.
		 */
		public Optional<SnapshotEntityRestore.Boundary> writtenBoundary(Identifier dimension, ChunkPos position) {
			if (dimension == null || position == null) return Optional.empty();
			var held = pending.get(new Key(dimension.toString(), position));
			if (held == null || !(held.state() instanceof Pending written)) return Optional.empty();
			var snapshot = written.snapshot();
			return Optional.of(new SnapshotEntityRestore.Boundary(snapshot.completedTick(), snapshot.version()));
		}

		public Intake(SubServerOwnership ownership, SubServerOffers offers, SubServerChunkVersions versions,
				int capacity) {
			this(ownership, offers, versions, capacity, null);
		}

		public Intake(SubServerOwnership ownership, SubServerOffers offers, SubServerChunkVersions versions,
				int capacity, java.util.function.IntConsumer roomSink) {
			this(ownership, offers, versions, capacity, roomSink, null);
		}

		public Intake(SubServerOwnership ownership, SubServerOffers offers, SubServerChunkVersions versions,
				int capacity, java.util.function.IntConsumer roomSink,
				java.util.function.BiConsumer<SnapshotPackets.Snapshot, String> refusalSink) {
			this.ownership = Objects.requireNonNull(ownership, "ownership");
			this.offers = Objects.requireNonNull(offers, "offers");
			this.authority = ownedOrOffered(ownership, offers);
			this.versions = Objects.requireNonNull(versions, "versions");
			if (capacity < 1) throw new IllegalArgumentException("an intake needs room for one snapshot");
			this.capacity = capacity;
			this.roomSink = roomSink;
			this.refusalSink = refusalSink;
		}

		/**
		 * Report one dropped snapshot the real server can act on. Only the refusals a fresh snapshot can answer are
		 * reported: the intake being full and a chunk that could not be read yet. "A newer boundary is installed" and
		 * "another session" are answers a re-send cannot change, and reporting them would ask the server to capture a
		 * chunk it must not send again.
		 */
		private void reportRefused(SnapshotPackets.Snapshot snapshot, String reason) {
			var sink = refusalSink;
			if (sink != null) sink.accept(snapshot, reason);
		}

		/** Whether this session is offered the snapshot's chunk, which is what makes it part of a unit being prepared. */
		private boolean offered(UUID session, SnapshotPackets.Snapshot snapshot) {
			return offers.offeredGeneration(session, new ChunkPos(snapshot.x(), snapshot.z())).isPresent();
		}

		/**
		 * Drop the oldest queued snapshot that belongs to no offer, to make room for one that does. A view snapshot
		 * dropped here is one the client can send again; the unit's snapshot it made room for is the one the attempt
		 * cannot proceed without.
		 */
		private boolean makeRoomFor(UUID session) {
			for (var iterator = waiting.iterator(); iterator.hasNext();) {
				var queued = iterator.next();
				if (offered(session, queued)) continue;
				iterator.remove();
				deferrals.remove(new Key(queued.dimension().toString(),
					new ChunkPos(queued.x(), queued.z())));
				CoWorldLog.debug("[subserver] snapshot dropped chunk={} reason={}",
					queued.x() + "," + queued.z(), "a unit being prepared needed the room");
				return true;
			}
			return false;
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
				CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}",
					snapshot.x() + "," + snapshot.z(), "another session");
				return false;
			}
			for (var queued : waiting) {
				if (sameBoundary(queued, snapshot)) return false;
			}
			if (installed(snapshot)) return false;
			// A newer snapshot supersedes what this chunk already holds: a queued older one leaves the queue, and a
			// pending install is dropped only for a snapshot that is strictly newer, because the older one's
			// verification would judge state it no longer holds. A snapshot that arrives after a newer one leaves both
			// alone and is refused where every install passes, so a late snapshot cannot undo a newer write.
			var key = new Key(snapshot.dimension().toString(), new ChunkPos(snapshot.x(), snapshot.z()));
			synchronized (this) {
				// The queue decides first: a snapshot that replaces an older one for its own chunk fits without room,
				// and one that does not is refused before anything this chunk holds is dropped for it.
				boolean replacing = waiting.removeIf(queued -> sameChunk(queued, snapshot) && olderThan(queued, snapshot));
				if (replacing) deferrals.remove(key);
				if (waiting.size() >= capacity) {
					// A unit being prepared must not lose its turn to the view chunks queued ahead of it: the whole
					// chain waits on that unit's snapshot, and refusing it costs the attempt its preparation. It takes
					// the place of the oldest queued snapshot no offer covers; an intake full of offered chunks still
					// refuses, because the unit's own snapshots are what the room is for.
					if (!offered(session.get(), snapshot) || !makeRoomFor(session.get())) {
						// What the queue is full of is the whole of what this refusal can say, and it decides what the
						// refusal means: a queue of offered chunks is a unit waiting for room behind other units, a queue
						// of view chunks with none offered is a unit that lost the race to them, and a large pending count
						// is installs waiting on light that has not published. Counts only, because the cause is per entry
						// and this line has to stay one line.
						//
						// A view chunk refused for room is not a refusal of the unit being prepared - the room is being
						// kept for that unit - and it is logged as the skip it is. Read as a refusal, it ends a wait that
						// is watching for the reason a commit never arrives: the client's forwarded-action test stopped on
						// this line two seconds before the child answered ready for the same unit (run 53339990087).
						if (offered(session.get(), snapshot)) {
							CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={} waiting={} pending={} queue={}",
								snapshot.x() + "," + snapshot.z(), "the intake is full", waiting.size(), pending.size(),
								queueShape(session.get()));
						} else {
							CoWorldLog.debug("[subserver] snapshot skipped chunk={} reason={} waiting={} pending={} queue={}",
								snapshot.x() + "," + snapshot.z(),
								"the intake is full and every snapshot it holds is an offered one",
								waiting.size(), pending.size(), queueShape(session.get()));
						}
						var room = roomSink;
						if (room != null) room.accept(waiting.size());
						reportRefused(snapshot, "the intake is full");
						return false;
					}
				}
				var held = pending.get(key);
				var heldSnapshot = held == null ? null : snapshotOf(held.state());
				if (heldSnapshot == null || newerThan(heldSnapshot, snapshot)) pending.remove(key);
				// A parked snapshot for this chunk is superseded the same way a queued one is: a newer snapshot takes its
				// place, and leaving both would install the older one after the newer one was refused.
				var parkedHere = parked.get(key);
				if (parkedHere != null && newerThan(parkedHere, snapshot)) parked.remove(key);
				waiting.addLast(snapshot);
				return true;
			}
		}

		/** How many snapshots are waiting for the next tail. */
		public synchronized int waiting() {
			return waiting.size();
		}

		/**
		 * What the queue is made of, as counts per chunk: how many entries are a unit's own snapshot, how many are view
		 * snapshots, and how many distinct chunks they cover. A refusal that says "full" is only actionable with the
		 * shape of what filled it.
		 */
		private synchronized String queueShape(UUID session) {
			int offered = 0;
			var chunks = new java.util.HashSet<ChunkPos>();
			for (var queued : waiting) {
				chunks.add(new ChunkPos(queued.x(), queued.z()));
				if (session != null && offered(session, queued)) offered++;
			}
			return "offered=" + offered + ",view=" + (waiting.size() - offered) + ",chunks=" + chunks.size();
		}

		/**
		 * Every waiting snapshot, in arrival order, installed at this paused tail on the server thread. A refused
		 * install changes nothing and does not stop the snapshots behind it, because each one is its own attempt.
		 */
		public List<Attempt> drainAtTickTail(Installer installer) {
			Objects.requireNonNull(installer, "installer");
			var taken = new ArrayList<SnapshotPackets.Snapshot>();
			var abandoned = new ArrayList<SnapshotPackets.Snapshot>();
			synchronized (this) {
				requeueParked(abandoned);
				taken.addAll(waiting);
				waiting.clear();
			}
			for (var snapshot : abandoned) {
				ResidentChunkGeneralInstall.forgetLightRequeues(snapshot.dimension().toString(),
					new ChunkPos(snapshot.x(), snapshot.z()));
				CoWorldLog.warn("[subserver] snapshot abandoned after {} tails without a readable chunk={}",
					MAX_VERIFY_ATTEMPTS, snapshot.x() + "," + snapshot.z());
			}
			var attempts = new ArrayList<Attempt>(taken.size());
			for (var snapshot : taken) {
				attempts.add(installOne(snapshot, installer));
			}
			return attempts;
		}

		/**
		 * Gives parked snapshots the slots that are free at this tail. One that still finds no room counts a tail, and a
		 * parked snapshot that spends the whole deferral budget without ever getting a slot is abandoned with the same
		 * warning a deferred install gets: nothing may wait for room forever.
		 */
		private void requeueParked(List<SnapshotPackets.Snapshot> abandoned) {
			var resumed = new ArrayList<SnapshotPackets.Snapshot>();
			for (var iterator = parked.entrySet().iterator(); iterator.hasNext();) {
				var entry = iterator.next();
				if (waiting.size() + resumed.size() < capacity) {
					iterator.remove();
					resumed.add(entry.getValue());
					continue;
				}
				int waited = deferrals.merge(entry.getKey(), 1, Integer::sum);
				if (waited <= MAX_VERIFY_ATTEMPTS) continue;
				iterator.remove();
				deferrals.remove(entry.getKey());
				abandoned.add(entry.getValue());
			}
			// Ahead of what arrived while it was parked, which is where a deferred snapshot used to go when it was put
			// back at the front of the queue: the chunk it could not read is the one the chain has been waiting for the
			// longest, and a newer snapshot for the same chunk still wins where every install passes.
			for (int index = resumed.size() - 1; index >= 0; index--) {
				waiting.addFirst(resumed.get(index));
			}
		}

		/**
		 * The seam's answer for one attempt, with a throw turned into a failed outcome instead of an exception that
		 * ends the tail: the chunk is released to the real server with the rest of the cycle, and the snapshots
		 * behind it still install.
		 */
		static Result installWith(Installer installer, SnapshotPackets.Snapshot snapshot, ChunkCatchUpSession catchUp) {
			try {
				return installer.install(snapshot, catchUp);
			} catch (RuntimeException failure) {
				CoWorldLog.debug("[subserver] snapshot install threw chunk={} reason={}",
					snapshot.x() + "," + snapshot.z(), failure.getMessage());
				return new Result(Outcome.FAILED, null);
			}
		}

		private Attempt installOne(SnapshotPackets.Snapshot snapshot, Installer installer) {
			var session = ownership.session();
			if (session.isEmpty() || !session.get().equals(snapshot.sessionId())) {
				// A snapshot from a session this child no longer serves takes its deferral count with it: the count is
				// only ever meant for a snapshot that is still in play.
				synchronized (this) {
					deferrals.remove(new Key(snapshot.dimension().toString(),
						new ChunkPos(snapshot.x(), snapshot.z())));
				}
				CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}",
					snapshot.x() + "," + snapshot.z(), "another session");
				return new Attempt(snapshot, null, Outcome.REFUSED_MALFORMED);
			}
			var position = new ChunkPos(snapshot.x(), snapshot.z());
			if (!authority.authorizes(snapshot.dimension(), position, snapshot.generation())) {
				// What this child holds instead, in all three numbers: the generation it owns the chunk at, the one its
				// active offer records, and the one the snapshot names. A mismatch between the last two is a different
				// fault from a chunk no offer ever covered, and the log has to tell them apart.
				var held = authority.held(snapshot.dimension(), position);
				var offered = offers.offeredGeneration(ownership.session().orElse(null), position);
				if (held == Long.MIN_VALUE && offered.isEmpty()) {
					// The plan carries the client's view square as well as the unit, and a chunk this child neither owns
					// nor was offered is not a refusal: nothing was expected of it. Logged apart from a refusal so a
					// reader, and the chain that stops on a refused snapshot of the unit, is not stopped by a chunk that
					// was never this child's.
					CoWorldLog.debug("[subserver] snapshot ignored chunk={} reason={}",
						snapshot.x() + "," + snapshot.z(), "not offered to this child");
					return new Attempt(snapshot, null, Outcome.REFUSED_NOT_OWNED);
				}
				CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={} snapshot_generation={}"
						+ " owned_generation={} offered_generation={}",
					snapshot.x() + "," + snapshot.z(), "not authorized at this generation", snapshot.generation(),
					held == Long.MIN_VALUE ? "none" : Long.toString(held),
					offered.isPresent() ? Long.toString(offered.getAsLong()) : "none");
				return new Attempt(snapshot, null, Outcome.REFUSED_NOT_OWNED);
			}
			if (superseded(snapshot, position)) {
				// The queue can hold a snapshot that was already taken by an earlier drain when a newer one arrived, so
				// accept() cannot always drop it: the check is here, where every install passes, and against the
				// boundary the chunk already continues from rather than against what the queue happened to hold.
				synchronized (this) {
					deferrals.remove(new Key(snapshot.dimension().toString(), position));
				}
				CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}",
					snapshot.x() + "," + snapshot.z(), "a newer boundary is installed");
				return new Attempt(snapshot, null, Outcome.REFUSED_SUPERSEDED);
			}
			var catchUp = new ChunkCatchUpSession(UUID.randomUUID());
			Result result = installWith(installer, snapshot, catchUp);
			var key = new Key(snapshot.dimension().toString(), position);
			if (result != null && result.deferredBeforeReading()) {
				// The chunk could not be read at this tail, so nothing was written and nothing compared: the snapshot is
				// parked instead of refused, and it tries again at a later tail. It does not go back into the queue: a
				// chunk that cannot be read yet would then hold a slot the client needs for the unit it is still sending,
				// which is the snapshot the whole chain is waiting on (run 53055053711: 184 `the intake is full` refusals
				// across the view square). Bounded like the verification wait, so a column the engine never publishes is
				// abandoned with a warning rather than cycling forever.
				int deferred;
				synchronized (this) {
					deferred = deferrals.merge(key, 1, Integer::sum);
					if (deferred <= MAX_VERIFY_ATTEMPTS) parked.put(key, snapshot);
					else deferrals.remove(key);
				}
				if (deferred > MAX_VERIFY_ATTEMPTS) {
					ResidentChunkGeneralInstall.forgetLightRequeues(snapshot.dimension().toString(), position);
					CoWorldLog.warn("[subserver] snapshot abandoned after {} tails without a readable chunk={}",
						deferred - 1, snapshot.x() + "," + snapshot.z());
					// A chunk this child could never read is one a fresh snapshot can still deliver: the snapshot it
					// dropped was the server's, and asking for another is the only way the unit moves.
					reportRefused(snapshot, "the chunk could not be read");
					return new Attempt(snapshot, null, Outcome.REFUSED_UNVERIFIED);
				}
				CoWorldLog.debug("[subserver] snapshot deferred chunk={} tick={}",
					snapshot.x() + "," + snapshot.z(), snapshot.completedTick());
				return new Attempt(snapshot, null, Outcome.PENDING_VERIFICATION);
			}
			if (result != null && result.awaitsVerification()) {
				synchronized (this) {
					deferrals.remove(key);
					pending.put(key, new Held(result.pending(), 0));
				}
				CoWorldLog.debug("[subserver] snapshot pending verification chunk={} tick={}",
					snapshot.x() + "," + snapshot.z(), snapshot.completedTick());
				return new Attempt(snapshot, null, Outcome.PENDING_VERIFICATION);
			}
			if (result == null || !result.installed()) {
				var outcome = result == null ? Outcome.REFUSED_MALFORMED : result.outcome();
				synchronized (this) {
					deferrals.remove(key);
				}
				CoWorldLog.debug("[subserver] snapshot refused chunk={} reason={}",
					snapshot.x() + "," + snapshot.z(), result == null ? "no answer" : outcome);
				return new Attempt(snapshot, null, outcome);
			}
			var anchor = result.anchor();
			synchronized (this) {
				deferrals.remove(key);
			}
			if (!versions.anchor(snapshot.dimension(), position, anchor.completedTick(), anchor.version())) {
				// An anchor that does not move the chunk forward is refused, and a chunk whose boundary cannot move is a
				// chunk every stop reply for it will refuse: say so rather than freezing the number in silence.
				CoWorldLog.warn("[subserver] snapshot anchor refused chunk={} tick={} version={}",
					snapshot.x() + "," + snapshot.z(), anchor.completedTick(), anchor.version());
			}
			CoWorldLog.debug("[subserver] snapshot installed chunk={} tick={} version={} generation={}",
				snapshot.x() + "," + snapshot.z(), anchor.completedTick(), anchor.version(), anchor.generation());
			return new Attempt(snapshot, new Installed(snapshot, anchor), null);
		}

		/**
		 * Every deferred install, verified at this paused tail. A chunk whose light the engine has not published stays
		 * pending; one that verifies is anchored and becomes an install; one that refuses is dropped. A pending chunk
		 * whose session has changed is dropped without touching it, because this child no longer owns it.
		 */
		public List<Attempt> verifyAtTickTail(Verifier verifier) {
			Objects.requireNonNull(verifier, "verifier");
			List<Map.Entry<Key, Held>> taken;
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
					ResidentChunkGeneralInstall.forgetLightRequeues(snapshot.dimension().toString(),
						entry.getKey().position());
					CoWorldLog.warn("[subserver] chunk abandoned after {} tails without a published light chunk={}",
						held.attempts(), entry.getKey().position().x() + "," + entry.getKey().position().z());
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
						entry.getKey().position().x() + "," + entry.getKey().position().z(), outcome);
					settled.add(new Attempt(snapshot, null, outcome));
					continue;
				}
				var anchor = result.anchor();
				if (!versions.anchor(snapshot.dimension(), entry.getKey().position(), anchor.completedTick(),
						anchor.version())) {
					CoWorldLog.warn("[subserver] snapshot anchor refused chunk={} tick={} version={}",
						entry.getKey().position().x() + "," + entry.getKey().position().z(), anchor.completedTick(),
						anchor.version());
				}
				CoWorldLog.debug("[subserver] snapshot verified chunk={} tick={} version={}",
					entry.getKey().position().x() + "," + entry.getKey().position().z(), anchor.completedTick(),
					anchor.version());
				// A deferred install that verifies is an install: it is anchored above and the attempt carries the
				// Installed the direct path carries, so it says so in the same words. Without this a chunk installed
				// through the deferral left no line a reader - or a chain waiting for the unit's install - could see,
				// and a run that installed every snapshot looked like a run that installed none.
				CoWorldLog.debug("[subserver] snapshot installed chunk={} tick={} version={} generation={}",
					entry.getKey().position().x() + "," + entry.getKey().position().z(), anchor.completedTick(),
					anchor.version(), anchor.generation());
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
			ResidentChunkGeneralInstall.forgetLightRequeues(dimension, position);
			deferrals.remove(new Key(dimension, position));
			return pending.remove(new Key(dimension, position)) != null;
		}

		/** Drop every deferred install, for a session that stopped or a commit that supersedes them. */
		public synchronized int dropAllPending() {
			int dropped = pending.size();
			pending.clear();
			deferrals.clear();
			ResidentChunkGeneralInstall.forgetAllLightRequeues();
			return dropped;
		}

		/** The snapshot a pending state came from, or null when it is not one this intake stored. */
		private static SnapshotPackets.Snapshot snapshotOf(Object state) {
			return state instanceof Pending pendingState ? pendingState.snapshot() : null;
		}

		/** A snapshot this child already installed: same chunk, generation, boundary and version. */
		private boolean installed(SnapshotPackets.Snapshot snapshot) {
			var position = new ChunkPos(snapshot.x(), snapshot.z());
			var boundary = versions.boundary(snapshot.dimension(), position);
			return boundary.isPresent() && boundary.get().completedTick() == snapshot.completedTick()
				&& boundary.get().version() == snapshot.version()
				&& ownership.generationOf(snapshot.dimension(), position).orElse(Long.MIN_VALUE)
					== snapshot.generation();
		}

		/**
		 * Whether this chunk already continues from a boundary newer than the snapshot's: anchored, or written and
		 * waiting for its verification. Ownership is not asked, because an install made under an offer is not owned
		 * until the commit, and a pending install is not anchored yet, so the intake's own record of what it saw
		 * installed is the only thing that knows how new this chunk is.
		 */
		private boolean superseded(SnapshotPackets.Snapshot snapshot, ChunkPos position) {
			var newest = newestKnown(snapshot, position);
			if (newest == null) return false;
			if (snapshot.completedTick() != newest.completedTick()) {
				return snapshot.completedTick() < newest.completedTick();
			}
			return snapshot.version() < newest.version();
		}

		/** The newest boundary this chunk is known to continue from here, or null when nothing knows one. */
		private SubServerChunkVersions.Boundary newestKnown(SnapshotPackets.Snapshot snapshot, ChunkPos position) {
			synchronized (this) {
				var newest = versions.boundary(snapshot.dimension(), position).orElse(null);
				var held = pending.get(new Key(snapshot.dimension().toString(), position));
				var heldSnapshot = held == null ? null : snapshotOf(held.state());
				if (heldSnapshot == null) return newest;
				var candidate = new SubServerChunkVersions.Boundary(heldSnapshot.completedTick(),
					heldSnapshot.version());
				if (newest == null) return candidate;
				if (candidate.completedTick() != newest.completedTick()) {
					return candidate.completedTick() > newest.completedTick() ? candidate : newest;
				}
				return candidate.version() > newest.version() ? candidate : newest;
			}
		}

		/** Whether two snapshots are for the same chunk, whatever their boundary. */
		private static boolean sameChunk(SnapshotPackets.Snapshot first, SnapshotPackets.Snapshot second) {
			return first.x() == second.x() && first.z() == second.z()
				&& first.dimension().equals(second.dimension());
		}

		/** Whether the second snapshot is strictly newer than the first for the same chunk. */
		private static boolean newerThan(SnapshotPackets.Snapshot first, SnapshotPackets.Snapshot second) {
			if (first.completedTick() != second.completedTick()) return second.completedTick() > first.completedTick();
			return second.version() > first.version();
		}

		/** Whether the first snapshot is older than the second for the same chunk. */
		private static boolean olderThan(SnapshotPackets.Snapshot first, SnapshotPackets.Snapshot second) {
			if (first.completedTick() != second.completedTick()) return first.completedTick() < second.completedTick();
			return first.version() < second.version();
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
