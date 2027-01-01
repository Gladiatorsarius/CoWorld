package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.AdapterLog;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.server.entity.GroupedBoundary;
import gladiatorsarius.coworld.common.hash.NeighborUpdateBoundary;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.simulation.NativeSchedulerEligibility;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.Objects;

/**
 * Captures one chunk of the real server's own world for a snapshot.
 *
 * <p>The boundary is the caller's: the completed tick the snapshot names, which must be a real completed tick and not
 * one the level is still running. The capture reads the chunk's random partition from {@link ServerChunkRandoms},
 * creating it from the server's seed the first time, so two captures of an unchanged chunk at the same tick produce the
 * same bytes.
 *
 * <p>Every case it cannot capture is empty rather than a guess: a dimension the server does not have, a chunk that is
 * not loaded, a level that is handling a tick, a capture taken off the server thread, a chunk the level no longer holds
 * and a level that is not running scheduled ticks all produce nothing, and the sender then sends no packet for that
 * chunk. A chunk outside scheduled dispatch range still captures, because offload covers chunks the server does not
 * simulate. It does not decide whether a chunk may be captured, prove that the bytes are the real server's
 * authoritative state, or send anything.
 *
 * <p>Server thread only.
 */
public final class ServerChunkCaptures implements ChunkSnapshotSender.Captures {
	/** The real server's levels, by dimension. */
	public interface Levels {
		ServerLevel level(Identifier dimension);
	}

	/** The entities that belong to one chunk at the captured boundary. */
	public interface Entities {
		List<? extends Entity> entities(ServerLevel level, ChunkPos position);
	}

	private final Levels levels;
	private final Entities entities;
	private final ServerChunkRandoms randoms;
	private final CanonicalReader.Limits limits;

	/** Columns already reported as unreadable, so a column that stays queued is named once rather than every tick. */
	private final java.util.Set<String> warnedColumns = java.util.concurrent.ConcurrentHashMap.newKeySet();

	public ServerChunkCaptures(Levels levels, Entities entities, ServerChunkRandoms randoms,
			CanonicalReader.Limits limits) {
		this.levels = Objects.requireNonNull(levels, "levels");
		this.entities = Objects.requireNonNull(entities, "entities");
		this.randoms = Objects.requireNonNull(randoms, "randoms");
		this.limits = Objects.requireNonNull(limits, "limits");
	}

	@Override
	public ChunkSnapshotSender.Captures.Captured capture(ChunkHashComparer.ChunkKey chunk,
			ChunkSnapshotSender.Boundary boundary) {
		return capture(chunk, boundary, Set.of());
	}

