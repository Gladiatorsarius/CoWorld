package gladiatorsarius.coworld.common.cyclesync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Header;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;
import gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts;
import gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.ScopeState;
import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts.Facts;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Assemble detached candidate bytes for a caller-certified fixed active chunk-only cycle. */
public final class FixedChunkCycleEnvelope {
	private FixedChunkCycleEnvelope() {}

	/**
	 * The caller certifies the exact prior scope, the accepted rows and each record's opaque payload
	 * as coming from the same cycle, keeps the inputs stable and serializes against scope changes.
	 * It supplies the sequence and binds the output to the correct session; this method cannot establish
	 * provenance, producer completeness, live progress, authority, delivery or installation.
	 * Invalid scope, rows, records, sequence or codec limits refuse the entire candidate.
	 */
	public static byte[] encode(CycleEnvelopeCodec codec, long sequence, ScopeState state,
			Map<History, Frontier> previous, List<Facts> rows, List<Change> changes) {
		if (codec == null || sequence < 1 || changes == null) throw new IllegalArgumentException("invalid cycle inputs");
		var candidate = FixedChunkCycleFacts.collect(state, previous, rows)
			.orElseThrow(() -> new IllegalArgumentException("invalid fixed chunk cycle facts"));
		var inventory = candidate.changedChunks();
		if (changes.size() != inventory.size()) throw new IllegalArgumentException("wrong cycle record count");

		var records = new HashMap<Target, Change>();
		for (var change : changes) {
			if (change == null || !inventory.contains(change.target()) || records.putIfAbsent(change.target(), change) != null) {
				throw new IllegalArgumentException("unexpected or duplicate cycle record target");
			}
		}
		// Equal counts, membership and uniqueness above ensure every changed row has one record.
		for (var row : rows) {
			if (!row.changed()) continue;
			var change = records.get(row.chunk());
			long priorVersion = previous.get(row.history()).chunks().get(row.chunk()).version();
			if (change.generation() != row.generation() || change.tick() != row.tick()
				|| change.baseVersion().orElse(-1) != priorVersion) {
				throw new IllegalArgumentException("cycle record does not match its chunk boundary");
			}
		}
		// Only bytes escape. The codec computes the actual header frame size, not this encode-only placeholder.
		return codec.encode(new Header(sequence, candidate.frontiers(), inventory, 1), records);
	}
}
