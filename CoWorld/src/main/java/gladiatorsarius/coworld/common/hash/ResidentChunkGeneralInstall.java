package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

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
 * and light all come from the snapshot, in the order their dependencies run.
 *
 * <p>Order matters and is the reason this class exists rather than the caller calling each piece: light is computed
 * from terrain, heightmaps are derived from terrain, and the scheduled queues are indexed against the sections they
 * point into. The steps run terrain, metadata, scheduled queues, light, entities, and only then the verification,
 * which recaptures the chunk and requires it to equal the snapshot byte for byte. The entities go last because
 * replacing them is the only step that reaches outside the chunk's own storage and into the level's entity manager.
 *
 * <p>Fail closed, and honestly: every step stages and checks what it needs before it writes, so a refusal before the
 * first write leaves the destination exactly as it was. A failure after a write has already changed the chunk, so the
 * caller must treat {@link Outcome#FAILED} and {@link Outcome#REFUSED_VERIFICATION} as "this chunk's state is no
 * longer trustworthy": stop ticking it and let the real server reclaim it, rather than resuming a chunk that is
 * neither the old state nor the snapshot's.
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
		/** The light layers could not be queued; the chunk's state is already partly the snapshot's. */
		REFUSED_LIGHT,
		/** The entity set could not be replaced; the chunk's state is already partly the snapshot's. */
		REFUSED_ENTITIES,
		/** The recapture does not equal the snapshot: the chunk is neither its old state nor the snapshot's. */
		REFUSED_VERIFICATION,
		/** A step threw; the same warning as a refusal after a write applies. */
		FAILED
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
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(root, "root");
		Objects.requireNonNull(wanted, "wanted");
		Objects.requireNonNull(batch, "batch");
		Objects.requireNonNull(limits, "limits");
		Objects.requireNonNull(entities, "entities");
		Objects.requireNonNull(partitions, "partitions");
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
			restoreLight(level, target, root);
		} catch (RuntimeException light) {
			CoWorldLog.info("[install] section refused chunk={} section=light reason={}",
				position.x() + "," + position.z(), light);
			return Outcome.REFUSED_LIGHT;
		}
		try {
			// The entities go last before verification: the destination's leave the level, the snapshot's arrive
			// vehicle first, and an entity the snapshot does not carry is gone rather than merged.
			var entityResult = SnapshotEntityRestore.replaceAtPausedTickTail(level, position, batch, entities);
			if (!entityResult.replaced()) {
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
			// verification takes them as proven here and compares everything else. The capture leaves the light out:
			// this comparison reads only the entity rows, and the light's publication gate must not refuse it.
			var live = level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class),
				entity -> entity.chunkPosition().equals(position));
			settled = ChunkSnapshotCapture.captureAtTickTailWithoutPublishedLight(level, target,
				level.getGameTime(), live, partitions);
			var expectedEntities = root.getList("entities").orElseThrow();
			var capturedEntities = CanonicalReader.decodeRoot(settled, limits).getList("entities").orElseThrow();
			if (!expectedEntities.equals(capturedEntities)) {
				CoWorldLog.info("[install] entities refused chunk={} detail={}", position.x() + "," + position.z(),
					differingEntity(expectedEntities, capturedEntities));
				return Outcome.REFUSED_ENTITIES;
			}
		} catch (RuntimeException failure) {
			CoWorldLog.info("[install] entities refused chunk={} reason={}", position.x() + "," + position.z(), failure);
			return Outcome.REFUSED_ENTITIES;
		}
		try {
			// Everything the install owns except light is compared here, at the one tail where the chunk is exactly
			// the snapshot's. A later tail cannot: the chunk ticks in between, a restored scheduled tick or a random
			// tick may legitimately change a block and its heightmap, and the verdict would then blame the install
			// for the chunk's own next tick. Light is the exception, because the engine publishes it later - so the
			// capture above leaves the light out instead of waiting for the engine's publication gate, which the worker
			// holds while it publishes any column of the level: a publication in progress would otherwise fail a
			// comparison that never reads the light, and the caller would drop a chunk the install got right.
			long subTickCount = ExtraCapture.currentSubTickCount(level);
			if (!matchesAsInstalled(wanted, settled, subTickCount, limits)) {
				// Only a refusal pays for the byte copies: they name the fields from the same two roots the comparison
				// just compared, with the light taken out of both, because this capture carries none and the snapshot's
				// light rows would otherwise be reported as a difference the install never judged.
				byte[] expectedSettled = withEntities(withSubTickCount(wanted, subTickCount, limits), settled, limits);
				CoWorldLog.info("[install] recapture differs chunk={} fields={} sub_tick expected={} captured={}",
					position.x() + "," + position.z(),
					differingFields(withoutPublishedLight(settled, limits),
						withoutPublishedLight(expectedSettled, limits), limits),
					subTickCountOf(expectedSettled, limits), subTickCountOf(settled, limits));
				return Outcome.REFUSED_VERIFICATION;
			}
		} catch (RuntimeException failure) {
			// The chunk is written, so a caller that hears nothing about this cannot tell it from a chunk the install
			// refused: name the failure rather than dropping the chunk on an answer nobody can read.
			CoWorldLog.info("[install] install comparison failed chunk={} reason={}",
				position.x() + "," + position.z(), failure);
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
		var lightRows = root.getCompound("extra").orElseThrow().getList("light").orElseThrow();
		var publication = ResidentChunkLightBoundary.publication(level, position, lightRows);
		if (publication == ResidentChunkLightBoundary.Publication.QUEUED) {
			// The engine has not published the light this install queued yet. That is a wait, not a verdict.
			return Outcome.PENDING_VERIFICATION;
		}
		if (publication != ResidentChunkLightBoundary.Publication.PUBLISHED) {
			// The engine holds other light for sections the install wrote: a recompute the destination scheduled
			// before the install queued the snapshot's rows can be computed after them and publish the destination's
			// own light over them, and a dropped row is dropped. The install owns those sections, so it queues its
			// rows again and the next tail reads them. The verdict is still the published bytes, never a mismatch
			// accepted: nothing here compares the snapshot with anything but itself.
			CoWorldLog.info("[install] light requeued chunk={} reason={}", position.x() + "," + position.z(),
				publication);
			try {
				ResidentChunkLightBoundary.requeueAtPausedTickTail(level, target, lightRows);
			} catch (RuntimeException failure) {
				CoWorldLog.info("[install] light refused chunk={} reason={} requeue={}", position.x() + "," + position.z(),
					publication, failure);
				return Outcome.REFUSED_LIGHT;
			}
			return Outcome.PENDING_VERIFICATION;
		}
		try {
			ResidentChunkLightBoundary.restoreFlagAtPausedTickTail(level, target, batch);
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
			if (published == ResidentChunkLightBoundary.Publication.PUBLISHED) return Outcome.INSTALLED;
			if (published == ResidentChunkLightBoundary.Publication.QUEUED) return Outcome.PENDING_VERIFICATION;
			byte[] after = null;
			try {
				after = ChunkSnapshotCapture.captureAtTickTail(level, target, level.getGameTime(), entities, partitions);
			} catch (PublishedLightGate.Busy busy) {
				// The recapture only names the fields for the log; the verdict is the publication's, which has already
				// drifted. A publication in progress makes the recapture unreadable, so the refusal goes out without
				// the field list rather than turning a decided refusal into a wait.
			}
			// The bytes differ and the caller has to drop the chunk, so say which part of the snapshot the recapture
			// disagrees with: without it a refusal is one opaque answer.
			if (after == null) {
				CoWorldLog.info("[install] recapture differs chunk={} fields=unreadable sub_tick expected=unreadable"
						+ " captured=unreadable reason=native light publication in progress",
					position.x() + "," + position.z());
			} else {
				byte[] expected = withSubTickCount(wanted, ExtraCapture.currentSubTickCount(level), limits);
				CoWorldLog.info("[install] recapture differs chunk={} fields={} sub_tick expected={} captured={}",
					position.x() + "," + position.z(), differingFields(after, expected, limits),
					subTickCountOf(expected, limits), subTickCountOf(after, limits));
			}
			return Outcome.REFUSED_VERIFICATION;
		} catch (RuntimeException failure) {
			CoWorldLog.info("[install] verification failed chunk={} reason={}",
				position.x() + "," + position.z(), failure);
			return Outcome.FAILED;
		}
	}

	private static Set<String> comparableRootKeys(CompoundTag root) {
		var keys = new HashSet<>(root.keySet());
		keys.remove("entities");
		keys.remove("extra");
		return keys;
	}

	private static Set<String> comparableExtraKeys(CompoundTag extra) {
		var keys = new HashSet<>(extra.keySet());
		keys.remove("light");
		keys.remove("light_correct");
		keys.remove("sub_tick_count");
		return keys;
	}

	/**
	 * Whether a recapture is the snapshot as this install leaves it: the fields the install owns, compared between
	 * decoded roots.
	 *
	 * <p>This is the install tail's comparison. The canonical writer and reader are inverses of each other, so two roots
	 * encode to the same bytes exactly when the roots are equal; comparing the roots therefore decides what comparing
	 * the bytes decides, and it costs two decodes where building the two byte arrays costs three decodes and two
	 * encodes of the whole chunk. Only the fields the install defers are left out: the light rows and the light-correct
	 * flag belong to the later verify tail, the entity rows are the ones the install tail compared above, and the
	 * sub-tick counter belongs to the destination and is compared against what the destination itself states rather
	 * than against the snapshot's.
	 */
	static boolean matchesAsInstalled(byte[] wanted, byte[] recaptured, long subTickCount, CanonicalReader.Limits limits) {
		var expected = CanonicalReader.decodeRoot(wanted, limits);
		var actual = CanonicalReader.decodeRoot(recaptured, limits);
		// The deferred members are left out of the key sets as well as out of the values: a capture taken without the
		// published light carries no light members at all, and the snapshot it is compared with does, so requiring the
		// same keys would refuse every install that has a snapshot to compare with.
		if (!comparableRootKeys(expected).equals(comparableRootKeys(actual))) return false;
		for (String key : comparableRootKeys(expected)) {
			if (!Objects.equals(expected.get(key), actual.get(key))) return false;
		}
		var expectedExtra = expected.getCompound("extra").orElseThrow();
		var actualExtra = actual.getCompound("extra").orElseThrow();
		if (!comparableExtraKeys(expectedExtra).equals(comparableExtraKeys(actualExtra))) return false;
		for (String key : comparableExtraKeys(expectedExtra)) {
			if (!Objects.equals(expectedExtra.get(key), actualExtra.get(key))) return false;
		}
		return actualExtra.getLongOr("sub_tick_count", Long.MIN_VALUE) == subTickCount;
	}

	/**
	 * The same canonical chunk without the light it defers: the light rows and the light-correct flag. Both belong to
	 * the later tail, because the engine publishes the light then and the flag is restored with it - so comparing them
	 * at the install tail would refuse an install for a field the install has not set yet.
	 *
	 * <p>This is the refusal's naming path, not its verdict: {@link #matchesAsInstalled} decides whether the recapture
	 * is the snapshot, and only a refusal pays for these two copies, because {@code differingFields} names differences
	 * between encoded documents and the snapshot's light rows are not a difference this install judged.
	 */
	static byte[] withoutPublishedLight(byte[] canonical, CanonicalReader.Limits limits) {
		var root = CanonicalReader.decodeRoot(canonical, limits);
		var extra = root.getCompound("extra").orElseThrow();
		extra.remove("light");
		extra.remove("light_correct");
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, writer);
		return writer.end().toByteArray();
	}

	/**
	 * The fields that differ between a capture and the snapshot, compared the way the install's own verdict compares
	 * them: the level's sub-tick counter stands in for the snapshot's, because that counter belongs to the destination
	 * and counts its own sub-ticks, and the entity rows come from the capture, because entities are compared separately
	 * at the install tail. Anything else is a real difference and is named.
	 */
	public static List<String> differingFieldsAsInstalled(ServerLevel level, byte[] after, byte[] wanted,
			CanonicalReader.Limits limits) {
		Objects.requireNonNull(level, "level");
		var expected = withEntities(withSubTickCount(wanted, ExtraCapture.currentSubTickCount(level), limits), after,
			limits);
		return differingFields(after, expected, limits);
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

	/**
	 * The snapshot root fields whose recapture bytes disagree, for the log a refused verification leaves behind.
	 * The fields are named rather than enumerated so the answer has the same shape whatever else the root carries.
	 */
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

	/** Which entity and which of its keys disagree, for the log an entity refusal leaves behind. */
	private static String differingEntity(ListTag expected, ListTag captured) {
		if (expected.size() != captured.size()) {
			return "count expected=" + expected.size() + " captured=" + captured.size();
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
			var keys = new java.util.ArrayList<String>();
			for (String key : List.of("id", "Pos", "Motion", "Rotation", "OnGround", "Fire", "Air", "TicksFrozen",
				"PortalCooldown", "HurtTime", "Age", "NoGravity", "Invulnerable", "Silent", "Glowing")) {
				if (!Objects.equals(wantData.get(key), haveData.get(key))) keys.add(key);
			}
			return "entity " + uuid + " keys=" + (keys.isEmpty() ? "an unlisted key" : keys);
		}
		return "no differing row";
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

	public static List<String> differingFields(byte[] after, byte[] wanted, CanonicalReader.Limits limits) {
		try {
			var recaptured = CanonicalReader.decodeRoot(after, limits);
			var expected = CanonicalReader.decodeRoot(wanted, limits);
			var differing = new java.util.ArrayList<String>();
			for (String key : ROOT_FIELDS) {
				if (!Objects.equals(recaptured.get(key), expected.get(key))) differing.add(key);
			}
			var recapturedExtra = recaptured.getCompound("extra").orElse(null);
			var expectedExtra = expected.getCompound("extra").orElse(null);
			if (recapturedExtra != null && expectedExtra != null) {
				for (String key : EXTRA_FIELDS) {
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

	/** The root fields a verification compares, and the ones inside {@code extra} that say which state moved. */
	private static final List<String> ROOT_FIELDS = List.of("blocks", "block_entities", "block_ticks", "fluid_ticks",
		"entities", "sections", "redstone", "mod_data", "random", "hash_format", "dimension", "chunk_x", "chunk_z");
	private static final List<String> EXTRA_FIELDS = List.of("light", "heightmaps", "biomes", "block_events",
		"inhabited_time", "sub_tick_count", "light_correct");

	/**
	 * Queues the snapshot's light layers into the level's light engine, then runs the queued updates. The engine is the
	 * only writer of stored light, so this goes through its own queue rather than into the storage.
	 */
	private static void restoreLight(ServerLevel level, LevelChunk target, CompoundTag root) {
		// The destination's own queued work for these sections is dropped first, and the snapshot's rows are queued
		// straight after: the install owns the sections it writes, so its rows are the ones the engine publishes for
		// them. The queue is handed to the engine's own executor, because a direct runLightUpdates is refused off the
		// light thread. The same rows are queued again at the verification tail if the engine published something else
		// for those sections in the meantime.
		ResidentChunkLightBoundary.requeueAtPausedTickTail(level, target,
			root.getCompound("extra").orElseThrow().getList("light").orElseThrow());
	}
}
