package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CycleEnvelopeCodec;
import gladiatorsarius.coworld.common.cyclesync.FixedChunkCycleEnvelope;
import gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts;
import gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.ScopeState;
import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts.Facts;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * One producing simulator's completed-cycle output: it allocates the session's strictly increasing cycle sequence,
 * assembles the cycle from the caller's accepted rows and change records, and hands the exact bytes to the bounded
 * resend history. Use on the sub-server's simulation thread, once per completed simulation tick.
 *
 * <p>It emits at most one cycle per completed tick. The caller passes the frontier the previous cycle produced; a
 * second offer for that same frontier, a stale one or a foreign one is refused without consuming a sequence, because
 * re-emitting a tick would make a repeated completed tick look like new progress. After a snapshot install or an
 * ownership change the caller calls {@link #resync} with the frontier it installed, and the next cycle steps from
 * that baseline while the sequence keeps increasing. Nothing here invents a tick, ticks anything, sends a packet or
 * proves producer completeness; an inconsistent row set is refused whole, and no timer or idle path emits anything.
 */
public final class DeltaProducer {
	/** One assembled cycle: its sequence, its exact envelope bytes, and whether the history kept them for resend. */
	public record Produced(long sequence, byte[] encoded, boolean retained) {
		public Produced {
			if (sequence < 1 || encoded.length == 0) throw new IllegalArgumentException("invalid produced cycle");
			encoded = encoded.clone();
		}

		@Override
		public byte[] encoded() {
			return encoded.clone();
		}
	}

	private final CycleEnvelopeCodec codec;
	private final ResendHistory history;
	// The frontier the last emitted cycle produced; null until the first cycle.
	private Map<History, Frontier> emitted;
	private long nextSequence = 1;

	public DeltaProducer(CycleEnvelopeCodec codec, ResendHistory history) {
		this.codec = Objects.requireNonNull(codec, "codec");
		this.history = Objects.requireNonNull(history, "history");
	}

	/**
	 * Assemble and retain one cycle for the completed tick after {@code previous}, which must be the exact frontier
	 * this producer last emitted or the baseline the caller last installed. {@code rows} and {@code changes} are the
	 * caller-certified accepted outputs of that one tick; {@code bookkeepingBytes} is the caller's nonnegative resend
	 * accounting on top of the envelope length, and {@code realTick} is the latest authoritative server tick.
	 */
	public Optional<Produced> produce(ScopeState state, Map<History, Frontier> previous, List<Facts> rows,
			List<Change> changes, long bookkeepingBytes, long realTick) {
		Objects.requireNonNull(previous, "previous");
		if (bookkeepingBytes < 0 || realTick < 0) throw new IllegalArgumentException("negative bookkeeping cost or tick");
		if (emitted != null && !emitted.equals(previous)) return Optional.empty();
		long sequence = nextSequence;
		byte[] encoded;
		try {
			encoded = FixedChunkCycleEnvelope.encode(codec, sequence, state, previous, rows, changes);
		} catch (IllegalArgumentException refused) {
			// An inconsistent scope, row set or record set refuses this whole cycle and consumes no sequence.
			return Optional.empty();
		}
		if (bookkeepingBytes > Long.MAX_VALUE - encoded.length) throw new IllegalArgumentException("resend accounting overflow");
		// The envelope already certified the same rows, so this collection cannot refuse.
		var next = FixedChunkCycleFacts.collect(state, previous, rows).orElseThrow();
		boolean retained = history.retain(sequence, producedVersions(next), encoded, encoded.length + bookkeepingBytes, realTick);
		nextSequence = Math.incrementExact(sequence);
		emitted = next.frontiers();
		return Optional.of(new Produced(sequence, encoded, retained));
	}

	/**
	 * Adopt a frontier the caller stands on without emitting a cycle: a complete snapshot baseline, the scope an
	 * ownership commit left this simulator with, or the frontier a tick moved to whose captures could not be emitted.
	 * Emits nothing and leaves the sequence where it is, so the next cycle continues the session's stream rather than
	 * restarting it, and a cycle offered from a frontier the producer never emitted is not refused as a stale offer.
	 */
	public void resync(Map<History, Frontier> installed) {
		emitted = Map.copyOf(Objects.requireNonNull(installed, "installed"));
	}

	/** The sequence the next successfully produced cycle will carry. */
	public long nextSequence() {
		return nextSequence;
	}

	private static Map<Chunk, Long> producedVersions(FixedChunkCycleFacts.Result next) {
		var versions = new HashMap<Chunk, Long>();
		for (var entry : next.frontiers().entrySet()) {
			for (var chunk : next.changedChunks()) {
				var boundary = entry.getValue().chunks().get(chunk);
				if (boundary != null) versions.put(chunk, boundary.version());
			}
		}
		return versions;
	}
}
