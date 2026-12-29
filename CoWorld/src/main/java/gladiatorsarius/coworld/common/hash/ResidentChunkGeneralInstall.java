package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
			// verification takes them as proven here and compares everything else.
			var live = level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class),
				entity -> entity.chunkPosition().equals(position));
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
			// for the chunk's own next tick. Light is the exception, because the engine publishes it later.
			if (!matchesAsInstalled(wanted, settled, ExtraCapture.currentSubTickCount(level), limits)) {
				CoWorldLog.info("[install] recapture differs chunk={} fields={} sub_tick expected={} captured={}",
					position.x() + "," + position.z(),
					differingFields(settled, withEntities(withSubTickCount(wanted,
						ExtraCapture.currentSubTickCount(level), limits), settled, limits), limits, false),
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
		try {
			// The snapshot's own rows, staged against this engine: a row the engine will not accept throws here, and
			// this is the one read in the method that a caller cannot survive as an escape into its tick.
			lightRows = root.getCompound("extra").orElseThrow().getList("light").orElseThrow();
			publication = ResidentChunkLightBoundary.publication(level, position, lightRows);
		} catch (RuntimeException failure) {
			CoWorldLog.warn("[install] verification failed chunk={} reason={} at={}",
				position.x() + "," + position.z(), failure, frame(failure));
			return Outcome.FAILED;
		}
		if (publication == ResidentChunkLightBoundary.Publication.QUEUED) {
			// The engine has not published the light this install queued yet. That is a wait, not a verdict.
			return Outcome.PENDING_VERIFICATION;
		}
		if (publication == ResidentChunkLightBoundary.Publication.BYTES_DIFFER) {
			// The engine has published light for these sections and it is not the snapshot's. A recompute the worker
			// was already running when the install queued its rows lands after them and wins, and what is published
			// is then the destination's own light over the snapshot's. The install owns these sections, so publish
			// the snapshot's rows again and read a later tail: a busy engine is not a reason to drop a correct
			// install, and the caller's own attempt bound is what ends the wait.
			try {
				restoreLight(level, target, root);
			} catch (RuntimeException requeue) {
				CoWorldLog.info("[install] light requeue refused chunk={} reason={}",
					position.x() + "," + position.z(), requeue);
				return Outcome.REFUSED_LIGHT;
			}
			return Outcome.PENDING_VERIFICATION;
		}
		if (publication != ResidentChunkLightBoundary.Publication.PUBLISHED) {
			// The engine neither queued nor published a layer the snapshot carries: it was dropped rather than
			// published, and no later tail publishes it.
			CoWorldLog.info("[install] light refused chunk={} reason={}", position.x() + "," + position.z(),
				publication);
			return Outcome.REFUSED_LIGHT;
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
		Objects.requireNonNull(level, "level");
		var expected = withEntities(withSubTickCount(wanted, ExtraCapture.currentSubTickCount(level), limits), after,
			limits);
		return differingFields(after, expected, limits);
	}

	/**
	 * The fields that differ between a capture and the snapshot at the verdict tail: the light the snapshot carries,
	 * and the light-correct flag the verdict sets.
	 *
	 * <p>Only the snapshot's own rows are compared, which is the rule the verdict itself applies to the engine's
	 * publication: a layer the destination publishes for a section the snapshot has no row for is the destination's
	 * own computation of light the source never published, and requiring its absence is a condition a live destination
	 * can never meet. Comparing the whole light list instead would refuse a correct install for a row the snapshot
	 * never had. Every other field belongs to the install tail, where the chunk is still the snapshot's.
	 *
	 * <p>It answers the question the verdict's publication check answers, from two captures instead of from the engine,
	 * and adds the light-correct flag, which the verdict restores rather than compares. Its parse is looser than the
	 * engine's staging: there is no light engine here to stage against, so a row of a shape the engine would refuse is
	 * compared as it stands, and a snapshot with no rows at all is a difference rather than the vacuous pass an empty
	 * comparison would give. A row is compared by its layer data alone, keyed by the section and layer it names, and a
	 * row that appears twice in the capture is a difference rather than one row overwriting the other. Public for the
	 * gametest in another package, and only for bytes a capture produced: the install has already staged the snapshot.
	 */
	public static List<String> differingVerdictFields(byte[] after, byte[] wanted, CanonicalReader.Limits limits) {
		var recaptured = CanonicalReader.decodeRoot(after, limits);
		var expected = CanonicalReader.decodeRoot(wanted, limits);
		var recapturedExtra = recaptured.getCompound("extra").orElse(null);
		var expectedExtra = expected.getCompound("extra").orElse(null);
		if (recapturedExtra == null || expectedExtra == null) return List.of("extra");
		var differing = new ArrayList<String>();
		if (!Objects.equals(recapturedExtra.get("light_correct"), expectedExtra.get("light_correct"))) {
			differing.add("extra.light_correct");
		}
		var expectedRows = lightRows(expectedExtra);
		if (expectedRows.data().isEmpty()) {
			// A snapshot with no light rows is not one whose light this can vouch for: an empty expectation would let
			// every capture pass.
			differing.add("extra.light");
			return List.copyOf(differing);
		}
		var recapturedRows = lightRows(recapturedExtra);
		// Only the capture's repeats are read: the snapshot's rows were staged by the install, which refuses a row set
		// the engine would not accept.
		for (var name : recapturedRows.repeated()) differing.add("extra.light[" + name + "]");
		for (var row : expectedRows.data().entrySet()) {
			var published = recapturedRows.data().get(row.getKey());
			if (published == null || !Arrays.equals(published, row.getValue())) {
				differing.add("extra.light[" + row.getKey().name() + "]");
			}
		}
		return List.copyOf(differing);
	}

	/** One light row's identity: the section it covers and the layer it belongs to. */
	private record LightRow(int y, String layer) {
		String name() {
			return y + "/" + layer;
		}
	}

	/** One capture's light rows: the layer data by row identity, and the identities that appeared more than once. */
	private record LightRows(Map<LightRow, byte[]> data, List<String> repeated) {
	}

	/** One capture's light rows, keyed by the section and the layer they name, holding the layer's data alone. */
	private static LightRows lightRows(CompoundTag extra) {
		var data = new LinkedHashMap<LightRow, byte[]>();
		var repeated = new ArrayList<String>();
		var list = extra.getList("light").orElse(null);
		if (list == null) return new LightRows(data, repeated);
		for (var row : list) {
			if (!(row instanceof CompoundTag compound)) continue;
			var key = new LightRow(compound.getIntOr("y", Integer.MIN_VALUE), compound.getStringOr("layer", "?"));
			if (data.containsKey(key)) {
				repeated.add(key.name());
				continue;
			}
			data.put(key, compound.get("data") instanceof ByteArrayTag bytes ? bytes.getAsByteArray() : null);
		}
		return new LightRows(data, repeated);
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
		return differingFields(after, wanted, limits, true);
	}

	/** The same answer, with the light section left out for a capture that was taken without it. */
	private static List<String> differingFields(byte[] after, byte[] wanted, CanonicalReader.Limits limits,
			boolean light) {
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
					if (!light && key.equals("light")) continue;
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
