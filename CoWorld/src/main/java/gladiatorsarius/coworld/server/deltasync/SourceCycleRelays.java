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

	private record Seeding(TransferUnit unit, long generation, long installedTick, Map<ChunkPos, byte[]> bytes) { }

	private final HandoverCoordinator handovers;
	private final Baselines baselines;
	private final Heights heights;
	private final CanonicalReader.Limits limits;
	private final Map<UUID, Seeding> seeding = new HashMap<>();
	private final Map<UUID, SourceCycleRelay> open = new HashMap<>();

	public SourceCycleRelays(HandoverCoordinator handovers, Baselines baselines, Heights heights,
			CanonicalReader.Limits limits) {
		this.handovers = Objects.requireNonNull(handovers, "handovers");
		this.baselines = Objects.requireNonNull(baselines, "baselines");
		this.heights = Objects.requireNonNull(heights, "heights");
		this.limits = Objects.requireNonNull(limits, "limits");
	}

	/**
	 * One unit chunk's snapshot went out to this session at this tick. Seeds the unit, and opens its relay once every
	 * chunk of it has been seeded at the same boundary.
	 */
	public void seeded(UUID session, Identifier dimension, ChunkPos chunk, long completedTick) {
		Objects.requireNonNull(session, "session");
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(chunk, "chunk");
		if (open.containsKey(session)) return;
		var offer = handovers.preparingOffer(new OwnershipLedger.SubServer(session), dimension).orElse(null);
		if (offer == null || !offer.unit().chunks().contains(chunk)) return;
		var bytes = baselines.at(dimension, chunk, completedTick);
		if (bytes == null) return;
		var current = seeding.get(session);
		if (current == null || !current.unit().equals(offer.unit()) || current.installedTick() != completedTick) {
			// The frontier's generation is the destination's own; nothing in the child's applier reads it, and the
			// version it tracks per chunk is what decides whether a record is newer.
			current = new Seeding(offer.unit(), 0L, completedTick, new HashMap<>());
			seeding.put(session, current);
		}
		current.bytes().put(chunk, bytes);
		if (!current.bytes().keySet().containsAll(offer.unit().chunks())) return;
		var level = heights.of(dimension);
		if (level == null) return;
		var relay = SourceCycleRelay.opened(offer.unit(), current.generation(), level, limits, completedTick,
			current.bytes(), (capturedDimension, x, z) -> baselines.at(Identifier.tryParse(capturedDimension),
				new ChunkPos(x, z), completedTick), cycle -> { });
		seeding.remove(session);
		open.put(session, relay);
		CoWorldLog.info("[deltasync] source relay opened session={} unit={} chunks={} tick={}", session,
			offer.unit().dimension(), offer.unit().chunks().size(), completedTick);
	}

	/** One completed tick for every open relay, sending each cycle through the sender the caller supplies. */
	public void tick(long completedTick, BiConsumer<UUID, CyclePackets.Cycle> sender) {
		if (open.isEmpty()) return;
		var iterator = open.entrySet().iterator();
		while (iterator.hasNext()) {
			var entry = iterator.next();
			var relay = entry.getValue();
			try {
				relay.tick(completedTick, cycle -> sender.accept(entry.getKey(), cycle));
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
		if (open.remove(session) != null) {
			CoWorldLog.info("[deltasync] source relay retired session={}", session);
		}
	}

	/** Whether this session has a relay open. */
	public boolean active(UUID session) {
		return open.containsKey(session);
	}
}
