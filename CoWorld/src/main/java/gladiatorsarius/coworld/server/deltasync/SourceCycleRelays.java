package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.protocol.CyclePackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * The relays of the units this server is the source of, one per destination session, opened from the snapshot that
 * carried the unit to that destination.
 *
 * <p>A relay needs the bytes the destination installed as its baseline, not a later capture: the first record it sends
 * must describe the difference between what the child holds and what the source holds now. The snapshot chain is the
 * one place that knows both the moment a unit chunk's snapshot went out and the tick it was captured at, so it seeds
 * this registry, and the relay opens when every chunk of the unit has been seeded.
 *
 * <p>Server thread only.
 */
public final class SourceCycleRelays {
	/** The canonical bytes of one chunk at one completed tick, or null when this server cannot capture it. */
	public interface Baselines {
		byte[] at(Identifier dimension, ChunkPos chunk, long completedTick);
	}

	/** The height one dimension's captures were taken at. */
	public interface Heights {
		LevelHeightAccessor of(Identifier dimension);
	}

	/**
	 * Ask the source's snapshot path for one chunk's fresh snapshot, which is the recovery delta-sync.md names when a
	 * tick cannot be stated as a record. It goes through the chain the unit's snapshots already travel, so the child
	 * installs it the way it installed the first one and this registry re-seeds from the boundary it names.
	 */
	public interface Resends {
		void resend(UUID session, Identifier dimension, ChunkPos chunk, long completedTick);
	}

	/**
	 * What one session's snapshot has stated so far: the unit it belongs to, the boundary each chunk's snapshot named,
	 * and the version that boundary carries. A re-seed of one chunk replaces only that chunk, because the others are
	 * still exactly the bytes their own snapshots sent.
	 */
	private record Seeding(TransferUnit unit, long generation, long installedTick, Map<ChunkPos, SourceCycleRelay.Baseline> bytes) { }

	private final Preparing preparing;
	private final Baselines baselines;
	private final Heights heights;
	private final CanonicalReader.Limits limits;
	private final SourceCycleRelay.Diffs diffs;
	private final Resends resends;
	/**
	 * What one relay belongs to: a destination session and the unit it is carrying. A destination can have several
	 * units in flight at once - a claim round offers each resolved unit of the player's set separately - and every one
	 * of them needs its own relay, because the child must follow every member of every unit it prepares before it can
	 * attest any of them. Keyed by session alone, a second unit replaced the first unit's relay and the members of the
	 * first were never followed again: the destination refused their installation for as long as the attempt lived.
	 */
	private record Key(UUID session, TransferUnit unit) { }

	private final Map<Key, Seeding> seeding = new HashMap<>();
	private final Map<Key, SourceCycleRelay> open = new HashMap<>();
	/**
	 * Sessions whose relay stopped on a chunk it could not describe and is waiting for that chunk's fresh snapshot.
	 * Only a seed for a waiting relay moves its baseline: a snapshot the chain sends while the relay is running is one
	 * the destination has not installed yet, and rebaselining on it would make every following tick look unchanged -
	 * which is how a relay ends up sending quiet cycles for a unit that is changing twenty-two slots a tick.
	 */
	private final java.util.Set<Key> waiting = new java.util.HashSet<>();

	/** The unit a session is preparing a chunk under, or empty when no attempt of that session is preparing it. */
	interface Preparing {
		java.util.Optional<OwnershipLedger.Offer> offer(UUID session, Identifier dimension, ChunkPos chunk);
	}

	public SourceCycleRelays(HandoverCoordinator handovers, Baselines baselines, Heights heights,
			CanonicalReader.Limits limits, Resends resends) {
		this((session, dimension, chunk) -> handovers.preparingOffer(new OwnershipLedger.SubServer(session),
			dimension, chunk), baselines, heights, limits, resends);
	}

	SourceCycleRelays(Preparing preparing, Baselines baselines, Heights heights,
			CanonicalReader.Limits limits, Resends resends) {
		this(preparing, baselines, heights, limits, resends, SourceCycleRelay.CANONICAL);
	}

	/**
	 * The same, with the difference walk the caller supplies. A relay's outcome depends on what its walk reports - a
	 * tick whose change set one record cannot carry stops the relay for a fresh snapshot - so the walk is the seam a test
	 * needs to reach the states the relays keep for it.
	 */
	SourceCycleRelays(Preparing preparing, Baselines baselines, Heights heights,
			CanonicalReader.Limits limits, Resends resends, SourceCycleRelay.Diffs diffs) {
		this.preparing = Objects.requireNonNull(preparing, "preparing");
		this.baselines = Objects.requireNonNull(baselines, "baselines");
		this.heights = Objects.requireNonNull(heights, "heights");
		this.limits = Objects.requireNonNull(limits, "limits");
		this.resends = Objects.requireNonNull(resends, "resends");
		this.diffs = Objects.requireNonNull(diffs, "diffs");
	}

