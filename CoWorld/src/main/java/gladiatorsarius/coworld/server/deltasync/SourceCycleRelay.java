package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import net.minecraft.resources.Identifier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.UnitHistory;
import gladiatorsarius.coworld.common.hash.CanonicalChunkDelta;
import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ResidentChangeRecord;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;

import java.util.ArrayList;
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
 * <p>One cycle per completed tick, carrying every unit chunk that changed in it. A record carries the whole set of slots
 * that chunk changed in that tick, because one record per chunk per tick is what gives the chunk one version for that
 * tick; a redstone unit moves many slots at once, so a one-slot record could never state its ticks at all. The set is
 * bounded by what a record carries, and a tick beyond that bound, or one the record cannot express, sends nothing for
 * that chunk and asks for its fresh snapshot instead of sending half of it. That is the recovery
 * [delta-sync](../../../../../docs/delta-sync.md) names: when the deltas cannot be stated, send a complete fresh chunk
 * snapshot at a known tick and version and track later deltas from that boundary. A tick where nothing changed is still
 * a cycle: its frontier is what moves the destination's boundary forward.
 *
 * <p>The baseline is the boundary the destination installed, not the relay's first capture: the first cycle's records
 * must describe the difference between what the child holds and what the source holds now, or the child would apply a
 * change to a state it never had.
 *
 * <p>Server thread only, at the tail that completes the tick.
 */
public final class SourceCycleRelay {
	/**
	 * How many completed ticks running one chunk may fail to capture before the relay gives up. Forty rides out a brief
	 * unload and lands well inside one handover attempt (the offer timeout defaults to 100 ticks), so the attempt this
	 * relay serves is still the one that decides what happens to the unit.
	 */
	public static final int MAX_STALLED_TICKS = 40;
	/** What one tick of a relay did, which is what tells the caller whether it is still running. */
	public enum Outcome {
		/** A cycle went out, with the tick's records or with none because nothing changed. */
		SENT,
		/**
		 * Nothing went out and the relay is still running: a chunk it could not read this tick. A chunk the source has
		 * unloaded is not a chunk whose change it can state, and it is not a reason to end the stream either - the
		 * source may hold it again at the next tick.
		 */
		NOTHING,
		/**
		 * The relay stopped on a chunk whose change it cannot state and asked for that chunk's fresh snapshot; it sends
		 * nothing until that snapshot goes out and re-seeds it.
		 */
		SNAPSHOT_ASKED,
		/**
		 * The relay gave up: one tracked chunk could not be captured for {@link #MAX_STALLED_TICKS} ticks running, so the
		 * frontier can never move again and the whole unit's deltas are stopped with it. The caller retires the relay.
		 *
		 * <p>Neither recovery a stopped relay has is available here. A fresh snapshot is what the other two stop reasons
		 * ask for, and the chain cannot take one for a chunk the level does not hold - it declines the capture and drops
		 * the anchor, so the ask would move the wait into the chain's plan and never end. And a frontier that simply left
		 * the chunk out, or kept it at its last version, is worse than stopping: the first fails the destination's own
		 * coverage check, so the unit can never prepare, and the second certifies a stale destination copy as equal to a
		 * source the destination never saw. Retiring is the honest end.
		 */
		RETIRED
	}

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

	/**
	 * How one chunk's two captures differ: the slots that changed between them, in canonical order.
	 *
	 * <p>A seam and not a detail: the relay's own decision is what to do with a difference, and the walk over the
	 * canonical bytes is {@link CanonicalChunkDelta}'s, which its own tests prove. Injecting it lets a test put two
	 * slots in front of the relay without hand-building a chunk the adapter can decode.
	 */
	public interface Diffs {
		List<CanonicalChunkDelta.Slot> between(LevelHeightAccessor level, ChunkPos chunk, byte[] before, byte[] after,
			net.minecraft.resources.Identifier dimension, CanonicalReader.Limits limits);
	}

	/** The canonical walk, which is what production uses. */
	public static final Diffs CANONICAL = CanonicalChunkDelta::between;

	/**
	 * Where a chunk's fresh snapshot is asked for: the source's snapshot path, which sends a complete chunk at a known
	 * tick and version and re-seeds this relay from that boundary.
	 */
	public interface Resends {
		void resend(String dimension, int x, int z, long completedTick);
	}

	/** One chunk's bytes and the version the boundary that sent them names. */
	public record Baseline(byte[] bytes, long version) {
		public Baseline {
			Objects.requireNonNull(bytes, "bytes");
		}
	}

	private record Tracked(byte[] before, long version) { }

