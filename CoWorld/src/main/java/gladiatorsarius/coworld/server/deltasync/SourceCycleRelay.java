package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.UnitHistory;
import gladiatorsarius.coworld.common.hash.CanonicalChunkDelta;
import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;

/**
 * The real server as the source of one handover: it carries the unit's own completed ticks to the destination child
 * while that child prepares, so the child's copy holds the state through M that the stop asks it to attest.
 *
 * <p>docs/handover.md has the source send "the remaining deltas through M" to the destination. When the source is a
 * sub-server, its cycles travel up and the real server relays them down. When the source is the real server, nothing
 * produced those deltas: the destination child was left holding the snapshot it installed and could never attest a
 * later tick, which is the catch-up stall this class exists to end.
 *
 * <p>One cycle per completed tick, carrying every unit chunk that changed in it. A record is one slot, because that is
 * what a cycle record carries; a chunk that changed in more than one slot in one tick cannot be described that way and
 * the relay stops for the unit instead of sending half of it, exactly as the destination would refuse it. A tick where
 * nothing changed is still a cycle: its frontier is what moves the destination's boundary forward.
 *
 * <p>The baseline is the boundary the destination installed, not the relay's first capture: the first cycle's records
 * must describe the difference between what the child holds and what the source holds now, or the child would apply a
 * change to a state it never had.
 *
 * <p>Server thread only, at the tail that completes the tick.
 */
public final class SourceCycleRelay {
	/** Where one chunk's bytes come from: the source's own capture at the completed tick. */
	public interface Captures {
		/**
		 * The canonical bytes of one chunk at the tick the relay is being asked for, or {@code null} when this server
		 * does not hold the chunk loaded: a chunk the source cannot read is not a chunk it can describe.
		 *
		 * <p>The tick is the one this tick of the relay names, not the one its baseline was taken at: a capture is only
		 * valid for the completed tick it is asked for, and a capture pinned to the baseline tick is refused on every
		 * later one.
		 */
		byte[] capture(String dimension, int x, int z, long completedTick);
	}

	/** Where one cycle goes: the destination session's connection. */
	public interface Sender {
		void send(CyclePackets.Cycle cycle);
	}

	private record Tracked(byte[] before, long version) { }

	private final TransferUnit unit;
	private final long generation;
	private final LevelHeightAccessor level;
	private final CanonicalReader.Limits limits;
	private final History history;
	private final Captures captures;
	private final Sender sender;
	private final Map<Chunk, Tracked> tracked = new LinkedHashMap<>();
	private long sequence;
	private long frontierTick;

	private SourceCycleRelay(TransferUnit unit, long generation, LevelHeightAccessor level,
			CanonicalReader.Limits limits, Captures captures, Sender sender) {
		this.unit = unit;
		this.generation = generation;
		this.level = level;
		this.limits = limits;
		this.captures = captures;
		this.sender = sender;
		this.history = UnitHistory.of(unit);
	}

	/**
	 * Start relaying one unit from the boundary the destination installed.
	 *
	 * @param baselines the canonical bytes of each unit chunk at that boundary, as the source captured them when it
	 * 	sent the snapshot; a chunk missing here is captured on the first tick instead, which costs one tick of
	 * 	delta and never a wrong one
	 * @param installedTick the tick that boundary names
	 */
	public static SourceCycleRelay opened(TransferUnit unit, long generation, LevelHeightAccessor level,
			CanonicalReader.Limits limits, long installedTick, Map<ChunkPos, byte[]> baselines, Captures captures,
			Sender sender) {
		Objects.requireNonNull(unit, "unit");
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(limits, "limits");
		Objects.requireNonNull(baselines, "baselines");
		Objects.requireNonNull(captures, "captures");
		Objects.requireNonNull(sender, "sender");
		var relay = new SourceCycleRelay(unit, generation, level, limits, captures, sender);
		relay.frontierTick = installedTick;
		var dimension = unit.dimension().toString();
		for (var position : unit.chunks()) {
			var bytes = baselines.get(position);
			relay.tracked.put(new Chunk(dimension, position.x(), position.z()),
				new Tracked(bytes, 0L));
		}
		return relay;
	}

	/** The tick this relay's last cycle advertised. */
	public long frontierTick() {
		return frontierTick;
	}

	/** The sequence number the last cycle carried, or zero before the first. */
	public long sequence() {
		return sequence;
	}

	/**
	 * One completed tick of the unit, as the destination should see it.
	 *
	 * @return whether a cycle was sent; a tick with nothing tracked, or one the relay had to stop on, sends none
	 */
	public boolean tick(long completedTick) {
		return tick(completedTick, sender);
	}

	/** The same tick, sent through a sender the caller supplies for this one call. */
	public boolean tick(long completedTick, Sender through) {
		var dimension = unit.dimension().toString();
		var records = new LinkedHashMap<CompletedCycles.Target, Change>();
		var chunks = new LinkedHashMap<Chunk, Boundary>();
		var next = new LinkedHashMap<Chunk, Tracked>();
		for (var entry : tracked.entrySet()) {
			var target = entry.getKey();
			var held = entry.getValue();
			var after = captures.capture(dimension, target.x(), target.z(), completedTick);
			if (after == null) {
				// A chunk the source no longer holds is not a chunk it can describe, and a frontier that skipped it
				// would claim progress it cannot prove.
				CoWorldLog.info("[deltasync] source relay stopped chunk={} reason={}",
					target.x() + "," + target.z(), "the source no longer holds the chunk");
				return false;
			}
			long version = held.version();
			if (held.before() != null) {
				var differing = CanonicalChunkDelta.between(level, new ChunkPos(target.x(), target.z()), held.before(),
					after, unit.dimension(), limits);
				if (differing.size() > 1) {
					CoWorldLog.info("[deltasync] source relay stopped chunk={} reason={} differing={}",
						target.x() + "," + target.z(), "the tick changed more than one slot", differing.size());
					return false;
				}
				if (differing.size() == 1) {
					var slot = differing.getFirst();
					var payload = new ResidentChangeRecord.Payload(slot.position(), slot.before(), slot.after(),
						CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(after)));
					records.put(target, new Change(target, generation, completedTick, OptionalLong.of(version),
						ResidentChangeRecord.encode(payload)));
					version++;
				}
			}
			chunks.put(target, new Boundary(version, 0L));
			next.put(target, new Tracked(after, version));
		}
		if (chunks.isEmpty()) return false;
		tracked.clear();
		tracked.putAll(next);
		sequence++;
		frontierTick = completedTick;
		through.send(new CyclePackets.Cycle(sequence, Map.of(history, new Frontier(generation, completedTick,
			chunks, Set.of())), records));
		return true;
	}

	/** The unit's chunks, for a caller that has to name them in a log line. */
	public List<Chunk> chunks() {
		return new ArrayList<>(tracked.keySet());
	}

	/** Forget every baseline: later ticks send nothing until the relay is opened again. */
	public void retire() {
		tracked.clear();
	}

	/** A cycle's records by target, for a test that reads what one tick produced. */
	static Map<CompletedCycles.Target, Change> recordsOf(CyclePackets.Cycle cycle) {
		return new HashMap<>(cycle.records());
	}
}
