package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The entity identities the units one session has carried, so a unit that carries an identity another unit of the same
 * session already carried can be named.
 *
 * <p>A unit's entities are selected by each entity's own block position, so an entity is in exactly one unit at a time -
 * but the units of one attempt are captured at different completed ticks, and a mob that crosses a chunk border between
 * two of those captures is in both snapshots. The destination creates it from whichever snapshot lands first and then
 * refuses the whole second unit as {@code REFUSED_IDENTITY_IN_USE}, which is enough to fail a prepare stage: runs
 * 53048244126 (PR #585) and 53048259647 (PR #588) each lost a prepare to a bat held in the neighbouring chunk, with the
 * two units captured 2, 7 and 22 ticks apart.
 *
 * <p>This is a diagnostic: it records what a session's units carried and answers the pair. The two boundaries travel
 * with it, because two units naming one identity at different boundaries is what proves the entity moved between the
 * captures rather than two entities sharing a UUID. One index per session, bounded, forgotten when the sender retires
 * the session.
 */
final class CrossUnitIdentities {
	/** How many identities one session's index holds before it is emptied and refilled. */
	static final int MAX_IDENTITIES = 8192;

	private final Map<UUID, Map<UUID, Unit>> bySession = new HashMap<>();

	/**
	 * One unit that carried an identity: the chunk it was captured for, and the boundary it was captured at. Both the
	 * tick and the version are kept, so a collision names the window the entity moved in.
	 */
	record Unit(ChunkHashComparer.ChunkKey key, long tick, long version) {
	}

	/** An identity two units of one session both carried, with the unit that carried it first. */
	record Collision(UUID identity, ChunkHashComparer.ChunkKey key, Unit other) {
	}

	/**
	 * Records this unit's identities and answers the first one another unit of the same session already carried. One
	 * answer per unit: a unit with several duplicated identities is one finding, and the first pair names the window the
	 * two captures were taken in. A re-capture of the same chunk is not a collision with itself.
	 */
	Optional<Collision> report(UUID sessionId, ChunkHashComparer.ChunkKey key,
			ChunkSnapshotSender.Boundary boundary, List<UUID> identities) {
		if (identities.isEmpty()) return Optional.empty();
		var index = bySession.computeIfAbsent(Objects.requireNonNull(sessionId, "session"), id -> new HashMap<>());
		Optional<Collision> collision = Optional.empty();
		for (UUID identity : identities) {
			var other = index.get(identity);
			if (other != null && !other.key().equals(key)) {
				collision = Optional.of(new Collision(identity, key, other));
				break;
			}
		}
		if (index.size() + identities.size() > MAX_IDENTITIES) index.clear();
		var unit = new Unit(key, boundary.completedTick(), boundary.version());
		for (UUID identity : identities) index.putIfAbsent(identity, unit);
		return collision;
	}

	/** Forgets everything a session's units carried. The sender calls this when it retires the session. */
	void forget(UUID sessionId) {
		bySession.remove(sessionId);
	}

	/** How many identities this session's index holds, for a test that checks the bound. */
	int size(UUID sessionId) {
		var index = bySession.get(sessionId);
		return index == null ? 0 : index.size();
	}
}