	private final TransferUnit unit;
	private final long generation;
	private final LevelHeightAccessor level;
	private final CanonicalReader.Limits limits;
	private final History history;
	private final Captures captures;
	private final Sender sender;
	private final Diffs diffs;
	private final Resends resends;
	private final Map<Chunk, Tracked> tracked = new LinkedHashMap<>();
	private Chunk stalledChunk;
	private int stalledTicks;
	private long sequence;
	private long frontierTick;

	private SourceCycleRelay(TransferUnit unit, long generation, LevelHeightAccessor level,
			CanonicalReader.Limits limits, Captures captures, Sender sender, Diffs diffs, Resends resends) {
		this.unit = unit;
		this.generation = generation;
		this.level = level;
		this.limits = limits;
		this.captures = captures;
		this.sender = sender;
		this.diffs = diffs;
		this.resends = resends;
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
			CanonicalReader.Limits limits, long installedTick, Map<ChunkPos, Baseline> baselines, Captures captures,
			Sender sender, Resends resends) {
		return opened(unit, generation, level, limits, installedTick, baselines, captures, sender, resends, CANONICAL);
	}

	/** The same, with the difference walk the caller supplies instead of the canonical one. */
	public static SourceCycleRelay opened(TransferUnit unit, long generation, LevelHeightAccessor level,
			CanonicalReader.Limits limits, long installedTick, Map<ChunkPos, Baseline> baselines, Captures captures,
			Sender sender, Resends resends, Diffs diffs) {
		Objects.requireNonNull(unit, "unit");
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(limits, "limits");
		Objects.requireNonNull(baselines, "baselines");
		Objects.requireNonNull(captures, "captures");
		Objects.requireNonNull(sender, "sender");
		Objects.requireNonNull(resends, "resends");
		Objects.requireNonNull(diffs, "diffs");
		var relay = new SourceCycleRelay(unit, generation, level, limits, captures, sender, diffs, resends);
		relay.frontierTick = installedTick;
		var dimension = unit.dimension().toString();
		for (var position : unit.chunks()) {
			var baseline = baselines.get(position);
			relay.tracked.put(new Chunk(dimension, position.x(), position.z()),
				new Tracked(baseline == null ? null : baseline.bytes(), baseline == null ? 0L : baseline.version()));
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
	 * The version this relay last sent for one member: the version the frontier of its last cycle named for it, which
	 * is the snapshot's boundary version advanced by every change this relay carried. That is the version the
	 * destination holds, so it is the one a marker names when it asks whether the destination is at the frontier.
	 */
	public java.util.OptionalLong versionSent(CompletedCycles.Chunk chunk) {
		var held = tracked.get(chunk);
		return held == null ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(held.version());
	}

	/** One completed tick of the unit, as the destination should see it. */
	public Outcome tick(long completedTick) {
		return tick(completedTick, sender);
	}

	/** The same tick, sent through a sender the caller supplies for this one call. */
	public Outcome tick(long completedTick, Sender through) {
		var dimension = unit.dimension().toString();
		var records = new LinkedHashMap<CompletedCycles.Target, Change>();
		var chunks = new LinkedHashMap<Chunk, Boundary>();
		var next = new LinkedHashMap<Chunk, Tracked>();
		for (var entry : tracked.entrySet()) {
			var target = entry.getKey();
			var held = entry.getValue();
			var after = captures.capture(dimension, target.x(), target.z(), completedTick);
			if (after == null) {
				// A chunk the source no longer holds is not a chunk it can describe, and a frontier that skipped it would
				// claim progress it cannot prove. Asking for a fresh snapshot does not help either: the chain cannot capture
				// a chunk the level does not hold, so the ask would only move the wait into the chain's plan. The tick
				// sends nothing and the next one tries again, and the run of ticks is bounded: a chunk that never comes
				// back ends the relay instead of stalling the whole unit's deltas for the life of the session.
				if (stalledTicks == 0) {
					CoWorldLog.debug("[deltasync] source relay waiting for chunk={}", target.x() + "," + target.z());
				}
				// The chunk named is the one that failed this tick, not the one that started the run: a run can pass
				// through several chunks, and a line naming the first would send a reader to a chunk the source holds
				// again.
				stalledChunk = target;
				stalledTicks++;
				return stalledTicks >= MAX_STALLED_TICKS ? Outcome.RETIRED : Outcome.NOTHING;
			}
			long version = held.version();
			if (held.before() != null) {
				var differing = diffs.between(level, new ChunkPos(target.x(), target.z()), held.before(), after,
					unit.dimension(), limits);
				if (differing.size() > ResidentChangeRecord.MAX_SLOTS) {
					// One record is this chunk's whole change set for the tick, and the set is bounded. A tick beyond the
					// bound cannot be stated as a record, and the recovery docs/delta-sync.md names is a complete fresh
					// snapshot at a known tick and version with the later deltas tracked from that boundary - which is
					// this relay, re-seeded at the snapshot's boundary.
					CoWorldLog.info("[deltasync] source relay stopped chunk={} reason={} differing={}",
						target.x() + "," + target.z(), "the tick changed more slots than one record carries",
						differing.size());
					resends.resend(dimension, target.x(), target.z(), completedTick);
					return Outcome.SNAPSHOT_ASKED;
				}
				if (!differing.isEmpty()) {
					for (var slot : differing) {
						var position = slot.position();
						int cellX = position.getX() & 15, cellZ = position.getZ() & 15;
						if (cellX == 0 || cellX == 15 || cellZ == 0 || cellZ == 15
							|| level.isOutsideBuildHeight(position)) {
							// An edge cell belongs to the border band another owner decides, and a record that carried
							// one is one the destination's own restore refuses. The tick is refused whole rather than
							// split, and the chunk takes the documented recovery: a fresh snapshot.
							CoWorldLog.info("[deltasync] source relay stopped chunk={} reason={} differing={}",
								target.x() + "," + target.z(),
								"the tick changed a cell another owner's border decides", differing.size());
							resends.resend(dimension, target.x(), target.z(), completedTick);
							return Outcome.SNAPSHOT_ASKED;
						}
					}
					var slots = new ArrayList<ResidentChangeRecord.Slot>(differing.size());
					for (var slot : differing) {
						slots.add(new ResidentChangeRecord.Slot(slot.position(), slot.before(), slot.after()));
					}
					var payload = new ResidentChangeRecord.Payload(slots,
						CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(after)));
					records.put(target, new Change(target, generation, completedTick, OptionalLong.of(version),
						ResidentChangeRecord.encode(payload)));
					version++;
				}
			}
			chunks.put(target, new Boundary(version, 0L));
			next.put(target, new Tracked(after, version));
		}
		if (chunks.isEmpty()) return Outcome.NOTHING;
		// Every tracked chunk was captured this tick, so the run of stalled ticks is over and the next null starts a
		// new one rather than continuing a count that belongs to a chunk the source holds again.
		stalledTicks = 0;
		stalledChunk = null;
		tracked.clear();
		tracked.putAll(next);
		sequence++;
		frontierTick = completedTick;
		through.send(new CyclePackets.Cycle(sequence, Map.of(history, new Frontier(generation, completedTick,
			chunks, Set.of())), records));
		return Outcome.SENT;
	}

	/**
	 * Move one chunk's baseline to a boundary a fresh snapshot just sent.
	 *
	 * <p>The version comes from the snapshot's own boundary and never from this relay's counter: the destination
	 * anchors the chunk at the version the snapshot named, so a record built on any other number is one the
	 * destination refuses or drops as already applied. The frontier moves forward to the tick that snapshot named,
	 * because that is the tick the destination now holds.
	 *
	 * @param bytes the canonical bytes the snapshot carried
	 * @param version the version that snapshot's boundary names
	 * @param completedTick the tick it was captured at
	 * @return whether the chunk is tracked by this relay at all
	 */
	public boolean rebaseline(Chunk chunk, byte[] bytes, long version, long completedTick) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(bytes, "bytes");
		if (!tracked.containsKey(chunk)) return false;
		tracked.put(chunk, new Tracked(bytes, version));
		if (completedTick > frontierTick) frontierTick = completedTick;
		// The run of stalled ticks ended with the relay itself: it was waiting for this snapshot, and the next null
		// capture starts a new run rather than continuing the count of the one that sent it here.
		stalledTicks = 0;
		stalledChunk = null;
		return true;
	}

	/** The unit's chunks, for a caller that has to name them in a log line. */
	public List<Chunk> chunks() {
		return new ArrayList<>(tracked.keySet());
	}

	/**
	 * Whether this relay already carries that chunk. The tracked map is keyed by the chunk itself, so asking costs one
	 * lookup: the chain asks this for every chunk of every preparing unit on every tick, and a list built per relay per
	 * chunk was the allocation on that path.
	 */
	public boolean carries(Identifier dimension, net.minecraft.world.level.ChunkPos position) {
		if (dimension == null || position == null) return false;
		return tracked.containsKey(new Chunk(dimension.toString(), position.x(), position.z()));
	}

	/**
	 * The chunk whose capture failed for the current run of ticks, for the caller that retires this relay: the line it
	 * logs names the chunk that could not be read and how long it waited. Empty when no run is in progress.
	 */
	public java.util.Optional<Chunk> stalledChunk() {
		return java.util.Optional.ofNullable(stalledChunk);
	}

	/** How many ticks running {@link #stalledChunk()} has failed to capture. */
	public int stalledTicks() {
		return stalledTicks;
	}

	/** Forget every baseline: later ticks send nothing until the relay is opened again. */
	public void retire() {
		tracked.clear();
	}
}