	/**
	 * The version the frontier this unit's relay last sent carries for one member: the version the destination was
	 * actually sent, which is the only version a marker can compare the destination's copy with. Before the first
	 * cycle it is the version the member's snapshot named, which is the boundary the destination anchored at; empty
	 * when this server has sent neither for the unit.
	 */
	public java.util.OptionalLong versionSent(TransferUnit unit, Identifier dimension, ChunkPos chunk) {
		Objects.requireNonNull(unit, "unit");
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(chunk, "chunk");
		var member = new CompletedCycles.Chunk(dimension.toString(), chunk.x(), chunk.z());
		for (var entry : open.entrySet()) {
			if (!entry.getKey().unit().equals(unit)) continue;
			var sent = entry.getValue().versionSent(member);
			if (sent.isPresent()) return sent;
		}
		for (var entry : seeding.entrySet()) {
			if (!entry.getKey().unit().equals(unit)) continue;
			var baseline = entry.getValue().bytes().get(chunk);
			if (baseline != null) return java.util.OptionalLong.of(baseline.version());
		}
		return java.util.OptionalLong.empty();
	}

	/**
	 * One unit chunk's snapshot went out to this session at this tick. Seeds the unit, and opens its relay once every
	 * chunk of it has been seeded at the same boundary.
	 */
	public void seeded(UUID session, Identifier dimension, ChunkPos chunk, long completedTick, long version) {
		Objects.requireNonNull(session, "session");
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(chunk, "chunk");
		var offer = preparing.offer(session, dimension, chunk).orElse(null);
		if (offer == null) return;
		var bytes = baselines.at(dimension, chunk, completedTick);
		if (bytes == null) return;
		var key = new Key(session, offer.unit());
		var current = seeding.get(key);
		if (current == null) {
			// The frontier's generation is the destination's own; nothing in the child's applier reads it, and the
			// version it tracks per chunk is what decides whether a record is newer.
			current = new Seeding(offer.unit(), 0L, completedTick, new HashMap<>());
			seeding.put(key, current);
		}
		current.bytes().put(chunk, new SourceCycleRelay.Baseline(bytes, version));
		if (completedTick > current.installedTick()) {
			seeding.put(key, new Seeding(current.unit(), current.generation(), completedTick, current.bytes()));
			current = seeding.get(key);
		}
		var relay = open.get(key);
		if (relay != null) {
			if (!waiting.contains(key)) return;
			// This relay stopped on a chunk it could not describe and asked for a fresh snapshot of it. That snapshot
			// is the only thing that can move the destination past that tick, so the relay takes its bytes and the
			// version its boundary names and carries on from there.
			if (relay.rebaseline(new gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk(dimension.toString(),
				chunk.x(), chunk.z()), bytes, version,
				completedTick)) {
				waiting.remove(key);
				CoWorldLog.info("[deltasync] source relay rebaselined session={} chunk={} tick={} version={}", session,
					chunk.x() + "," + chunk.z(), completedTick, version);
			}
			return;
		}
		if (!current.bytes().keySet().containsAll(offer.unit().chunks())) return;
		if (relay != null) return;
		var level = heights.of(dimension);
		if (level == null) return;
		var opened = SourceCycleRelay.opened(offer.unit(), current.generation(), level, limits,
			current.installedTick(), current.bytes(),
			(capturedDimension, x, z, tick) -> baselines.at(Identifier.tryParse(capturedDimension),
				new ChunkPos(x, z), tick), cycle -> { },
			(resendDimension, x, z, tick) -> resends.resend(session, Identifier.tryParse(resendDimension),
				new ChunkPos(x, z), tick), diffs);
		// The seeding is kept: a relay that later stops on one chunk is reopened from this session's own last-known
		// bytes for every other chunk, and the chain re-sends only the chunk the relay asked for. Dropping it here is
		// what left a stopped relay with one chunk seeded and no way to ever open again.
		open.put(key, opened);
		CoWorldLog.info("[deltasync] source relay opened session={} unit={} chunks={} tick={}", session,
			offer.unit().dimension(), offer.unit().chunks().size(), current.installedTick());
	}

