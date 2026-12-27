package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CycleResendHistory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * One producing simulator's retained complete cycles, indexed by the chunk versions those cycles produced, so a
 * version-range resend request is answered from retained bytes or refused in favour of a complete fresh snapshot.
 * Use on the sub-server's simulation thread; the caller serializes cycles, retention and resend answers with
 * ownership changes and keeps the accepted session stable.
 *
 * <p>{@link CycleResendHistory} keeps the exact batch bytes under both documented limits, tick age and bytes. This
 * class adds only the lookup a resend request needs: the real server asks for the versions after the one it last
 * installed, not for cycle sequence numbers it never saw. A cycle's changed chunks each advance their version by
 * exactly one, so one chunk version names one retained cycle. The answer is the whole inclusive cycle range that
 * carries those versions, including cycles in between that changed nothing, because the receiver's own admission
 * needs every cycle in a range to step its frontiers. An empty answer is the caller's instruction to send a
 * snapshot; nothing here changes batch bytes, re-encodes them, invents a version or declares a chunk caught up.
 *
 * <p>The index drops cycles the history no longer holds, oldest first, whenever this class is used. A batch the
 * history refused is never indexed: a batch over the byte bound cannot be resent, exactly as the configuration
 * rules say.
 */
public final class ResendHistory {
	private final CycleResendHistory history;
	// Oldest first. A cycle that changed nothing keeps an entry with no produced version, so it still answers.
	private final TreeMap<Long, Map<Chunk, Long>> produced = new TreeMap<>();

	public ResendHistory(long maxAgeTicks, long maxBytes) {
		this(new CycleResendHistory(maxAgeTicks, maxBytes));
	}

	/** Take over an existing producing session's history, keeping the batches it already retained. */
	public ResendHistory(CycleResendHistory history) {
		this.history = Objects.requireNonNull(history, "history");
	}

	/**
	 * Index one complete cycle by the version it produced for each changed chunk, then retain its exact bytes.
	 * {@code producedVersions} names exactly the chunks this cycle changed, with the boundary version the caller
	 * already published for them; a cycle that changed no chunk passes an empty map and is still indexed as a
	 * cycle. Returns whether the history kept the batch; a refused batch is not indexed.
	 */
	public boolean retain(long sequence, Map<Chunk, Long> producedVersions, byte[] encoded, long accountedBytes, long realTick) {
		Objects.requireNonNull(producedVersions, "producedVersions");
		Objects.requireNonNull(encoded, "encoded");
		for (var entry : producedVersions.entrySet()) {
			if (entry.getKey() == null || entry.getValue() == null || entry.getValue() < 1) {
				throw new IllegalArgumentException("invalid produced chunk version");
			}
		}
		advanceClock(realTick);
		boolean retained = history.retain(sequence, encoded, accountedBytes, realTick);
		if (retained) produced.put(sequence, Map.copyOf(producedVersions));
		return retained;
	}

	/**
	 * The retained cycles carrying this chunk's versions after {@code afterVersion} through {@code throughVersion},
	 * in cycle order, or empty for a snapshot. A version this producer never produced, or a cycle the history no
	 * longer holds anywhere in the range, falls back to a snapshot rather than a partial replay.
	 */
	public Optional<List<CycleResendHistory.Batch>> resend(Chunk chunk, long afterVersion, long throughVersion, long realTick) {
		Objects.requireNonNull(chunk, "chunk");
		if (afterVersion < 0 || throughVersion <= afterVersion) throw new IllegalArgumentException("invalid version range");
		advanceClock(realTick);
		long needed = throughVersion - afterVersion;
		if (needed > produced.size()) return Optional.empty();
		var sequences = new HashMap<Long, Long>();
		for (var entry : produced.entrySet()) {
			Long version = entry.getValue().get(chunk);
			if (version == null || version <= afterVersion || version > throughVersion) continue;
			sequences.put(version, entry.getKey());
		}
		if (sequences.size() != needed) return Optional.empty();
		long first = Long.MAX_VALUE;
		long last = Long.MIN_VALUE;
		for (long sequence : sequences.values()) {
			first = Math.min(first, sequence);
			last = Math.max(last, sequence);
		}
		return history.resend(first, last, realTick);
	}

	/** Pass the latest observed authoritative real-server tick; a stale announcement cannot rewind retained age. */
	public void advanceClock(long realTick) {
		history.advanceClock(realTick);
		prune();
	}

	/** Cycles this index still names, all of them retained by the history. */
	public int indexedCycles() {
		return produced.size();
	}

	// Eviction is oldest-first, so only a missing head prefix can be dropped without a full scan.
	private void prune() {
		while (!produced.isEmpty() && history.resend(produced.firstKey(), produced.firstKey(), 0).isEmpty()) {
			produced.pollFirstEntry();
		}
	}
}
