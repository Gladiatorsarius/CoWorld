package gladiatorsarius.coworld.server.deltasync;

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
import java.util.function.Function;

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

	private final HandoverCoordinator handovers;
	private final Baselines baselines;
	private final Heights heights;
	private final CanonicalReader.Limits limits;
	private final Resends resends;
	private final Map<UUID, Seeding> seeding = new HashMap<>();
	private final Map<UUID, SourceCycleRelay> open = new HashMap<>();
	/**
	 * Sessions whose relay stopped on a chunk it could not describe and is waiting for that chunk's fresh snapshot.
	 * Only a seed for a waiting relay moves its baseline: a snapshot the chain sends while the relay is running is one
	 * the destination has not installed yet, and rebaselining on it would make every following tick look unchanged -
	 * which is how a relay ends up sending quiet cycles for a unit that is changing twenty-two slots a tick.
	 */
	private final java.util.Set<UUID> waiting = new java.util.HashSet<>();

	public SourceCycleRelays(HandoverCoordinator handovers, Baselines baselines, Heights heights,
			CanonicalReader.Limits limits, Resends resends) {
		this.handovers = Objects.requireNonNull(handovers, "handovers");
		this.baselines = Objects.requireNonNull(baselines, "baselines");
		this.heights = Objects.requireNonNull(heights, "heights");
		this.limits = Objects.requireNonNull(limits, "limits");
		this.resends = Objects.requireNonNull(resends, "resends");
	}

	/**
	 * One unit chunk's snapshot went out to this session at this tick. Seeds the unit, and opens its relay once every
	 * chunk of it has been seeded at the same boundary.
	 */
	public void seeded(UUID session, Identifier dimension, ChunkPos chunk, long completedTick, long version) {
		Objects.requireNonNull(session, "session");
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(chunk, "chunk");
		var offer = handovers.preparingOffer(new OwnershipLedger.SubServer(session), dimension, chunk).orElse(null);
		if (offer == null) return;
		var bytes = baselines.at(dimension, chunk, completedTick);
		if (bytes == null) return;
		var current = seeding.get(session);
		if (current == null || !current.unit().equals(offer.unit())) {
			// The frontier's generation is the destination's own; nothing in the child's applier reads it, and the
			// version it tracks per chunk is what decides whether a record is newer.
			current = new Seeding(offer.unit(), 0L, completedTick, new HashMap<>());
			seeding.put(session, current);
		}
		current.bytes().put(chunk, new SourceCycleRelay.Baseline(bytes, version));
		if (completedTick > current.installedTick()) {
			seeding.put(session, new Seeding(current.unit(), current.generation(), completedTick, current.bytes()));
			current = seeding.get(session);
		}
		var relay = open.get(session);
		if (relay != null) {
			if (!waiting.contains(session)) return;
			// This relay stopped on a chunk it could not describe and asked for a fresh snapshot of it. That snapshot
			// is the only thing that can move the destination past that tick, so the relay takes its bytes and the
			// version its boundary names and carries on from there.
			if (relay.rebaseline(new gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk(dimension.toString(),
				chunk.x(), chunk.z()), bytes, version,
				completedTick)) {
				waiting.remove(session);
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
				new ChunkPos(x, z), tick));
		// The seeding is kept: a relay that later stops on one chunk is reopened from this session's own last-known
		// bytes for every other chunk, and the chain re-sends only the chunk the relay asked for. Dropping it here is
		// what left a stopped relay with one chunk seeded and no way to ever open again.
		open.put(session, opened);
		CoWorldLog.info("[deltasync] source relay opened session={} unit={} chunks={} tick={}", session,
			offer.unit().dimension(), offer.unit().chunks().size(), current.installedTick());
	}

	/** One completed tick for every open relay, sending each cycle through the sender the caller supplies. */
	public void tick(long completedTick, BiConsumer<UUID, CyclePackets.Cycle> sender) {
		if (open.isEmpty()) return;
		var iterator = open.entrySet().iterator();
		while (iterator.hasNext()) {
			var entry = iterator.next();
			var relay = entry.getValue();
			try {
				var outcome = relay.tick(completedTick, cycle -> sender.accept(entry.getKey(), cycle));
				if (outcome == SourceCycleRelay.Outcome.SNAPSHOT_ASKED) {
					// The relay stopped itself on a chunk it cannot describe and has asked for that chunk's fresh
					// snapshot; it reopens from that boundary when the snapshot goes out. Until then it sends nothing,
					// because half a tick is worse than none of it.
					CoWorldLog.info("[deltasync] source relay awaiting snapshot session={}", entry.getKey());
					waiting.add(entry.getKey());
					iterator.remove();
				}
			} catch (RuntimeException failed) {
				// A relay that cannot describe its tick must not stop the server's tick; it is dropped and named.
				CoWorldLog.info("[deltasync] source relay retired session={} reason={}", entry.getKey(),
					failed.getMessage());
				iterator.remove();
			}
		}
	}

	/** Forget a session's relay and anything it seeded: its attempt ended. */
	public void retire(UUID session) {
		seeding.remove(session);
		waiting.remove(session);
		if (open.remove(session) != null) {
			CoWorldLog.info("[deltasync] source relay retired session={}", session);
		}
	}

	/** Whether this session has a relay open. */
	public boolean active(UUID session) {
		return open.containsKey(session);
	}
}