	/** One completed tick for every open relay, sending each cycle through the sender the caller supplies. */
	public void tick(long completedTick, BiConsumer<UUID, CyclePackets.Cycle> sender) {
		if (open.isEmpty()) return;
		// Over a copy, and removals go through the map: a relay's own tick sends a cycle, and a send that ends the
		// session retires that session's units from this very map - so the loop must not be holding an iterator over
		// it. Run on the iterator, that re-entrant retire threw ConcurrentModificationException on the server thread
		// and took the dedicated server down mid-run (run 53325852716, crash at 16:39:41, the next test's join then
		// refused the connection).
		for (var entry : java.util.List.copyOf(open.entrySet())) {
			var relay = entry.getValue();
			var session = entry.getKey().session();
			// A relay an earlier send in this same tick retired is gone from the map and must not be ticked for a
			// session that has already left.
			if (!open.containsKey(entry.getKey())) continue;
			// A relay waiting for a chunk's fresh snapshot is paused, not ticked: its own capture still holds the
			// baseline it stopped on, so ticking it again would ask for the same snapshot every tick.
			if (waiting.contains(entry.getKey())) continue;
			try {
				var outcome = relay.tick(completedTick, cycle -> sender.accept(session, cycle));
				if (outcome == SourceCycleRelay.Outcome.SNAPSHOT_ASKED) {
					// The relay stopped itself on a chunk it cannot describe and has asked for that chunk's fresh
					// snapshot; it rebaselines from that boundary when the snapshot goes out. Until then it sends nothing,
					// because half a tick is worse than none of it. It stays open: a relay that left `open` would be
					// reopened from the seeding the moment the one snapshot landed, with its other chunks still on
					// baselines the destination is already past.
					CoWorldLog.info("[deltasync] source relay awaiting snapshot session={} unit={}", session,
						entry.getKey().unit().dimension());
					waiting.add(entry.getKey());
				}
				if (outcome == SourceCycleRelay.Outcome.RETIRED) {
					// One chunk could not be captured for the whole stall window. The frontier cannot move without it, and
					// a snapshot cannot be taken for it either, so there is no recovery to wait for: the relay ends and
					// the line names the chunk and how long it waited. Left running, this is the loop that re-sent the
					// same chunk every tick for five minutes while every other chunk of the unit went unrelayed.
					CoWorldLog.info("[deltasync] source relay retired session={} unit={} chunk={} ticks={}", session,
						entry.getKey().unit().dimension(),
						relay.stalledChunk().map(chunk -> chunk.x() + "," + chunk.z()).orElse("none"),
						relay.stalledTicks());
					forget(entry.getKey());
					open.remove(entry.getKey());
				}
			} catch (RuntimeException failed) {
				// A relay that cannot describe its tick must not stop the server's tick; it is dropped and named.
				CoWorldLog.info("[deltasync] source relay retired session={} reason={}", session,
					failed.getMessage());
				forget(entry.getKey());
				open.remove(entry.getKey());
			}
		}
	}

	/**
	 * Forget what a relay that ended without a commit was seeded from, so a later relay for the unit has to be built
	 * from a fresh snapshot of every chunk.
	 *
	 * <p>The seeding is a relay's own last-known bytes, and its versions are the relay's, not the chain's. A reopen from
	 * a seeding that outlived its relay hands the new relay baselines the destination has already moved past: it drops
	 * the lower records and applies the first matching difference to a copy that is behind its own capture, which is a
	 * silently wrong chunk rather than a visible refusal. This is the same removal {@link #retire(UUID, TransferUnit)}
	 * makes when a unit commits.
	 */
	private void forget(Key key) {
		seeding.remove(key);
		waiting.remove(key);
	}

	/** Forget one unit's relay and anything it seeded: that unit committed to the destination. */
	public void retire(UUID session, TransferUnit unit) {
		var key = new Key(session, unit);
		seeding.remove(key);
		waiting.remove(key);
		if (open.remove(key) != null) {
			CoWorldLog.info("[deltasync] source relay retired session={} unit={} chunks={}", session,
				unit.dimension(), unit.chunks().size());
		}
	}

	/** Forget every relay of a session: the destination is gone, and no unit it was preparing can be followed. */
	public void retire(UUID session) {
		for (var key : java.util.List.copyOf(open.keySet())) {
			if (key.session().equals(session)) retire(session, key.unit());
		}
		seeding.keySet().removeIf(key -> key.session().equals(session));
		waiting.removeIf(key -> key.session().equals(session));
	}

	/**
	 * Whether an open relay of this session already carries this chunk. A chunk the relay carries is one the
	 * destination is being fed tick by tick from the boundary the snapshot opened at, so the snapshot chain must not
	 * send it again on its own timer: a second snapshot installs at a newer boundary, moves the destination's readiness
	 * out from under the relay, and leaves every later final marker behind it.
	 */
	public boolean carries(UUID session, Identifier dimension, ChunkPos chunk) {
		if (session == null || dimension == null || chunk == null) return false;
		for (var entry : open.entrySet()) {
			if (!entry.getKey().session().equals(session)) continue;
			for (var carried : entry.getValue().chunks()) {
				if (carried.x() == chunk.x() && carried.z() == chunk.z()
						&& carried.dimension().equals(dimension.toString())) {
					return true;
				}
			}
		}
		return false;
	}

	/** Whether this session has a relay open. */
	public boolean active(UUID session) {
		return open.keySet().stream().anyMatch(key -> key.session().equals(session));
	}

	/** How many units this session is being relayed, one relay each. */
	public int openRelays(UUID session) {
		return (int) open.keySet().stream().filter(key -> key.session().equals(session)).count();
	}
}
