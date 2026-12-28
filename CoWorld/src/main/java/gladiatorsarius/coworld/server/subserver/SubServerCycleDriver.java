package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.client.deltasync.HeartbeatEmitter;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceOutputStaging;
import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.core.BlockPos;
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
import java.util.UUID;

/**
 * The child's producing side per completed tick: one restricted source per owned chunk, the facts it reports, and one
 * heartbeat for the tick.
 *
 * <p>docs/delta-sync.md asks for exactly one heartbeat per completed cycle, carrying that cycle's changed records when
 * it has any and sent alone when it does not. This class drives the pieces that already exist: a tracked chunk's tail
 * goes through {@link ResidentChunkSourceOutputStaging}, is projected to facts by
 * {@link ResidentOutputCycleFacts#projectAccepted} against the frontiers this driver last emitted and the input
 * watermark the caller attests, and the tick is emitted through {@link HeartbeatEmitter}.
 *
 * <p>What it will not do is report a change it cannot carry. A tick in which any tracked chunk reports a change is
 * refused here rather than emitted as a heartbeat with no records, because that would claim the chunk did not change
 * when it did. The record encoder is the missing piece, and this class refuses instead of faking an inventory. A tick
 * in which every tracked chunk is checked-and-unchanged emits the liveness heartbeat the docs allow.
 *
 * <p>A chunk whose tail is missing, whose projection is refused or whose staging retires stops being tracked and the
 * caller needs a fresh baseline for it. Nothing here captures a chunk on its own, installs anything, acknowledges an
 * input or decides that a chunk is caught up. Server thread only, and no production caller constructs one yet.
 */
public final class SubServerCycleDriver {
	/** The input watermark this child has applied for a chunk, which the projection must be told. */
	public interface AppliedInputs {
		OptionalLong appliedFor(ChunkPos chunk);
	}

	private record Tracked(ResidentChunkSourceDriver.Attempt attempt, ChunkCatchUp.Scope scope,
		CompletedCycles.History history, CompletedCycles.Chunk chunk) { }

	private final ResidentChunkSourceOutputStaging staging;
	private final SubServerChunkRandoms randoms;
	private final HeartbeatEmitter emitter;
	private final AppliedInputs applied;
	private final Map<ChunkPos, Tracked> tracked = new LinkedHashMap<>();
	private final Map<CompletedCycles.History, CompletedCycles.Frontier> frontiers = new LinkedHashMap<>();

	/** A driver producing from one child level. */
	public static SubServerCycleDriver forLevel(ServerLevel level, CanonicalReader.Limits limits,
			SubServerChunkRandoms randoms, HeartbeatEmitter emitter, AppliedInputs applied) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(limits, "limits");
		return new SubServerCycleDriver(new ResidentChunkSourceOutputStaging(level, limits), randoms, emitter,
			applied);
	}

	SubServerCycleDriver(ResidentChunkSourceOutputStaging staging, SubServerChunkRandoms randoms,
			HeartbeatEmitter emitter, AppliedInputs applied) {
		this.staging = staging;
		this.randoms = randoms;
		this.emitter = emitter;
		this.applied = Objects.requireNonNull(applied, "applied");
	}

	/**
	 * Start producing this chunk from the boundary it was installed at. The caller supplies the scope, the selected
	 * slot the install anchored it to, that boundary and the logical history it belongs to.
	 */
	public void track(LevelChunk chunk, ChunkCatchUp.Scope scope, BlockPos selected, ChunkCatchUp.Boundary first,
			CompletedCycles.History history) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(scope, "scope");
		Objects.requireNonNull(history, "history");
		var attempt = staging.begin(chunk, scope, selected, first, randoms.partitions(), () -> true);
		tracked.put(scope.position(), new Tracked(attempt, scope, history,
			new CompletedCycles.Chunk(scope.dimension().toString(), scope.position().x(), scope.position().z())));
	}

	/**
	 * One completed tick over every tracked chunk.
	 *
	 * @return the heartbeat frame to send, or empty when nothing is tracked, when a chunk changed (no record encoder
	 * 	yet) or when the tick produced no liveness to report
	 */
	public Optional<byte[]> tail(long realTick, List<? extends Entity> entities) {
		Objects.requireNonNull(entities, "entities");
		if (tracked.isEmpty()) return Optional.empty();
		var rows = new ArrayList<ResidentOutputCycleFacts.Facts>();
		var lost = new ArrayList<ChunkPos>();
		boolean changed = false;
		for (var entry : tracked.entrySet()) {
			var track = entry.getValue();
			var output = staging.onTail(track.attempt(), entities);
			if (output.isEmpty()) {
				lost.add(entry.getKey());
				continue;
			}
			var facts = ResidentOutputCycleFacts.projectAccepted(output.get(), track.scope(), track.history(),
				track.chunk(), frontiers, applied.appliedFor(entry.getKey()));
			if (facts.isEmpty()) {
				lost.add(entry.getKey());
				continue;
			}
			changed |= facts.get().changed();
			rows.add(facts.get());
		}
		for (ChunkPos chunk : lost) {
			var track = tracked.remove(chunk);
			if (track != null) staging.retire(track.attempt());
		}
		if (changed) return Optional.empty();
		var collected = gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.collect(
			gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.ScopeState.FIXED_ACTIVE, frontiers, rows);
		if (collected.isEmpty()) return Optional.empty();
		var emitted = emitter.emit(gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.ScopeState.FIXED_ACTIVE,
			frontiers, rows, List.of(), 0L, realTick);
		if (emitted.isEmpty()) return Optional.empty();
		frontiers.clear();
		frontiers.putAll(collected.get().frontiers());
		return Optional.of(emitted.get().encoded());
	}

	/** Stop producing this chunk; the caller has decided it no longer owns it or it needs a fresh baseline. */
	public void retire(ChunkPos chunk) {
		var track = tracked.remove(Objects.requireNonNull(chunk, "chunk"));
		if (track != null) staging.retire(track.attempt());
	}

	/** How many chunks this driver is producing. */
	public int trackedCount() {
		return tracked.size();
	}

	/** The frontiers this driver last emitted, which the next tick's projection is checked against. */
	public Map<CompletedCycles.History, CompletedCycles.Frontier> frontiers() {
		return Map.copyOf(frontiers);
	}
}