	@Override
	public ChunkSnapshotSender.Captures.Captured capture(ChunkHashComparer.ChunkKey chunk,
			ChunkSnapshotSender.Boundary boundary, Set<UUID> carriedMembers) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(boundary, "boundary");
		Objects.requireNonNull(carriedMembers, "carriedMembers");
		ServerLevel level = levels.level(chunk.dimension());
		// Nothing has been read yet on any of these, so a caller may give the tick's capture back.
		if (level == null) return decline(chunk, "level missing");
		if (level.isHandlingTick()) return decline(chunk, "level handling a tick");
		LevelChunk loaded = level.getChunkSource().getChunkNow(chunk.position().x(), chunk.position().z());
		if (loaded == null) return decline(chunk, "chunk not loaded");
		// A snapshot names a completed tick of a running simulation. Offload covers chunks the server does not
		// simulate, so a chunk outside scheduled dispatch range still captures; only a capture off the server thread,
		// a chunk the level no longer holds and a level that is not running scheduled ticks have no boundary to name.
		var eligibility = NativeSchedulerEligibility.inspect(level, loaded);
		if (!captureAllowed(eligibility)) {
			// While a level is frozen every tick spends the chain's one capture here, so the refusal is worth a line.
			CoWorldLog.debug("[sync] capture refused eligibility={} dimension={} chunk={}", eligibility,
				chunk.dimension(), chunk.position());
			return decline(chunk, "eligibility " + eligibility);
		}
		randoms.adopt(chunk);
		try {
			var carrying = withoutEntities(entities.entities(level, chunk.position()), carriedMembers);
			var captured = ChunkSnapshotCapture.captureAtTickTail(level, loaded, boundary.completedTick(), carrying,
				randoms.partitions(chunk.dimension()));
			warnedColumns.remove(chunk.dimension() + "@" + chunk.position());
			var identities = carrying.stream().map(Entity::getUUID).toList();
			// A unit that still carries an identity a group payload of this same boundary named is one a destination
			// can refuse as REFUSED_IDENTITY_IN_USE, so the line names the unit and the identities before that refusal
			// has to be read for them. Only a capture that was taken reaches this: a declined unit is never sent, so it
			// cannot meet that refusal.
			GroupedBoundary.reportCarried(chunk.dimension(), boundary.completedTick(), chunk.position().x(),
				chunk.position().z(), identities, identity -> identity);
			return ChunkSnapshotSender.Captures.Captured.of(captured, identities);
		} catch (NeighborUpdateBoundary.Pending pending) {
			// The queue is level-global and the guard runs before the first section is written, so nothing of this
			// attempt was spent and the sender may give the tick's capture back. Declining one unit is the doc's
			// answer; letting it out would abort the whole tick's snapshot planning for every session.
			CoWorldLog.debug("[sync] snapshot capture declined: neighbor updates pending stack={} addedThisLayer={} count={}",
				pending.counts().stack(), pending.counts().addedThisLayer(), pending.counts().count());
			return decline(chunk, "neighbor updates pending");
		} catch (PublishedLightGate.Busy busy) {
			// A column whose light has not settled is a tail this capture cannot read, and the sender asks again on a
			// later tick. Letting it out would abort the whole tick's snapshot planning for every session over one
			// column. The gate's own refusal is the engine's normal one-shot answer and stays at debug; a column that
			// stays queued is worth one warning, not one per tick for as long as it lasts.
			if (busy.gate()) {
				CoWorldLog.debug("[sync] snapshot capture declined: light publication busy");
			} else if (warnedColumns.add(chunk.dimension() + "@" + chunk.position())) {
				CoWorldLog.warn("[sync] snapshot capture declined chunk={},{} reason={}", chunk.position().x(),
					chunk.position().z(), busy.getMessage());
			}
			// The blocks, the entities and the queues were already written before the light read was refused, so this
			// attempt spent the work the caller's budget bounds and must not give it back.
			AdapterLog.logDeclined(chunk.dimension(), "light publication busy");
			return ChunkSnapshotSender.Captures.Captured.declined(true, "light publication busy");
		}
	}

	/** A refusal that read nothing, named in the adapter's own line before it is answered. */
	private static ChunkSnapshotSender.Captures.Captured decline(ChunkHashComparer.ChunkKey chunk, String reason) {
		AdapterLog.logDeclined(chunk.dimension(), reason);
		return ChunkSnapshotSender.Captures.Captured.declined(false, reason);
	}

	/**
	 * Whether a capture can name a boundary for a chunk the scheduler reports this way. The two cases a capture keeps
	 * are a chunk eligible for scheduled dispatch and a chunk outside dispatch range: offload covers chunks the server
	 * does not simulate, so only the cases with no running simulation behind them are refused. The check is a whitelist
	 * rather than a list of refusals, so a value added to the observation is refused until it is named here.
	 */
	static boolean captureAllowed(NativeSchedulerEligibility eligibility) {
		Objects.requireNonNull(eligibility, "eligibility");
		return eligibility == NativeSchedulerEligibility.ELIGIBLE_FOR_SCHEDULED_DISPATCH
			|| eligibility == NativeSchedulerEligibility.CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED;
	}

	/**
	 * The chunk's entities without the members an entity group carries in its own payload. A member whose position
	 * lies in this chunk is still the group's, and the group is installed whole at the destination.
	 */
	static List<? extends Entity> withoutEntities(List<? extends Entity> entities, Set<UUID> carriedMembers) {
		return without(entities, Entity::getUUID, carriedMembers);
	}

	/**
	 * The items whose identity the carried set does not name. The capture only has entities, but the decision is about
	 * identities, so it is decided here where it can be proven without a level.
	 */
	static <T> List<T> without(List<T> items, java.util.function.Function<T, UUID> identity,
			Set<UUID> carriedMembers) {
		Objects.requireNonNull(items, "items");
		Objects.requireNonNull(identity, "identity");
		Objects.requireNonNull(carriedMembers, "carriedMembers");
		if (carriedMembers.isEmpty()) return items;
		var kept = new java.util.ArrayList<T>(items.size());
		for (T item : items) {
			if (!carriedMembers.contains(identity.apply(item))) kept.add(item);
		}
		return kept;
	}
}
