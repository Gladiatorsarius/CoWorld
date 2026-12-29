package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The stops this child is holding: one entry per attempt, put there by the link reader and frozen at a tick tail.
 *
 * <p>A stop is captured once - each member's completed tick, and the bookkeeping its lane holds encoded once - and its
 * lanes are dropped at that same moment, because a unit that is stopping must not apply another action: a window that
 * kept moving would report actions as pending that this child goes on to apply. A retransmitted stop names the same
 * attempt and keeps the capture already in hand; an aborted attempt drops it, because a hand-back that was cancelled
 * has no reply to give.
 *
 * <p>The map is concurrent because the reader thread puts and removes while the tick thread captures and answers; each
 * entry is only ever touched by the tick thread after it was put.
 */
public final class SubServerStops {
	/** One stop in flight: the unit, the boundary each member had, and the bookkeeping its lane held. */
	public static final class Pending {
		private final TransferUnit unit;
		private final Map<ChunkPos, Long> stoppedAt = new HashMap<>();
		private final Map<ChunkPos, SubServerChunkVersions.Boundary> frontier = new HashMap<>();
		private final Map<ChunkPos, byte[]> windows = new HashMap<>();
		private final List<ChunkPos> unbound = new ArrayList<>();
		private String refusal;
		private boolean captured;

		private Pending(TransferUnit unit) {
			this.unit = unit;
		}

		public TransferUnit unit() { return unit; }
		public Map<ChunkPos, Long> stoppedAt() { return stoppedAt; }
		public Map<ChunkPos, SubServerChunkVersions.Boundary> frontier() { return frontier; }
		public Map<ChunkPos, byte[]> windows() { return windows; }
		public String refusal() { return refusal; }
		public boolean captured() { return captured; }
	}

	private final Map<Long, Pending> stops = new ConcurrentHashMap<>();

	/** @return true when this stop is new, false when the attempt was already held */
	public boolean stop(long attemptId, TransferUnit unit) {
		return stops.putIfAbsent(attemptId, new Pending(unit)) == null;
	}

	/** @return true when an attempt was waiting, false when there was nothing to drop */
	public boolean abort(long attemptId) {
		return stops.remove(attemptId) != null;
	}

	public boolean isEmpty() {
		return stops.isEmpty();
	}

	/**
	 * Freezes every stop that arrived since the last tail: its members' completed ticks and the bookkeeping their lanes
	 * hold, encoded once, and then the lanes go. A stop already captured is left for {@link #nextToReport()}.
	 *
	 * @return the attempts captured by this call, for the caller's own line
	 */
	public List<Long> capture(SubServerChunkVersions versions, SubServerInputChannel inputs) {
		var captured = new ArrayList<Long>();
		for (var entry : stops.entrySet()) {
			var pending = entry.getValue();
			if (pending.captured) continue;
			pending.captured = true;
			captureOne(pending, versions, inputs);
			captured.add(entry.getKey());
		}
		return captured;
	}

	private void captureOne(Pending pending, SubServerChunkVersions versions, SubServerInputChannel inputs) {
		for (var chunk : pending.unit.chunks()) {
			versions.boundary(pending.unit.dimension(), chunk).ifPresentOrElse(member -> {
				pending.stoppedAt.put(chunk, member.completedTick());
				pending.frontier.put(chunk, member);
			}, () -> pending.unbound.add(chunk));
			var key = new ChunkHashComparer.ChunkKey(pending.unit.dimension(), chunk);
			var window = inputs.snapshot(key);
			if (window.isPresent()) {
				try {
					pending.windows.put(chunk, InputSnapshotCodecs.BLOCK_UPDATES.encode(window.get()));
				} catch (java.io.IOException | RuntimeException notEncodable) {
					pending.refusal = "bookkeeping for " + chunk + " does not encode: " + notEncodable.getMessage();
				}
			}
			inputs.forget(key);
		}
		if (!pending.unbound.isEmpty()) {
			pending.refusal = "no completed boundary for " + pending.unbound;
		}
	}

	/** Takes one captured stop out of the book to answer it, or null when none is waiting. */
	public Map.Entry<Long, Pending> nextToReport() {
		for (var entry : stops.entrySet()) {
			if (!entry.getValue().captured) continue;
			stops.remove(entry.getKey());
			return Map.entry(entry.getKey(), entry.getValue());
		}
		return null;
	}
}
