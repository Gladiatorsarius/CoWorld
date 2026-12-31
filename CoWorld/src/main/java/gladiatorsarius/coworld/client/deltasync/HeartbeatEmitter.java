package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.ScopeState;
import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts.Facts;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * One producing session's heartbeat stream: exactly one logical heartbeat after each completed simulation cycle,
 * carrying that cycle's changed records when it has any and sent alone when it does not. Use on the sub-server's
 * simulation thread, once per completed tick.
 *
 * <p>The heartbeat is the cycle envelope's header, so this class owns the rule that keeps the stream honest: a
 * completed cycle produces one heartbeat, and a transport that has to retransmit asks {@link #retransmit} for the
 * exact bytes already emitted instead of running another cycle. Fragmenting or repeating those bytes therefore never
 * creates a second heartbeat, and the cycle sequence never advances for a retransmission. Nothing here emits on a
 * timer, emits while the simulator is stuck, or makes a cycle that did not complete look complete: the only path to
 * an emission is a completed tick handed in by the caller, and the producer's frontier check refuses a second one
 * for the same tick.
 */
public final class HeartbeatEmitter {
	/** One emitted heartbeat. {@code bundled} says whether it carried this cycle's changed records. */
	public record Emitted(long sequence, byte[] encoded, boolean retained, boolean bundled) {
		public Emitted {
			if (sequence < 1 || encoded.length == 0) throw new IllegalArgumentException("invalid heartbeat");
			encoded = encoded.clone();
		}

		@Override
		public byte[] encoded() {
			return encoded.clone();
		}
	}

	private final DeltaProducer producer;
	// The heartbeat the transport may still retransmit; replaced by the next completed cycle.
	private Emitted latest;

	public HeartbeatEmitter(DeltaProducer producer) {
		this.producer = Objects.requireNonNull(producer, "producer");
	}

	/**
	 * Emit the one heartbeat for the completed tick after {@code previous}. The caller hands in the same accepted
	 * rows and change records the cycle carries; an empty change list is a no-change tick and still emits, with the
	 * heartbeat alone. Empty means the producer refused the cycle, and no heartbeat exists for it.
	 */
	public Optional<Emitted> emit(ScopeState state, Map<History, Frontier> previous, List<Facts> rows,
			List<Change> changes, long bookkeepingBytes, long realTick) {
		Objects.requireNonNull(changes, "changes");
		var produced = producer.produce(state, previous, rows, changes, bookkeepingBytes, realTick);
		if (produced.isEmpty()) return Optional.empty();
		var cycle = produced.get();
		latest = new Emitted(cycle.sequence(), cycle.encoded(), cycle.retained(), !changes.isEmpty());
		return Optional.of(latest);
	}

	/**
	 * Adopt the frontier the caller now stands on without emitting a cycle: a tick whose captures could not be emitted,
	 * a chunk retired from the stream, or a track started from an install. The producer refuses a cycle offered from a
	 * frontier other than the one it last emitted, so a driver whose frontier moved on a tick that produced nothing has
	 * to hand it in here - otherwise the first abandoned tick of a session leaves every later cycle refused as a stale
	 * offer, and a child that owns a unit publishes one cycle and then nothing.
	 */
	public void adopt(Map<History, Frontier> frontiers) {
		producer.resync(frontiers);
	}

	/**
	 * The exact bytes of the heartbeat last emitted, for a transport retry. Empty before the first emission, so a
	 * retry cannot invent liveness for a session that has not completed a cycle yet.
	 */
	public Optional<byte[]> retransmit() {
		return latest == null ? Optional.empty() : Optional.of(latest.encoded());
	}

	/** The sequence of the heartbeat last emitted, or zero before the first one. */
	public long lastSequence() {
		return latest == null ? 0 : latest.sequence();
	}
}
