package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.client.deltasync.HeartbeatEmitter;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceTrack;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceOutputStaging;
import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * The child's producing side per completed tick: one restricted source per owned chunk, the facts it reports, and one
 * heartbeat for the tick.
 *
 * <p>docs/delta-sync.md asks for exactly one heartbeat per completed cycle, carrying that cycle's changed records when
 * it has any and sent alone when it does not. This class drives the pieces that already exist: a tracked chunk's tail
 * goes through {@link ResidentChunkSourceOutputStaging}, is projected to facts by
 * {@link ResidentOutputCycleFacts#projectAccepted} against the frontiers this driver last emitted and the input
 * watermark the caller attests, and the tick is emitted through {@link HeartbeatEmitter}, with each changed chunk
 * carried as the record {@link ResidentChangeRecord#record} builds for it.
 *
 * <p>A chunk is tracked from the baseline an install anchored it to: {@link #track} seeds the frontier that baseline
 * states and consumes the source's first capture, which is that baseline verified against the level. Every later tail
 * therefore reports a row, so the frontiers advance by exactly one logical tick per cycle for every chunk in them.
 *
 * <p>What it will not do is report a change it cannot carry. A tail in which a tracked chunk cannot produce its row -
 * a capture that failed, a chunk whose state moved outside the supported slot, a projection the frontier refuses -
 * stops this driver from emitting for the rest of the session rather than advertising a frontier that skips a chunk it
 * still holds. The real server then ages the session out and reclaims, which is the documented recovery for an owner
 * that cannot produce. Nothing here captures a chunk on its own, installs anything, acknowledges an input or decides
 * that a chunk is caught up. Server thread only, and the child's agent drives one per level from its tick tail.
 */
public final class SubServerCycleDriver {
	/** The input watermark this child has applied for a chunk, which the projection must be told. */
	public interface AppliedInputs {
		OptionalLong appliedFor(ChunkPos chunk);
	}

	/** One cycle this driver emitted: its sequence, the frontiers it advertised and the records it carried. */
	public record Produced(long sequence, Map<History, Frontier> frontiers, Map<Target, Change> records) {
		public Produced {
			if (sequence < 1) throw new IllegalArgumentException("invalid cycle sequence");
			frontiers = Map.copyOf(frontiers);
			records = Map.copyOf(records);
		}
	}

	/** The producing source this driver drives, so a test can supply outputs without a live level. */
	interface Source {
		Object begin(LevelChunk chunk, ChunkCatchUp.Scope scope, BlockPos selected, ChunkCatchUp.Boundary first,
				BooleanSupplier current);

		Optional<ResidentChunkSourceDriver.Output> onTail(Object attempt, long logical,
				List<? extends Entity> entities);

		void retire(Object attempt);

		/** Whether the level still holds this chunk, which is the one thing a capture can be taken from. */
		boolean resident(ChunkPos chunk);
	}

	private record Tracked(Object attempt, ChunkCatchUp.Scope scope, History history, Chunk chunk) { }

	private final Source source;
	private final HeartbeatEmitter emitter;
	private final AppliedInputs applied;
	private final SubServerChunkVersions versions;
	private final Map<ChunkPos, Tracked> tracked = new LinkedHashMap<>();
	private final Map<History, Frontier> frontiers = new LinkedHashMap<>();
	/**
	 * The logical tick each tracked chunk's own track is waiting for next. A capture advances the track's boundary even
	 * when the tail it was taken in never emits - one chunk of the unit refused, the collect came back empty, the
	 * emitter declined - so a driver that asked every chunk for the history frontier's tick plus one would ask the
	 * chunks it had already captured for a tick their track has left behind, be refused, drop them, and cascade until
	 * the child published no cycle at all. This is that number, kept per chunk beside the track that owns it.
	 */
	private final Map<ChunkPos, Long> nextTick = new LinkedHashMap<>();
	/**
	 * Chunks whose own track refused their content this tail - the anchored slot no longer holds the plain state the
	 * track was started on. docs/delta-sync.md's recovery is a complete fresh baseline at a known tick, which only the
	 * caller can take: the driver has no level and no way to ask the real server for a snapshot.
	 */
	private final List<Refused> refusedContent = new ArrayList<>();

	/** A chunk whose track refused its content, with the generation that track ran under. */
	public record Refused(ChunkPos chunk, long generation) { }

	/** A driver producing from one child level. */
	public static SubServerCycleDriver forLevel(ServerLevel level, CanonicalReader.Limits limits,
			SubServerChunkRandoms randoms, HeartbeatEmitter emitter, AppliedInputs applied,
			SubServerChunkVersions versions) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(limits, "limits");
		return new SubServerCycleDriver(new StagingSource(level, limits, randoms), emitter, applied, versions);
	}

	SubServerCycleDriver(Source source, HeartbeatEmitter emitter, AppliedInputs applied,
			SubServerChunkVersions versions) {
		this.source = source;
		this.emitter = emitter;
		this.applied = Objects.requireNonNull(applied, "applied");
		this.versions = Objects.requireNonNull(versions, "versions");
	}

	/**
	 * Start producing this chunk from the boundary an install anchored it to. The caller supplies the scope, the slot
	 * the install selected, that boundary and the logical history it belongs to.
	 *
	 * <p>The first capture is taken here rather than on the next tail: it is the baseline verified against the level,
	 * and a tail that had to produce it would leave every other tracked chunk without a row for that tick.
	 *
	 * @return whether the chunk is now tracked; a baseline the source refuses leaves it untracked
	 */
	public boolean track(LevelChunk chunk, ChunkCatchUp.Scope scope, BlockPos selected, ChunkCatchUp.Boundary first,
			History history, List<? extends Entity> entities) {
		Objects.requireNonNull(scope, "scope");
		Objects.requireNonNull(history, "history");
		Objects.requireNonNull(entities, "entities");
		retire(scope.position());
		Object attempt = source.begin(chunk, scope, selected, first, () -> true);
		Optional<ResidentChunkSourceDriver.Output> baseline;
		try {
			baseline = source.onTail(attempt, first.completedTick(), entities);
		} catch (ResidentChunkSourceTrack.CaptureUnavailable unreadable) {
			// A chunk whose own state cannot be read is refused here the way the sync path refuses the same throw with a
			// warning, instead of being thrown through the child's tick loop, which ends the child and every link after
			// it with "no child link". The cost is the session, not the unit: nothing is tracked, so no cycle of this
			// session can name the frontier the real server installed, and CompletedCycles refuses every later cycle of
			// it as another scope - every unit the session owns stops being simulated until disconnect_timeout_ticks
			// reclaims them all.
			CoWorldLog.warn("[subserver] chunk capture failed chunk={} reason={}",
				scope.position().x() + "," + scope.position().z(), unreadable.getMessage());
			source.retire(attempt);
			return false;
		}
		if (baseline.isEmpty() || !(baseline.get() instanceof ResidentChunkSourceDriver.Baseline)) {
			source.retire(attempt);
			return false;
		}
		var target = new Chunk(scope.dimension().toString(), scope.position().x(), scope.position().z());
		tracked.put(scope.position(), new Tracked(attempt, scope, history, target));
		nextTick.put(scope.position(), first.completedTick() + 1);
		frontiers.put(history, new Frontier(scope.generation(), first.completedTick(),
			Map.of(target, new CompletedCycles.Boundary(first.version(), applied(applied, scope.position()))),
			Set.of()));
		// A track started from an install or a fresh baseline moves the frontier without a cycle, and the producer has
		// to stand on it for the next tick to be emitted rather than refused as a stale offer.
		emitter.adopt(frontiers);
		return true;
	}

	/**
	 * One completed tick over every tracked chunk.
	 *
	 * @param entities the eligible entities of one chunk, which the caller supplies per chunk
	 * @param realTick the latest authoritative server tick, for the resend history's age
	 * @return the cycle to send, or empty when nothing is tracked, when a chunk could not produce its row, or when the
	 * 	envelope refused the cycle
	 */
	public Optional<Produced> tail(Function<ChunkPos, List<? extends Entity>> entities, long realTick) {
		Objects.requireNonNull(entities, "entities");
		if (tracked.isEmpty()) return Optional.empty();
		var rows = new ArrayList<ResidentOutputCycleFacts.Facts>();
		var records = new ArrayList<Change>();
		var lost = new ArrayList<ChunkPos>();
		var captured = new ArrayList<Captured>();
		var unloaded = new ArrayList<ChunkPos>();
		for (var entry : tracked.entrySet()) {
			var track = entry.getValue();
			long logical = nextTick.getOrDefault(entry.getKey(), frontiers.get(track.history()).tick() + 1);
			var chunkEntities = entities.apply(entry.getKey());
			Optional<ResidentChunkSourceDriver.Output> output;
			try {
				output = source.onTail(track.attempt(), logical, chunkEntities);
			} catch (IllegalArgumentException | ResidentChunkSourceTrack.SourceExpired
					| ResidentChunkSourceTrack.CaptureUnavailable refused) {
				if (!source.resident(entry.getKey())) {
					// A chunk the level no longer holds cannot be captured at all. It is dropped - the client sends it
					// again if it is ever needed - and the cycle the rest of the unit produces goes out without it.
					// Counting it as a lost row stopped every cycle for as long as one view chunk the player had walked
					// away from stayed unloaded, which is a child that owns a unit and never simulates it.
					CoWorldLog.info("[subserver] cycle capture dropped chunk={} reason={}",
						entry.getKey().x() + "," + entry.getKey().z(), refused.getMessage());
					unloaded.add(entry.getKey());
					continue;
				}
				// The source track proves its own preconditions at every capture and throws when one fails - the chunk
				// changed outside the slot the install selected, its sub-tick counter regressed, the authority the
				// capture was started under expired because the unit changed hands mid-tail, or the chunk's own state
				// could not be read at all, which is the adapter meeting a brain behavior it has no mapping for. That
				// is a refusal of this chunk's row, not a reason to end the child's tick loop: a throw from here ends the
				// child, and every link after it fails with "no child link", which is how a one-chunk refusal became the
				// longest stall of the night. It takes the same path as a row the source could not produce, and the
				// line names the reason the track gave.
				CoWorldLog.info("[subserver] cycle capture refused chunk={} reason={}",
					entry.getKey().x() + "," + entry.getKey().z(), refused.getMessage());
				refusedContent.add(new Refused(entry.getKey(), track.scope().generation()));
				output = Optional.empty();
			}
			if (output.isEmpty()) {
				lost.add(entry.getKey());
				continue;
			}
			// The track's boundary moved with this capture whether or not this tail ever emits, so the next tick this
			// chunk is asked for is the one after it, not the one after a frontier that only moves on a cycle.
			nextTick.put(entry.getKey(), logical + 1);
			var facts = ResidentOutputCycleFacts.projectAccepted(output.get(), track.scope(), track.history(),
				track.chunk(), frontiers, applied.appliedFor(entry.getKey()));
			if (facts.isEmpty()) {
				lost.add(entry.getKey());
				continue;
			}
			if (output.get() instanceof ResidentChunkSourceDriver.Changed changed) {
				records.add(ResidentChangeRecord.record(changed.change()));
			}
			rows.add(facts.get());
			captured.add(new Captured(track.history(), facts.get(), logical));
		}
		for (ChunkPos chunk : unloaded) {
			retire(chunk);
		}
		if (!lost.isEmpty()) {
			// A chunk that cannot produce its row cannot be advertised as having completed this tick, and a frontier
			// that skips a chunk this child still holds would be a false progress claim. Stop emitting; the session
			// then ages out and the real server reclaims.
			for (ChunkPos chunk : lost) {
				// The same path a caller's retirement takes, so the frontier a lost chunk was named in goes with it: a
				// frontier that still names a chunk nothing tracks is a seed the next tail cannot project a cycle from.
				retire(chunk);
			}
			// The chunks this tail did capture are a tick ahead of the frontier the cycle never moved. A frontier left
			// behind refuses them on the next tail - 'missed the exact next completed tick' - retires them, abandons
			// again, and cascades until the unit publishes nothing, so the captures that happened are recorded here
			// even though nothing was emitted for them.
			keepCaptured(captured);
			return Optional.empty();
		}
		var collected = FixedChunkCycleFacts.collect(FixedChunkCycleFacts.ScopeState.FIXED_ACTIVE, frontiers, rows);
		if (collected.isEmpty()) {
			keepCaptured(captured);
			return Optional.empty();
		}
		var emitted = emitter.emit(FixedChunkCycleFacts.ScopeState.FIXED_ACTIVE, frontiers, rows, records, 0L,
			realTick);
		if (emitted.isEmpty()) {
			keepCaptured(captured);
			return Optional.empty();
		}
		frontiers.clear();
		frontiers.putAll(collected.get().frontiers());
		var produced = new Produced(emitted.get().sequence(), collected.get().frontiers(), byTarget(records));
		noteProduced(produced);
		return Optional.of(produced);
	}

	/**
	 * Records the boundary each produced chunk reached in the cycle just emitted, so the produced boundary moves with
	 * production rather than staying at the anchor: without it the stale check accepts a snapshot older than the state
	 * this child already produced and re-baselines the chunk backwards, and the frontier the child then advertises goes
	 * backwards too, which the real server refuses. The install anchor is deliberately left alone, because a stop reply
	 * compares a produced tick with it to tell a produced cycle from an anchored one.
	 *
	 * <p>One {@link Identifier} per frontier rather than one per chunk: every chunk of a frontier is in that frontier's
	 * own dimension, which the history already names, so only the position is read per chunk.
	 */
	private void noteProduced(Produced cycle) {
		for (var entry : cycle.frontiers().entrySet()) {
			var frontier = entry.getValue();
			var dimension = Identifier.parse(entry.getKey().dimension());
			for (var chunk : frontier.chunks().entrySet()) {
				var target = chunk.getKey();
				versions.produced(dimension, new ChunkPos(target.x(), target.z()), frontier.tick(),
					chunk.getValue().version());
			}
		}
	}

	/** Stop producing this chunk; the caller has decided it no longer owns it or it needs a fresh baseline. */
	public void retire(ChunkPos chunk) {
		var track = tracked.remove(Objects.requireNonNull(chunk, "chunk"));
		nextTick.remove(chunk);
		if (track == null) return;
		source.retire(track.attempt());
		// The frontier belongs to the history, not to the chunk: the other chunks of a unit keep producing on it, and a
		// tail that found it missing would fail on the whole dimension. It goes only when nothing still uses it.
		boolean stillUsed = false;
		for (var other : tracked.values()) {
			if (other.history().equals(track.history())) {
				stillUsed = true;
				break;
			}
		}
		if (!stillUsed) {
			frontiers.remove(track.history());
			// A retired chunk takes its frontier with it, and the producer still holds the one the last cycle carried:
			// hand the new one in so the next tick is a cycle rather than a stale offer.
			emitter.adopt(frontiers);
		}
	}

	/** One chunk's row this tail took, and the logical tick it was taken at. */
	private record Captured(History history, ResidentOutputCycleFacts.Facts facts, long logical) { }

	/**
	 * Record the rows this tail captured but could not emit. The frontier is what the next tail's projection is checked
	 * against, and a capture has already moved that chunk's track: leaving the frontier at the last emitted tick makes
	 * every chunk of the abandoned tail a tick ahead of it, which the next tail refuses and retires.
	 */
	private void keepCaptured(List<Captured> captured) {
		for (var row : captured) {
			advanceFrontier(row.history(), row.facts(), row.logical());
		}
		// The producer holds the frontier of the last cycle it emitted and refuses a cycle offered from any other, so
		// the frontier this abandoned tail moved to has to be handed in: without it the first abandoned tick of a
		// session leaves every later cycle refused as a stale offer, and a child that owns a unit publishes one cycle
		// and then nothing at all.
		emitter.adopt(frontiers);
	}

	/** Move one history's frontier to the boundary this tail captured for one of its chunks. */
	private void advanceFrontier(History history, ResidentOutputCycleFacts.Facts facts, long logical) {
		var existing = frontiers.get(history);
		var chunks = new LinkedHashMap<Chunk, CompletedCycles.Boundary>();
		if (existing != null) chunks.putAll(existing.chunks());
		chunks.put(facts.chunk(), facts.boundary());
		frontiers.put(history, new Frontier(facts.generation(), logical, chunks,
			existing == null ? Set.of() : existing.entityGroups()));
	}

	/** The chunks whose content their own track refused since the last call, each of which needs a fresh baseline. */
	public List<Refused> takeContentRefusals() {
		var taken = List.copyOf(refusedContent);
		refusedContent.clear();
		return taken;
	}

	/** Whether this driver is already producing one chunk. */
	public boolean tracks(ChunkPos chunk) {
		return tracked.containsKey(chunk);
	}

	/**
	 * The generation the track of one chunk runs at, or empty when nothing tracks it. A track's authority is the
	 * generation it was started under, and a capture is refused once the unit is held at a newer one, so a caller that
	 * takes a unit over has to know whether the track it finds is the one it would start.
	 */
	public java.util.OptionalLong trackedGeneration(ChunkPos chunk) {
		var track = tracked.get(chunk);
		return track == null ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(track.scope().generation());
	}

	/** How many chunks this driver is producing. */
	public int trackedCount() {
		return tracked.size();
	}

	/**
	 * The boundary this driver last advertised for one chunk: the completed tick it reported and the version that tick
	 * carried. Empty when this driver does not track the chunk, which is a chunk this child does not produce.
	 */
	public Optional<SubServerChunkVersions.Boundary> completed(Identifier dimension, ChunkPos position) {
		if (dimension == null || position == null) return Optional.empty();
		for (var entry : frontiers.entrySet()) {
			if (!entry.getKey().dimension().equals(dimension.toString())) continue;
			var boundary = entry.getValue().chunks().get(new CompletedCycles.Chunk(dimension.toString(),
				position.x(), position.z()));
			if (boundary != null) {
				return Optional.of(new SubServerChunkVersions.Boundary(entry.getValue().tick(), boundary.version()));
			}
		}
		return Optional.empty();
	}

	/** The frontiers this driver last emitted, which the next tick's projection is checked against. */
	public Map<History, Frontier> frontiers() {
		return Map.copyOf(frontiers);
	}

	private static long applied(AppliedInputs applied, ChunkPos chunk) {
		return applied.appliedFor(chunk).orElse(0L);
	}

	private static Map<Target, Change> byTarget(List<Change> records) {
		var byTarget = new LinkedHashMap<Target, Change>();
		for (Change record : records) {
			byTarget.put(record.target(), record);
		}
		return byTarget;
	}

	/** The production source: one restricted track per chunk, driven through the staging that owns the tail rules. */
	private static final class StagingSource implements Source {
		/**
		 * One staging per chunk, because a staging holds exactly one active attempt: a single one for the level meant
		 * that starting a second chunk's track retired the first chunk's attempt, so every chunk but the newest was
		 * refused at its next capture with "native source authority or eligibility expired" and dropped. A unit of
		 * four members then produced one cycle and stopped.
		 */
		private final Map<ChunkPos, ResidentChunkSourceOutputStaging> stagings = new java.util.HashMap<>();
		private final ServerLevel level;
		private final CanonicalReader.Limits limits;
		private final SubServerChunkRandoms randoms;
		private final Identifier dimension;

		/** One chunk's staging attempt, so a tail reaches the staging that owns it. */
		private record Active(ChunkPos chunk, ResidentChunkSourceDriver.Attempt attempt) { }

		StagingSource(ServerLevel level, CanonicalReader.Limits limits, SubServerChunkRandoms randoms) {
			this.level = level;
			this.limits = limits;
			this.randoms = randoms;
			this.dimension = level.dimension().identifier();
		}

		@Override
		public Object begin(LevelChunk chunk, ChunkCatchUp.Scope scope, BlockPos selected, ChunkCatchUp.Boundary first,
				BooleanSupplier current) {
			var perChunk = stagings.computeIfAbsent(chunk.getPos(),
				position -> new ResidentChunkSourceOutputStaging(level, limits));
			return new Active(chunk.getPos(),
				perChunk.begin(chunk, scope, selected, first, randoms.partitions(dimension), current));
		}

		@Override
		public Optional<ResidentChunkSourceDriver.Output> onTail(Object attempt, long logical,
				List<? extends Entity> entities) {
			var active = (Active) attempt;
			var perChunk = stagings.get(active.chunk());
			return perChunk == null ? Optional.empty() : perChunk.onTail(active.attempt(), logical, entities);
		}

		@Override
		public void retire(Object attempt) {
			var active = (Active) attempt;
			var perChunk = stagings.remove(active.chunk());
			if (perChunk != null) perChunk.retire(active.attempt());
		}

		@Override
		public boolean resident(ChunkPos chunk) {
			return level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) != null;
		}
	}
}
