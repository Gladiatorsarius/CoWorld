package gladiatorsarius.coworld.common.cyclesync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.ScopeState;
import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts.Facts;

import java.util.List;
import java.util.Map;

/** Assemble one detached fixed active chunk-only cycle and retain those exact bytes for resend. */
public final class FixedChunkCycleRetention {
	private FixedChunkCycleRetention() {}

	/** The exact candidate bytes and whether the resend history now holds them for a later replay. */
	public record Result(byte[] encoded, boolean retained) {
		// The assembler's fresh array is the only reference, so this record owns it until an accessor copies.
		@Override
		public byte[] encoded() {
			return encoded.clone();
		}
	}

	/**
	 * Assembles exactly as {@link FixedChunkCycleEnvelope#encode} does, then retains those same bytes with the
	 * caller's nonnegative bookkeeping cost added to their actual length. The caller still certifies the scope,
	 * rows, record payloads and sequence, keeps the inputs stable, serializes against scope changes and passes
	 * the latest observed authoritative real-server tick. A refused assembly throws before the history, its
	 * expiry clock or its sequence are touched. A batch the history does not keep is still returned with
	 * {@code retained} false, so the caller cannot mistake it for a replayable one; no retry or extra cursor is
	 * invented here. This is not a live send, a sequence allocation, a producer-completeness proof or authority.
	 */
	public static Result assembleAndRetain(CycleEnvelopeCodec codec, long sequence, ScopeState state,
			Map<History, Frontier> previous, List<Facts> rows, List<Change> changes,
			CycleResendHistory history, long bookkeepingBytes, long realTick) {
		if (history == null) throw new IllegalArgumentException("missing resend history");
		if (bookkeepingBytes < 0) throw new IllegalArgumentException("negative resend bookkeeping cost");
		if (realTick < 0) throw new IllegalArgumentException("negative server tick");
		byte[] encoded = FixedChunkCycleEnvelope.encode(codec, sequence, state, previous, rows, changes);
		if (bookkeepingBytes > Long.MAX_VALUE - encoded.length) {
			throw new IllegalArgumentException("resend byte accounting overflow");
		}
		return new Result(encoded, history.retain(sequence, encoded, encoded.length + bookkeepingBytes, realTick));
	}
}
