package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts.Facts;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Detached candidate frontiers for a declared fixed active chunk-only scope. */
public final class FixedChunkCycleFacts {
	private FixedChunkCycleFacts() {}

	/** The caller reports the state of the whole declared scope, not just the supplied rows. */
	public enum ScopeState { FIXED_ACTIVE, PAUSED, CHANGING }

	public record Result(Map<History, Frontier> frontiers, Set<Chunk> changedChunks) {
		public Result {
			frontiers = Map.copyOf(frontiers);
			changedChunks = Set.copyOf(changedChunks);
		}
	}

	/**
	 * Caller certifies that {@code previous} is the exact previous frontier of this fixed active scope,
	 * and that each row came from its own accepted output projected for that prior frontier and cycle.
	 * Keep the inputs stable during collection and serialize against pausing or replacing the scope.
	 * Public facts and this result do not prove provenance, authority or producer completeness.
	 * Empty refuses the whole set. No payload, header, sequence, final marker or live effect is produced.
	 */
	public static Optional<Result> collect(ScopeState state, Map<History, Frontier> previous, List<Facts> rows) {
		if (state != ScopeState.FIXED_ACTIVE || previous == null || previous.isEmpty() || rows == null) {
			return Optional.empty();
		}
		var byChunk = new HashMap<Chunk, Facts>();
		for (var row : rows) {
			if (row == null || row.chunk() == null || byChunk.putIfAbsent(row.chunk(), row) != null) return Optional.empty();
		}

		var next = new HashMap<History, Frontier>();
		var changed = new HashSet<Chunk>();
		for (var entry : previous.entrySet()) {
			var history = entry.getKey();
			var before = entry.getValue();
			if (history == null || before == null || !before.entityGroups().isEmpty() || before.tick() == Long.MAX_VALUE) {
				return Optional.empty();
			}
			long tick = before.tick() + 1;
			var chunks = new HashMap<Chunk, Boundary>();
			for (var prior : before.chunks().entrySet()) {
				var chunk = prior.getKey();
				var row = byChunk.remove(chunk);
				if (row == null || !history.dimension().equals(chunk.dimension()) || !history.equals(row.history())
					|| row.generation() != before.generation() || row.tick() != tick) return Optional.empty();
				var boundary = row.boundary();
				var old = prior.getValue();
				// Versions are nonnegative; their difference cannot overflow.
				if (boundary == null || boundary.lastAppliedInput() < old.lastAppliedInput()
					|| boundary.version() - old.version() != (row.changed() ? 1 : 0)) return Optional.empty();
				chunks.put(chunk, boundary);
				if (row.changed()) changed.add(chunk);
			}
			next.put(history, new Frontier(before.generation(), tick, chunks, Set.of()));
		}
		return byChunk.isEmpty() ? Optional.of(new Result(next, changed)) : Optional.empty();
	}
}
