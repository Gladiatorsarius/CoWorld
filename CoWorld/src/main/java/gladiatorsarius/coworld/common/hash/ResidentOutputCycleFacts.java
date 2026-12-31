package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Changed;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.CheckedUnchanged;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Output;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/** Detached validation of one resident chunk's proposed contribution, not a whole frontier or cycle. */
public final class ResidentOutputCycleFacts {
	private ResidentOutputCycleFacts() {}

	/** One candidate frontier row and its inventory contribution. This value conveys no authority. */
	public record Facts(History history, Chunk chunk, long generation, long tick, Boundary boundary, boolean changed) {
		public Optional<Chunk> inventoryEntry() {
			return changed ? Optional.of(chunk) : Optional.empty();
		}
	}

	/**
	 * Caller must serialize against attempt replacement and scope changes, and establish that this exact
	 * output was returned by staging after acceptance for the current attempt. The public output values
	 * do not prove that provenance. Caller binds that attempt and its exact scope to the selected current,
	 * active history/target in the trusted previous frontiers, and attests the watermark actually applied
	 * through this output's tail for that binding. Neither the baseline ID nor the watermark proves lineage.
	 * This projection only covers histories whose logical tick is caller-proven to use the same values as
	 * the native completed tick; it does not infer alignment or translate clocks. Empty is a refusal.
	 * No baseline, heartbeat, header, encoded record, final marker, installation or acknowledgment is produced.
	 */
	public static Optional<Facts> projectAccepted(Output output, ChunkCatchUp.Scope expectedScope, History history,
			Chunk chunk, Map<History, Frontier> previous, OptionalLong appliedInput) {
		if (expectedScope == null || history == null || chunk == null || previous == null || appliedInput == null
			|| !history.dimension().equals(chunk.dimension()) || !expectedScope.dimension().toString().equals(chunk.dimension())
			|| expectedScope.position().x() != chunk.x() || expectedScope.position().z() != chunk.z()) return Optional.empty();
		var priorFrontier = previous.get(history);
		if (priorFrontier == null || priorFrontier.generation() != expectedScope.generation()) return Optional.empty();
		var prior = priorFrontier.chunks().get(chunk);
		long watermark = appliedInput.orElse(-1);
		if (prior == null || watermark < prior.lastAppliedInput()) return Optional.empty();

		ChunkCatchUp.Boundary result;
		boolean changed;
		if (output instanceof CheckedUnchanged checked) {
			result = checked.boundary();
			if (!expectedScope.equals(checked.scope()) || result == null || result.version() != prior.version()) {
				return Optional.empty();
			}
			changed = false;
		} else if (output instanceof Changed update && update.change() != null) {
			var change = update.change();
			var delta = change.metadata();
			result = delta.result();
			if (!expectedScope.equals(delta.scope()) || delta.baseVersion() != prior.version()
				|| result.version() - prior.version() != 1) return Optional.empty();
			// A record is this chunk's whole change set for the tick, so every slot it names has to belong to it.
			for (var slot : change.slots()) {
				if (!BlockEventCapture.inChunk(slot.position(), chunk.x(), chunk.z())) return Optional.empty();
			}
			changed = true;
		} else {
			return Optional.empty();
		}
		// These tick and version operands are nonnegative, so their differences cannot overflow.
		if (result.completedTick() - priorFrontier.tick() != 1) return Optional.empty();
		return Optional.of(new Facts(history, chunk, expectedScope.generation(), result.completedTick(),
			new Boundary(result.version(), watermark), changed));
	}
}
