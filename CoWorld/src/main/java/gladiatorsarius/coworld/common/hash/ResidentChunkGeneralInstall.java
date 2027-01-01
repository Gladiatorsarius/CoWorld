package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Installs a snapshot into a paused, resident chunk that does not already match it.
 *
 * <p>{@link ResidentChunkSnapshotInstall} proves that a destination continues a source exactly, and can only accept a
 * chunk that already agrees everywhere but one block slot. A destination that was never that source agrees nowhere, so
 * this is the general step: terrain, block entities, heightmaps and chunk metadata, scheduled block and fluid ticks,
 * the boundary block events, and light all come from the snapshot, in the order their dependencies run.
 *
 * <p>Order matters and is the reason this class exists rather than the caller calling each piece: light is computed
 * from terrain, heightmaps are derived from terrain, and the scheduled queues are indexed against the sections they
 * point into. The steps run terrain, metadata, scheduled queues, boundary block events, light, entities, and only
 * then the verification, which recaptures the chunk and requires it to equal the snapshot byte for byte. The entities
 * go last because replacing them is the only step that reaches outside the chunk's own storage and into the level's
 * entity manager.
 *
 * <p>Fail closed, and honestly: every step stages and checks what it needs before it writes, so a refusal before the
 * first write leaves the destination exactly as it was. A failure after a write has already changed the chunk, so the
 * caller must treat {@link Outcome#FAILED}, {@link Outcome#REFUSED_VERIFICATION} and
 * {@link Outcome#REFUSED_IDENTITY_UNREACHABLE} as "this chunk's state is no longer trustworthy": stop ticking it and
 * let the real server reclaim it, rather than resuming a chunk that is neither the old state nor the snapshot's. The
 * third is retryable rather than terminal for the unit, but the chunk itself has already had its members removed, so
 * it is not a state to tick either.
 *
 * <p>Server thread only, at a paused tail. Nothing here decides ownership, publishes a result, or acknowledges a cycle.
 */
public final class ResidentChunkGeneralInstall {
	/** What one general install did. Only {@link #INSTALLED} means the chunk now holds the snapshot. */
	public enum Outcome {
		INSTALLED,
		/** Everything is written and the light is queued; the engine publishes it on its own thread, so the
		 * verification has to happen at a later paused tail. */
		PENDING_VERIFICATION,
		/** The snapshot's terrain could not be staged or written; nothing was written. */
		REFUSED_TERRAIN,
		/** Heightmaps or chunk metadata could not be restored; terrain was already written. */
		REFUSED_METADATA,
		/** The scheduled queues could not be replaced; terrain and metadata were already written. */
		REFUSED_SCHEDULED,
		/** The boundary block-event queue could not be replaced; terrain, metadata and schedules were already written. */
		REFUSED_BLOCK_EVENTS,
		/** The light layers could not be queued; the chunk's state is already partly the snapshot's. */
		REFUSED_LIGHT,
		/** The entity set could not be replaced; the chunk's state is already partly the snapshot's. */
		REFUSED_ENTITIES,
		/**
		 * A member's identity is known to the level and its own lookup cannot find the copy, so the snapshot's copy was
		 * refused instead of being added beside it. Nothing was duplicated; a later attempt can relocate the copy.
		 */
		REFUSED_IDENTITY_UNREACHABLE,
		/** The recapture does not equal the snapshot: the chunk is neither its old state nor the snapshot's. */
		REFUSED_VERIFICATION,
		/**
		 * The adapter has no mapping for this chunk's own state, so the capture that the install and its verification
		 * both need cannot be read. Unlike {@link #FAILED} this is not a throw of unknown kind: the same state is
		 * unreadable at every later attempt, which is why a destination may end the attempt on it.
		 */
		REFUSED_UNREADABLE_STATE,
		/** A step threw; the same warning as a refusal after a write applies. */
		FAILED
	}

	/**
	 * How many times one column's deferred verification has re-queued the snapshot's light. An entry lives from the
	 * first differing publication to the verdict that ends it; the intake forgets it when the install it belongs to
	 * ends without one, so an abandoned chunk does not leave a count behind for a later install to inherit.
	 */
	private static final LightRequeueBudget lightRequeues = new LightRequeueBudget();

	/** Forgets this column's re-queue count: the install it belonged to ended. */
	private static void forgetColumn(ServerLevel level, ChunkPos position) {
		lightRequeues.forget(level.dimension().identifier().toString(), position.x(), position.z());
	}

	/**
	 * Forget a column's re-queue count: the deferred verification it belonged to ended without a verdict, so a later
	 * install into the same column starts from zero rather than inheriting this one's re-queues.
	 */
	public static void forgetLightRequeues(String dimension, ChunkPos position) {
		lightRequeues.forget(dimension, position.x(), position.z());
	}

	/** Forget every re-queue count, for a session that stopped or a commit that supersedes its installs. */
	public static void forgetAllLightRequeues() {
		lightRequeues.forgetAll();
	}

	private ResidentChunkGeneralInstall() {
	}

	/**
	 * Installs this snapshot into the chunk and verifies the result.
	 *
	 * @param wanted the snapshot's canonical bytes, already corrected onto this level's clock
	 * @param entities the chunk's own entities, which the verification capture compares as part of the chunk
	 */
	public static Outcome installAtPausedTickTail(ServerLevel level, LevelChunk target, CompoundTag root, byte[] wanted,
			SnapshotEnvelopeBatch batch, CanonicalReader.Limits limits, List<? extends Entity> entities,
			RngCapture.Partitions partitions) {
		return installAtPausedTickTail(level, target, root, wanted, batch, limits, entities, partitions,
			SnapshotEntityRestore.Anchors.NONE);
	}

	/**
	 * Installs this snapshot into the chunk and verifies the result.
	 *
	 * @param anchors the boundary this level installed each chunk at, so a member the level holds in another chunk is
	 *                compared with this snapshot instead of being refused as a duplicate on sight; a caller that does not
	 *                track them passes {@link SnapshotEntityRestore.Anchors#NONE} and keeps the refusal
	 * @param wanted the snapshot's canonical bytes, already corrected onto this level's clock
	 * @param entities the chunk's own entities, which the verification capture compares as part of the chunk
	 */
	public static Outcome installAtPausedTickTail(ServerLevel level, LevelChunk target, CompoundTag root, byte[] wanted,
			SnapshotEnvelopeBatch batch, CanonicalReader.Limits limits, List<? extends Entity> entities,
			RngCapture.Partitions partitions, SnapshotEntityRestore.Anchors anchors) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(root, "root");
		Objects.requireNonNull(wanted, "wanted");
		Objects.requireNonNull(batch, "batch");
		Objects.requireNonNull(limits, "limits");
		Objects.requireNonNull(entities, "entities");
		Objects.requireNonNull(partitions, "partitions");
		Objects.requireNonNull(anchors, "anchors");
		ChunkPos position = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getLevel() != level
			|| target.getClass() != LevelChunk.class
			|| level.getChunkSource().getChunkNow(position.x(), position.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused install boundary");
		}
		if (!batch.unit().dimension().equals(level.dimension().identifier())
			|| !batch.unit().chunks().equals(Set.of(position))) {
			throw new IllegalArgumentException("general install requires the exact singleton unit");
		}
		if (batch.blockRowsTick(position) != level.getGameTime()) {
			throw new IllegalArgumentException("general install tick mismatch");
		}
		// A new install into this column starts the deferred verification's re-queue count from zero: an earlier
		// attempt that ended without a verdict (a failure, or an abandoned pending chunk) must not spend this one's.
		forgetColumn(level, position);
		try {
			ResidentChunkTerrainInstall.replaceAtPausedTickTail(level, target, root, batch);
		} catch (RuntimeException terrain) {
			CoWorldLog.info("[install] section refused chunk={} section=terrain reason={}",
				position.x() + "," + position.z(), terrain);
			return Outcome.REFUSED_TERRAIN;
		}
		try {
			ResidentChunkMetadataRestore.replaceAtPausedTickTail(level, target, batch);
		} catch (RuntimeException metadata) {
			CoWorldLog.info("[install] section refused chunk={} section=metadata reason={}",
				position.x() + "," + position.z(), metadata);
			return Outcome.REFUSED_METADATA;
		}
		try {
			NativeScheduledQueueRestore.replaceAtPausedTickTail(level, target, batch);
		} catch (RuntimeException scheduled) {
			CoWorldLog.info("[install] section refused chunk={} section=scheduled reason={}",
				position.x() + "," + position.z(), scheduled);
			return Outcome.REFUSED_SCHEDULED;
		}
		try {
			// The boundary block events are the snapshot's own next-tick work, so they are replaced with the
			// scheduled queues and before the recapture that has to equal the snapshot byte for byte.
			BlockEventCapture.replaceAtPausedTickTail(level, target, batch);
		} catch (IllegalArgumentException refused) {
			// The snapshot's own rows were refused before anything was written, so this is a routine section refusal.
			CoWorldLog.info("[install] section refused chunk={} section=block-events reason={}",
				position.x() + "," + position.z(), refused);
			return Outcome.REFUSED_BLOCK_EVENTS;
		} catch (RuntimeException failure) {
			// Not the snapshot's own rows being refused, so what is known here is narrower: the replace threw somewhere
			// between the paused-tail checks and the rollback, and whether the queue ended up the snapshot's, the old
			// one, or something between the two is not something this catch can tell. Terrain, metadata and schedules
			// are already the snapshot's, so the chunk is neither its old state nor the snapshot's and has to stay
			// paused; the caller is told the block events are the part that is uncertain.
			CoWorldLog.warn("[install] section failed chunk={} section=block-events reason={}",
				position.x() + "," + position.z(), failure);
			return Outcome.REFUSED_BLOCK_EVENTS;
		}
		try {
			restoreLight(level, target, root);
		} catch (RuntimeException light) {
			CoWorldLog.info("[install] section refused chunk={} section=light reason={}",
				position.x() + "," + position.z(), light);
			return Outcome.REFUSED_LIGHT;
		}
		var created = List.<Entity>of();
		// The identities the entity replace took out of the level, for the refusal's own line: the comparison below runs
		// after the replace and cannot ask it what it removed.
		var leaving = new HashSet<java.util.UUID>();
		try {
			// The entities go last before verification: the destination's leave the level, the snapshot's arrive
			// vehicle first, and an entity the snapshot does not carry is gone rather than merged.
			var entityResult = SnapshotEntityRestore.replaceAtPausedTickTail(level, position, batch, entities, anchors,
				leaving);
			created = entityResult.installed();
			if (!entityResult.replaced()) {
				if (entityResult.outcome() == SnapshotEntityRestore.Outcome.REFUSED_IDENTITY_UNREACHABLE) {
					CoWorldLog.info("[install] identity unreachable chunk={} detail={}",
						position.x() + "," + position.z(), entityResult.detail());
					return Outcome.REFUSED_IDENTITY_UNREACHABLE;
				}
				CoWorldLog.info("[install] entities refused chunk={} reason={} detail={}",
					position.x() + "," + position.z(), entityResult.outcome(), entityResult.detail());
				return Outcome.REFUSED_ENTITIES;
			}
		} catch (RuntimeException refusal) {
			CoWorldLog.info("[install] section refused chunk={} section=entities reason={}",
				position.x() + "," + position.z(), refusal);
			return Outcome.REFUSED_ENTITIES;
		}
		// One recapture serves both checks below: nothing between them changes the chunk, and a capture is the most
		// expensive thing this install does, so a second one would only re-read the state the first one read.
		byte[] settled;
		try {
			// The entity set is the snapshot's now, and only now: entities mutate every tick (age, motion, counters),
			// so this is the one tick at which the rows can be compared with the snapshot's byte for byte. The later
			// verification takes them as proven here and compares everything else.
			// An entity the restore discarded is no longer part of the chunk, even when the entity manager has not
			// processed the removal yet: a chunk at this level need not tick entities, and the removal it would do
			// there is exactly the step that has not run. Counting such an entity would refuse a correct install for
			// the destination's own entity that the install has already taken out.
			// A player is not part of a chunk's entity set - the capture side skips `Player` rows and no snapshot carries
			// one - so the comparison must not count the destination's own player standing in the chunk. Counting it made
			// every install of a chunk a player stood in refuse as `REFUSED_ENTITIES`, which is what a client's child does
			// when the player walks over the chunk being installed.
			var live = new ArrayList<Entity>(level.getEntities(
				net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class),
				entity -> !entity.isRemoved() && entity.chunkPosition().equals(position)
					&& !(entity instanceof net.minecraft.world.entity.player.Player)));
			// The restore's own entities are part of the chunk from the moment it created them, whether or not the
			// entity manager has taken them in yet: an addition made at a paused tail is processed on a later tick,
			// and this comparison runs in the same one. Without them a correct install reads as an empty chunk.
			for (var added : created) {
				boolean known = added.isRemoved();
				for (var present : live) known |= present.getUUID().equals(added.getUUID());
				if (!known) live.add(added);
			}
			// Without the light section: the published-light read is the one part of a capture that can meet the
			// engine's publication gate, and this comparison does not need it - matchesAsInstalled skips the light and
			// the flag, and the deferred verification owns them.
			settled = ChunkSnapshotCapture.captureAtTickTailWithoutPublishedLight(level, target, level.getGameTime(),
				live, partitions);
			var expectedEntities = root.getList("entities").orElseThrow();
			var capturedEntities = CanonicalReader.decodeRoot(settled, limits).getList("entities").orElseThrow();
			if (!expectedEntities.equals(capturedEntities)) {
				CoWorldLog.info("[install] entities refused chunk={} detail={}", position.x() + "," + position.z(),
					differingEntity(expectedEntities, capturedEntities));
				// A captured set larger than the snapshot's is one of two things, and the refusal cannot say which: the
				// entities the restore's scan never saw (so they were never in its leaving set), or entities it discarded
				// whose discard has not reached the chunk's own set. Each live entity says which, by whether this install
				// created it, whether it is marked removed, and whether the level's own lookup still finds it. Run
				// 53036013314 refused twelve against two and left the reader guessing.
				var installedIds = new HashSet<java.util.UUID>();
				for (var entity : created) installedIds.add(entity.getUUID());
				for (var entity : live) {
					// `age` is the entity's own tick count: a member this install created and that has ticked since is
					// the state a lazily materialized attribute shows up in, and the refusal cannot say how long the
					// difference had to appear.
					// `at` and `leaving` are what tell the two supersets apart: a copy the restore took out and the level
					// still reports is a removal that has not reached the chunk's own set, while one the removal step
					// never had was never part of what this install replaced - and `at` says whether it is standing
					// where the comparison looked for it.
					CoWorldLog.info("[install] entity at the refusal chunk={} uuid={} type={} from_install={}"
						+ " removed={} findable={} age={} at={} leaving={}", position.x() + "," + position.z(),
						entity.getUUID(), String.valueOf(entity.getType()), installedIds.contains(entity.getUUID()),
						entity.isRemoved(), level.getEntity(entity.getUUID()) != null, entity.tickCount,
						entity.chunkPosition().x() + "," + entity.chunkPosition().z(),
						leaving.contains(entity.getUUID()));
				}
				return Outcome.REFUSED_ENTITIES;
			}
		} catch (AdapterStateUnmapped unmapped) {
			// A state the adapter has no mapping for is not an entity refusal: the same state is unreadable at every
			// later attempt, so the destination is told the cause it can end the attempt on.
			CoWorldLog.info("[install] state unreadable chunk={} reason={}", position.x() + "," + position.z(), unmapped);
			return Outcome.REFUSED_UNREADABLE_STATE;
		} catch (RuntimeException failure) {
			CoWorldLog.info("[install] entities refused chunk={} reason={}", position.x() + "," + position.z(), failure);
			return Outcome.REFUSED_ENTITIES;
		}
		try {
			// Everything the install owns except light is compared here, at the one tail where the chunk is exactly
			// the snapshot's. A later tail cannot: the chunk ticks in between, a restored scheduled tick or a random
			// tick may legitimately change a block and its heightmap, and the verdict would then blame the install
			// for the chunk's own next tick. Light is the exception, because the engine publishes it later.
			if (!matchesAsInstalled(wanted, settled, ExtraCapture.currentSubTickCount(level), limits)) {
				CoWorldLog.info("[install] recapture differs chunk={} fields={} sub_tick expected={} captured={}",
					position.x() + "," + position.z(),
					differingFields(settled, withEntities(withSubTickCount(wanted,
						ExtraCapture.currentSubTickCount(level), limits), settled, limits), DEFERRED_LIGHT, limits),
					ExtraCapture.currentSubTickCount(level), subTickCountOf(settled, limits));
				return Outcome.REFUSED_VERIFICATION;
			}
		} catch (RuntimeException failure) {
			// The comparison threw rather than answering: a failure with no field to name, and no log of it either
			// would leave the caller with an outcome and nothing to look at.
			CoWorldLog.warn("[install] comparison failed chunk={} reason={} at={}",
				position.x() + "," + position.z(), failure, frame(failure));
			return Outcome.FAILED;
		}
		// The light the install queued is published by the engine on its own worker thread, so nothing here can
		// recapture it yet: the caller verifies at a later paused tail.
		return Outcome.PENDING_VERIFICATION;
	}

	/**
	 * The verification the install defers: the engine has published the queued light by now, so the chunk's light
	 * flag is restored from the snapshot and the chunk is recaptured and compared with it byte for byte.
	 *
	 * @return {@link Outcome#PENDING_VERIFICATION} while the engine has not published the light yet, then
	 * {@link Outcome#INSTALLED}, {@link Outcome#REFUSED_LIGHT} or {@link Outcome#REFUSED_VERIFICATION}
	 */
	public static Outcome verifyAtPausedTickTail(ServerLevel level, LevelChunk target, CompoundTag root, byte[] wanted,
			SnapshotEnvelopeBatch batch, CanonicalReader.Limits limits, List<? extends Entity> entities,
			RngCapture.Partitions partitions) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(wanted, "wanted");
		Objects.requireNonNull(batch, "batch");
		Objects.requireNonNull(limits, "limits");
		Objects.requireNonNull(entities, "entities");
		Objects.requireNonNull(partitions, "partitions");
		ChunkPos position = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getLevel() != level
			|| level.getChunkSource().getChunkNow(position.x(), position.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused verify boundary");
		}
		ListTag lightRows;
		ResidentChunkLightBoundary.Publication publication;
		List<ChunkLightRestore.Layer> lightLayers;
		try {
			// The snapshot's own rows, staged against this engine: a row the engine will not accept throws here, and
			// this is the one read in the method that a caller cannot survive as an escape into its tick. The staged
			// layers come back with the verdict, so the account below does not stage the same rows again.
			lightRows = root.getCompound("extra").orElseThrow().getList("light").orElseThrow();
			var reading = ResidentChunkLightBoundary.reading(level.getLightEngine(), position, lightRows);
			publication = reading.publication();
			lightLayers = reading.layers();
		} catch (RuntimeException failure) {
			CoWorldLog.warn("[install] verification failed chunk={} reason={} at={}",
				position.x() + "," + position.z(), failure, frame(failure));
			return Outcome.FAILED;
		}
		if (publication == ResidentChunkLightBoundary.Publication.QUEUED) {
			// The engine has not published the light this install queued yet. That is a wait, not a verdict - unless
			// the engine has nothing it could publish, which the first read of this chunk says in one line.
			describeQueuedLight(level, position, lightLayers, true);
			return Outcome.PENDING_VERIFICATION;
		}
		if (publication == ResidentChunkLightBoundary.Publication.BYTES_DIFFER) {
			return requeueLight(level, target, root);
		}
		if (publication != ResidentChunkLightBoundary.Publication.PUBLISHED) {
			// The engine neither queued nor published a layer the snapshot carries: it was dropped rather than
			// published, and no later tail publishes it. The account is worth a debug line here, but it must not spend
			// the chunk's one normal-level line: a chunk can be refused and then found genuinely queued on a later
			// tail, and that later tail is the one a normal-level log needs to carry.
			describeQueuedLight(level, position, lightLayers, false);
			forgetColumn(level, position);
			// Which layer and section, which of the two absences, and the engine's own range: a MISSING verdict is
			// permanent, and the four fields are the difference between a bug a run can name and one it cannot.
			var engine = level.getLightEngine();
			CoWorldLog.info("[install] light refused chunk={} reason={} detail={} sections={}..{}",
				position.x() + "," + position.z(), publication,
				ResidentChunkLightBoundary.missingDetail(engine, position, lightLayers), engine.getMinLightSection(),
				engine.getMaxLightSection());
			return Outcome.REFUSED_LIGHT;
		}
		try {
			ResidentChunkLightBoundary.restoreFlagAtPausedTickTail(level, target, batch);
		} catch (ResidentChunkLightBoundary.PublicationMoved moved) {
			// The engine published between this tail's own read and the restore's, so a layer the snapshot carries is
			// queued again. That is a tail to read again, not light that is not the snapshot's.
			CoWorldLog.debug("[install] flag restore deferred chunk={} reason={}", position.x() + "," + position.z(),
				moved.getMessage());
			return Outcome.PENDING_VERIFICATION;
		} catch (RuntimeException light) {
			CoWorldLog.info("[install] section refused chunk={} section=light reason={}",
				position.x() + "," + position.z(), light);
			return Outcome.REFUSED_LIGHT;
		}
		try {
			// Only the light is still unsettled here. Blocks, metadata, scheduled queues, heightmaps and entities
			// were compared at the install tail, where the chunk was exactly the snapshot's; a tail later they may
			// have moved on because the chunk ticked, so comparing them again would refuse a correct install. The
			// light is compared over the sections the snapshot carries, through the same boundary the flag restore
			// uses: a section the snapshot has no row for is light the destination computed over the snapshot's own
			// terrain, not a copy of anything the snapshot owns.
			var published = ResidentChunkLightBoundary.publication(level, position, lightRows);
			if (published == ResidentChunkLightBoundary.Publication.PUBLISHED) {
				// The snapshot's light is published and the flag is the snapshot's: nothing is left to re-queue here.
				forgetColumn(level, position);
				return Outcome.INSTALLED;
			}
			if (published == ResidentChunkLightBoundary.Publication.QUEUED) {
				// The engine has not published what it queued yet: a tail to read again, not a verdict.
				return Outcome.PENDING_VERIFICATION;
			}
			if (published == ResidentChunkLightBoundary.Publication.BYTES_DIFFER) {
				// The publication moved under the flag restore, which is the state the first read answers by
				// publishing the snapshot's rows again. Answer it the same way and under the same bound, so a light
				// that keeps differing is refused with its reason rather than waiting out the caller's attempt count
				// and being dropped with no field list to name.
				return requeueLight(level, target, root);
			}
			byte[] expected = withSubTickCount(wanted, ExtraCapture.currentSubTickCount(level), limits);
			byte[] after = ChunkSnapshotCapture.captureAtTickTail(level, target, level.getGameTime(), entities,
				partitions);
			// The bytes differ and the caller has to drop the chunk, so say which part of the snapshot the recapture
			// disagrees with: without it a refusal is one opaque answer.
			CoWorldLog.info("[install] recapture differs chunk={} fields={} sub_tick expected={} captured={}",
				position.x() + "," + position.z(), differingFields(after, expected, limits),
				subTickCountOf(expected, limits), subTickCountOf(after, limits));
			return Outcome.REFUSED_VERIFICATION;
		} catch (PublishedLightGate.Busy busy) {
			// A read this tail could not take is not a verdict. The engine's worker holds the publication gate, or a
			// section this column queued is not published yet: the chunk stays pending and a later tail reads it. The
			// recapture below is the only read here that can meet the gate, and calling that a failure dropped a
			// correct install on a busy engine.
			CoWorldLog.debug("[install] verification deferred chunk={} reason={}",
				position.x() + "," + position.z(), busy.getMessage());
			return Outcome.PENDING_VERIFICATION;
		} catch (AdapterStateUnmapped unmapped) {
			// The same refusal as the install's own recapture, and the only read failure here that is permanent.
			CoWorldLog.info("[install] state unreadable chunk={} reason={}", position.x() + "," + position.z(), unmapped);
			return Outcome.REFUSED_UNREADABLE_STATE;
		} catch (RuntimeException failure) {
			// Nothing was compared, so this is not a refusal that can name a field: name the frame that threw, or the
			// only record of it is a chunk that stopped being verified.
			CoWorldLog.warn("[install] verification failed chunk={} reason={} at={}",
				position.x() + "," + position.z(), failure, frame(failure));
			return Outcome.FAILED;
		}
	}

	/** The frame that threw, for a failure whose message alone does not say which call it came from. */
	private static String frame(Throwable failure) {
		var frames = failure.getStackTrace();
		return frames.length == 0 ? "?" : frames[0].toString();
	}

	/**
	 * Whether a recapture is the snapshot as this install leaves it: the fields the install owns, compared the way the
	 * byte comparison compares them, but between decoded roots instead of between re-encoded copies.
	 *
	 * <p>The canonical writer and reader are inverses of each other, so two roots encode to the same bytes exactly when
	 * the roots are equal; comparing the roots therefore decides what comparing the bytes decides, without spending a
	 * decode and an encode of the whole chunk on building the two byte arrays. Only the fields the install defers are
	 * left out: the light rows and the light-correct flag belong to the later verify tail, the entity rows are the ones
	 * the install tick compared above, and the sub-tick counter belongs to the destination and is compared against what
	 * the destination itself states rather than against the snapshot's.
	 *
	 * <p>The same rule with the fields named is {@link #differingFieldsAsInstalled}, which a caller asks when it has to
	 * say what differed. That one keeps the light in, so it is the rule for a tail where the engine has published the
	 * snapshot's light, not for this one.
	 */
	static boolean matchesAsInstalled(byte[] wanted, byte[] recaptured, long subTickCount, CanonicalReader.Limits limits) {
		var expected = CanonicalReader.decodeRoot(wanted, limits);
		var actual = CanonicalReader.decodeRoot(recaptured, limits);
		if (!expected.keySet().equals(actual.keySet())) return false;
		for (String key : expected.keySet()) {
			if (key.equals("entities") || key.equals("extra")) continue;
			if (!Objects.equals(expected.get(key), actual.get(key))) return false;
		}
		var expectedExtra = expected.getCompound("extra").orElseThrow();
		var actualExtra = actual.getCompound("extra").orElseThrow();
		// The install tail's capture carries no light section, so the light is compared as absent on both sides here
		// and belongs to the deferred verification, which reads it once the engine has published it.
		var expectedKeys = new HashSet<>(expectedExtra.keySet());
		var actualKeys = new HashSet<>(actualExtra.keySet());
		expectedKeys.remove("light");
		actualKeys.remove("light");
		if (!expectedKeys.equals(actualKeys)) return false;
		for (String key : expectedExtra.keySet()) {
			if (key.equals("light") || key.equals("light_correct") || key.equals("sub_tick_count")) continue;
			if (!Objects.equals(expectedExtra.get(key), actualExtra.get(key))) return false;
		}
		return actualExtra.getLongOr("sub_tick_count", Long.MIN_VALUE) == subTickCount;
	}

	/**
	 * The fields that differ between a capture and the snapshot, compared the way the install's own verdict compares
	 * them: the level's sub-tick counter stands in for the snapshot's, because that counter belongs to the destination
	 * and counts its own sub-ticks, and the entity rows come from the capture, because entities are compared separately
	 * at the install tail. Anything else is a real difference and is named.
	 */
	public static List<String> differingFieldsAsInstalled(ServerLevel level, byte[] after, byte[] wanted,
			CanonicalReader.Limits limits) {
		var expected = expectedAsInstalled(level, after, wanted, limits);
		return differingFields(after, expected, limits);
	}

	/**
	 * The fields the install tail cannot have proved yet: the light rows and the flag restored with them. The install
	 * queues those rows and the engine publishes them on its own worker, so a light-only difference at the tail that
	 * wrote the chunk is not a difference, and naming one would report a field the install never looked at.
	 */
	private static final Set<String> DEFERRED_LIGHT = Set.of("light", "light_correct");

	/** The snapshot's bytes as the install leaves them: the level's sub-tick counter, and the capture's entity rows. */
	private static byte[] expectedAsInstalled(ServerLevel level, byte[] after, byte[] wanted,
			CanonicalReader.Limits limits) {
		Objects.requireNonNull(level, "level");
		return withEntities(withSubTickCount(wanted, ExtraCapture.currentSubTickCount(level), limits), after, limits);
	}

	/** The snapshot's bytes with the level's sub-tick counter set to what the destination now holds. */
	static byte[] withSubTickCount(byte[] canonical, long subTickCount, CanonicalReader.Limits limits) {
		var root = CanonicalReader.decodeRoot(canonical, limits);
		var extra = root.getCompound("extra").orElseThrow();
		if (extra.getLongOr("sub_tick_count", Long.MIN_VALUE) == subTickCount) return canonical;
		extra.putLong("sub_tick_count", subTickCount);
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, writer);
		return writer.end().toByteArray();
	}

	/** The snapshot's bytes with the recapture's own entity rows in place, which the install tick compared. */
	private static byte[] withEntities(byte[] expected, byte[] recaptured, CanonicalReader.Limits limits) {
		var root = CanonicalReader.decodeRoot(expected, limits);
		var live = CanonicalReader.decodeRoot(recaptured, limits).getList("entities").orElseThrow();
		if (live.equals(root.getList("entities").orElseThrow())) return expected;
		root.put("entities", live.copy());
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, writer);
		return writer.end().toByteArray();
	}

	/** The identities in one entity row list, for a count refusal that has to say which entities are in play. */
	private static List<String> entityIds(ListTag rows) {
		var ids = new ArrayList<String>();
		for (int index = 0; index < rows.size(); index++) {
			rows.getCompound(index).ifPresent(row -> ids.add(String.valueOf(row.get("uuid"))));
		}
		return ids;
	}

	/** Which entity and which of its keys disagree, for the log an entity refusal leaves behind. */
	static String differingEntity(ListTag expected, ListTag captured) {
		if (expected.size() != captured.size()) {
			// A count refusal that does not say which entities are in play cannot be told apart from the snapshot's own
			// row arriving twice, so both sides are named.
			return "count expected=" + expected.size() + " captured=" + captured.size()
				+ " expected_ids=" + entityIds(expected) + " captured_ids=" + entityIds(captured);
		}
		for (int index = 0; index < expected.size(); index++) {
			var want = expected.getCompound(index).orElse(null);
			var have = captured.getCompound(index).orElse(null);
			if (want == null || have == null) return "row " + index + " is not a compound";
			if (want.equals(have)) continue;
			var uuid = String.valueOf(want.get("uuid"));
			var wantData = want.getCompound("data").orElse(null);
			var haveData = have.getCompound("data").orElse(null);
			if (wantData == null || haveData == null) return "entity " + uuid + " has no data compound";
			// Every key either side states, so a difference no fixed list names still says which key moved. The values
			// are shortened: this has to stay a log line, and a key's value can be a whole memory compound.
			var differing = new java.util.ArrayList<String>();
			var keys = new java.util.TreeSet<String>(wantData.keySet());
			keys.addAll(haveData.keySet());
			for (String key : keys) {
				Tag wantValue = wantData.get(key);
				Tag haveValue = haveData.get(key);
				if (Objects.equals(wantValue, haveValue)) continue;
				differing.addAll(differingPaths(key, wantValue, haveValue, DIFFERING_PATHS - differing.size()));
			}
			// An `attributes` difference is the one that has to say more than the path: `expected=absent` covers both a
			// snapshot with no attribute list at all and one that lists other rows and not this one, and those are
			// different faults. Both sides' rows by id, so the line names which of the two it is.
			var attributes = Objects.equals(wantData.get("attributes"), haveData.get("attributes")) ? ""
				: " attribute_rows expected=" + attributeIds(wantData.get("attributes"))
					+ " captured=" + attributeIds(haveData.get("attributes"));
			return "entity " + uuid + " type=" + brief(wantData.get("id")) + " keys=" + differing + attributes;
		}
		return "no differing row";
	}

	/**
	 * The attribute rows one side of a comparison states, by id, or {@code absent} when it states no list at all.
	 *
	 * <p>A living entity's attribute map is written as it stands, so a row exists only once something has read that
	 * attribute: a copy that has ticked carries {@code movement_speed} where the snapshot of the same member, captured
	 * before its first tick, carries none. Whether the snapshot has no list or lists other rows without this one is what
	 * separates that from a capture that dropped attributes on purpose.
	 */
	private static String attributeIds(Tag raw) {
		if (raw == null) return "absent";
		if (!(raw instanceof ListTag rows)) return "not-a-list";
		var ids = new ArrayList<String>();
		for (Tag row : rows) {
			if (row instanceof CompoundTag attribute && attribute.get("id") != null) {
				ids.add(String.valueOf(attribute.get("id")));
			} else {
				ids.add("?");
			}
		}
		return rows.size() + " " + ids;
	}

	/** How many paths one refusal names: enough to see the shape of a drift, short enough to stay a log line. */
	private static final int DIFFERING_PATHS = 6;

	/**
	 * Where two values part company, as paths, because a key alone does not say which entry moved and the value that
	 * would is a whole compound the line has no room for: run 53022309661 printed the same shortened prefix for both
	 * sides of a zombie's `attributes`, so the attribute that differed was never named and the refusal could not be
	 * acted on.
	 *
	 * <p>A list of compounds that all carry an `id` is matched by that id rather than by position, because an entity's
	 * attributes are a set and their order is not what the comparison is about.
	 */
	static List<String> differingPaths(String path, Tag want, Tag have, int limit) {
		var found = new ArrayList<String>();
		differ(path, want, have, found, limit);
		return found;
	}

	private static void differ(String path, Tag want, Tag have, List<String> found, int limit) {
		if (found.size() >= limit) return;
		if (Objects.equals(want, have)) return;
		if (want instanceof CompoundTag wantCompound && have instanceof CompoundTag haveCompound) {
			var keys = new java.util.TreeSet<String>(wantCompound.keySet());
			keys.addAll(haveCompound.keySet());
			for (String key : keys) {
				differ(path + "." + key, wantCompound.get(key), haveCompound.get(key), found, limit);
				if (found.size() >= limit) return;
			}
			return;
		}
		// A list of self-naming rows is matched by id over both sides, sizes and order aside: a row one side states and
		// the other does not is the difference, and it is named as the absent side rather than as a whole-list leaf.
		if (want instanceof ListTag wantList && have instanceof ListTag haveList && carryIds(wantList)
			&& carryIds(haveList)) {
			var wantById = byId(wantList);
			var haveById = byId(haveList);
			var ids = new java.util.TreeSet<String>(wantById.keySet());
			ids.addAll(haveById.keySet());
			for (String id : ids) {
				differ(path + "[" + id + "]", wantById.get(id), haveById.get(id), found, limit);
				if (found.size() >= limit) return;
			}
			return;
		}
		found.add(path + " expected=" + brief(want) + " captured=" + brief(have));
	}

	/** Whether every row of a list is a compound that names itself, which is what makes the rows matchable by id. */
	private static boolean carryIds(ListTag list) {
		for (int index = 0; index < list.size(); index++) {
			var row = list.getCompound(index).orElse(null);
			if (row == null || !(row.get("id") instanceof net.minecraft.nbt.StringTag)) return false;
		}
		return true;
	}

	private static java.util.Map<String, CompoundTag> byId(ListTag list) {
		var rows = new java.util.LinkedHashMap<String, CompoundTag>();
		for (int index = 0; index < list.size(); index++) {
			var row = list.getCompound(index).orElseThrow();
			// The value, not the tag's own rendering: a StringTag prints its quotes, which would turn every path into
			// attributes["minecraft:generic.max_health"] and read as a different member from the snapshot's own name.
			rows.put(((net.minecraft.nbt.StringTag) row.get("id")).value(), row);
		}
		return rows;
	}

	/** One tag as a bounded log fragment, for a refusal that names a value without printing a whole compound. */
	private static String brief(Tag tag) {
		if (tag == null) return "absent";
		String text = String.valueOf(tag);
		return text.length() <= 160 ? text : text.substring(0, 157) + "...";
	}

	/** The sub-tick counter a canonical capture states, for the log a refused verification leaves behind. */
	private static Object subTickCountOf(byte[] canonical, CanonicalReader.Limits limits) {
		try {
			return CanonicalReader.decodeRoot(canonical, limits).getCompound("extra").orElseThrow()
				.getLongOr("sub_tick_count", Long.MIN_VALUE);
		} catch (RuntimeException undecodable) {
			return "undecodable";
		}
	}

	/**
	 * The snapshot root fields whose recapture bytes disagree, for the log a refused verification leaves behind.
	 * The fields are named rather than enumerated so the answer has the same shape whatever else the root carries.
	 */
	public static List<String> differingFields(byte[] after, byte[] wanted, CanonicalReader.Limits limits) {
		return differingFields(after, wanted, Set.of(), limits);
	}

	/**
	 * The same answer, with the fields this tail cannot have proved yet left out of both sides: the install queues the
	 * light rows and the engine publishes them later, so a light-only difference at the install tail is not a
	 * difference, and naming one would report a field the install never looked at.
	 */
	public static List<String> differingFields(byte[] after, byte[] wanted, Set<String> ignoredExtra,
			CanonicalReader.Limits limits) {
		try {
			var recaptured = CanonicalReader.decodeRoot(after, limits);
			var expected = CanonicalReader.decodeRoot(wanted, limits);
			var differing = new java.util.ArrayList<String>();
			// The names come from the two roots themselves, so a field added to the canonical form is compared and
			// named without anyone maintaining a list here, and a refusal can no longer come back naming nothing.
			var recapturedKeys = new java.util.TreeSet<>(recaptured.keySet());
			var expectedKeys = new java.util.TreeSet<>(expected.keySet());
			if (!recapturedKeys.equals(expectedKeys)) {
				differing.add("root fields " + recapturedKeys + " vs " + expectedKeys);
			}
			var everyRootKey = new java.util.TreeSet<>(recapturedKeys);
			everyRootKey.addAll(expectedKeys);
			for (String key : everyRootKey) {
				if (key.equals("extra")) continue;
				if (!Objects.equals(recaptured.get(key), expected.get(key))) differing.add(key);
			}
			var recapturedExtra = recaptured.getCompound("extra").orElse(null);
			var expectedExtra = expected.getCompound("extra").orElse(null);
			if (recapturedExtra == null || expectedExtra == null) {
				if ((recapturedExtra == null) != (expectedExtra == null)) differing.add("extra on one side only");
			} else {
				var recapturedExtraKeys = new java.util.TreeSet<>(recapturedExtra.keySet());
				var expectedExtraKeys = new java.util.TreeSet<>(expectedExtra.keySet());
				recapturedExtraKeys.removeAll(ignoredExtra);
				expectedExtraKeys.removeAll(ignoredExtra);
				if (!recapturedExtraKeys.equals(expectedExtraKeys)) {
					differing.add("extra fields " + recapturedExtraKeys + " vs " + expectedExtraKeys);
				}
				var everyExtraKey = new java.util.TreeSet<>(recapturedExtraKeys);
				everyExtraKey.addAll(expectedExtraKeys);
				for (String key : everyExtraKey) {
					if (!Objects.equals(recapturedExtra.get(key), expectedExtra.get(key))) {
						differing.add("extra." + key);
					}
				}
			}
			return differing;
		} catch (RuntimeException undecodable) {
			return List.of("undecodable");
		}
	}

	/**
	 * The engine has published light for the snapshot's sections and it is not the snapshot's. A recompute the worker
	 * was already running when the install queued its rows lands after them and wins, so what is published is the
	 * destination's own light over the snapshot's. The install owns those sections, so publish the snapshot's rows
	 * again and read a later tail: a busy engine is not a reason to drop a correct install. A difference that survives
	 * a few re-queues is the destination's light and not a busy engine, so the re-queues are bounded here rather than
	 * by the caller's attempt count.
	 */
	private static Outcome requeueLight(ServerLevel level, LevelChunk target, CompoundTag root) {
		ChunkPos position = target.getPos();
		var dimension = level.dimension().identifier().toString();
		int requeued = lightRequeues.spend(dimension, position.x(), position.z());
		if (requeued > LightRequeueBudget.MAX) {
			lightRequeues.forget(dimension, position.x(), position.z());
			CoWorldLog.info("[install] light refused chunk={} reason={} requeues={}",
				position.x() + "," + position.z(), ResidentChunkLightBoundary.Publication.BYTES_DIFFER,
				requeued - 1);
			return Outcome.REFUSED_LIGHT;
		}
		try {
			restoreLight(level, target, root);
		} catch (RuntimeException requeue) {
			lightRequeues.forget(dimension, position.x(), position.z());
			CoWorldLog.info("[install] light requeue refused chunk={} reason={}",
				position.x() + "," + position.z(), requeue);
			return Outcome.REFUSED_LIGHT;
		}
		return Outcome.PENDING_VERIFICATION;
	}

	/**
	 * Chunks whose queued light has already been described, so one stuck chunk says its reason once, not every tail. A
	 * key is the dimension and the chunk, because two levels can hold the same coordinates, and the set is bounded: a
	 * session that installs for hours must not keep one string per chunk it ever touched.
	 */
	private static final Set<String> queuedLightDescribed = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** How many described chunks are remembered before the set is emptied. */
	private static final int QUEUED_LIGHT_DESCRIBED_MAX = 512;

	/**
	 * Says once per chunk why a queued light row has not published: whether the engine's storage holds a layer for each
	 * section the snapshot carries, and whether the engine holds any light work at all. A queued row is published only
	 * for a section the engine stores, and the update pass leaves every other row in the queue for good - which reads
	 * exactly like a row the engine has not run yet. Run 53043409502's child deferred 1448 tails and read MISSING 42
	 * times in one session without ever reading the publication, and the lines the install writes today cannot tell the
	 * two apart.
	 */
	private static void describeQueuedLight(ServerLevel level, ChunkPos position,
			List<ChunkLightRestore.Layer> layers, boolean queued) {
		var line = queuedLightLine(queuedLightDescribed,
			level.dimension().identifier() + "|" + position.x() + "," + position.z(), CoWorldLog.isDebugEnabled(),
			queued);
		if (line == QueuedLightLine.NONE) return;
		String chunk = position.x() + "," + position.z();
		String account;
		try {
			var engine = level.getChunkSource().getLightEngine();
			account = ResidentChunkLightBoundary.describeQueuedSections(engine, position, layers);
			if (account == null) throw new IllegalStateException("native light storage unreadable");
			write(line, chunk, account, null);
		} catch (RuntimeException unreadable) {
			write(line, chunk, null, unreadable);
		}
	}

	/**
	 * Writes the line the decision chose. A first description is the one a normal-level server carries, because the
	 * destination that keeps reading QUEUED never says so on its own; a repeat is worth a line only when debug is on.
	 */
	private static void write(QueuedLightLine line, String chunk, String account, RuntimeException unreadable) {
		boolean first = line == QueuedLightLine.FIRST;
		if (account != null) {
			if (first) CoWorldLog.info("[install] light queued chunk={} {}", chunk, account);
			else CoWorldLog.debug("[install] light queued chunk={} {}", chunk, account);
			return;
		}
		if (first) CoWorldLog.info("[install] light queued chunk={} account unavailable reason={}", chunk, unreadable);
		else CoWorldLog.debug("[install] light queued chunk={} account unavailable reason={}", chunk, unreadable);
	}

	/** The line a tail writes for a chunk whose queued light has not published. */
	enum QueuedLightLine {
		/** This tail is the first to describe this chunk, so it is worth the normal-level line. */
		FIRST,
		/** A repeat, worth a line only when debug is on. */
		REPEAT,
		/** Nothing to write: a repeat at normal level. */
		NONE
	}

	/**
	 * Decides which line a tail writes. The first tail that finds a chunk's light still queued says so at normal level,
	 * because a destination that never publishes it would otherwise say nothing at all: run 53043409502 deferred 1448
	 * tails at normal level and the only account of it sat behind the debug guard. Repeats stay at debug so a stuck
	 * chunk cannot flood a normal-level log.
	 *
	 * <p>Only a genuinely queued tail may spend the first line. The same account is asked for on the branch where the
	 * engine neither queued nor published the layer, and that branch already writes its own normal-level refusal: a
	 * chunk refused there keeps its first line for the later tail that finds it queued, which is the case this line
	 * exists to explain.
	 */
	static QueuedLightLine queuedLightLine(Set<String> described, String key, boolean debug, boolean queued) {
		if (queued && described.add(key)) {
			if (described.size() > QUEUED_LIGHT_DESCRIBED_MAX) described.clear();
			return QueuedLightLine.FIRST;
		}
		return debug ? QueuedLightLine.REPEAT : QueuedLightLine.NONE;
	}

	/**
	 * Queues the snapshot's light layers into the level's light engine, then runs the queued updates. The engine is the
	 * only writer of stored light, so this goes through its own queue rather than into the storage.
	 */
	private static void restoreLight(ServerLevel level, LevelChunk target, CompoundTag root) {
		ChunkPos position = target.getPos();
		var engine = level.getChunkSource().getLightEngine();
		var layers = ChunkLightRestore.stage(root.getCompound("extra").orElseThrow()
			.getList("light").orElseThrow(), engine);
		if (layers.isEmpty()) throw new IllegalArgumentException("snapshot carries no light layers");
		// The destination's own queued work for these sections is dropped first. A recompute of them that landed after
		// the snapshot's rows would publish the destination's light over the snapshot's, which is the BYTES_DIFFER
		// refusal a busy engine produces; the install owns the sections it writes, so its rows are the only ones the
		// engine can publish for them.
		int dropped = ResidentChunkLightBoundary.discardQueued(engine, position, layers);
		if (dropped > 0) {
			CoWorldLog.debug("[install] destination light work dropped chunk={} rows={}",
				position.x() + "," + position.z(), dropped);
		}
		for (var layer : layers) {
			if (layer.data() == null) throw new IllegalArgumentException("snapshot light layer has no data");
			engine.queueSectionData(layer.light(), SectionPos.of(position, layer.sectionY()), layer.data());
		}
		// The engine owns the publication: a direct runLightUpdates is refused off the light thread, so the queue is
		// handed to the engine's own executor and the data is published on its schedule, not inside this install.
		engine.tryScheduleUpdate();
		// The engine is the only writer of stored light: the queue holds the snapshot's layers, and running the
		// updates publishes them into the storage the verification recaptures. A section with queued data is swapped
		// in rather than recomputed, so what is published is the snapshot's own light.
	}
}
