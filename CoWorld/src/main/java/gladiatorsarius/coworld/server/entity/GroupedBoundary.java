package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * The entity identities a group payload named at one completed boundary, so a unit captured at that same boundary can
 * say whether it still carries one of them.
 *
 * <p>The design keeps a group's members out of the chunk snapshots of the boundary that carried them, but this tree has
 * no such exclusion in the capture path: the capture interface offers a carried-member set and nothing on the server
 * passes one. So a unit can carry a member a group payload of the same boundary also names, and a destination that
 * meets it refuses it as {@code REFUSED_IDENTITY_IN_USE}, because it already holds the entity in the chunk the group
 * installed it into, and retries it until the attempt ends. Run 53047510115 shows the shape: one pig, 5a1e7874,
 * held in -35,6 while the unit for -35,5 was refused, one identity-in-use line for it and six snapshot refusals.
 *
 * <p>This is a diagnostic, not a rule: it records what a boundary named and answers whether a captured unit still
 * carries it. It remembers a bounded number of boundaries, because a server that runs for hours must not keep one set
 * per tick it ever completed, and the server clears it when it stops.
 */
public final class GroupedBoundary {
	/** How many boundaries are remembered before the whole set is dropped and refilled. */
	static final int MAX_BOUNDARIES = 64;

	private static final Map<String, Set<UUID>> BY_BOUNDARY = new ConcurrentHashMap<>();

	private GroupedBoundary() {
	}

	/** Records the identities one group payload named at this boundary. */
	public static void record(Identifier dimension, long completedTick, Collection<UUID> members) {
		if (members.isEmpty()) return;
		if (BY_BOUNDARY.size() >= MAX_BOUNDARIES) BY_BOUNDARY.clear();
		BY_BOUNDARY.computeIfAbsent(key(dimension, completedTick), ignored -> ConcurrentHashMap.newKeySet())
			.addAll(members);
	}

	/** The identities the group payloads of this boundary named, empty when it named none. */
	public static Set<UUID> at(Identifier dimension, long completedTick) {
		return BY_BOUNDARY.getOrDefault(key(dimension, completedTick), Set.of());
	}

	/**
	 * Names, once, the identities a captured unit still carries that a payload of the same boundary also named. The
	 * boundary is asked first: a boundary that named nothing costs one map lookup and the key string that lookup
	 * builds, and filters nothing. This runs on the capture path, once per unit per tick.
	 */
	public static <T> void reportCarried(Identifier dimension, long completedTick, int unitX, int unitZ,
			List<T> carrying, Function<T, UUID> identity) {
		var grouped = at(dimension, completedTick);
		if (grouped.isEmpty() || carrying.isEmpty()) return;
		var shared = new LinkedHashSet<UUID>();
		for (T item : carrying) {
			var id = identity.apply(item);
			if (grouped.contains(id)) shared.add(id);
		}
		if (shared.isEmpty()) return;
		CoWorldLog.info("[sync] capture carries a grouped entity dimension={} tick={} chunk={},{} entities={}"
			+ " uuids={}", dimension, completedTick, unitX, unitZ, shared.size(), shared);
	}

	/** Forgets every recorded boundary. The server calls this when it stops, and tests call it before they start. */
	public static void clear() {
		BY_BOUNDARY.clear();
	}

	private static String key(Identifier dimension, long completedTick) {
		return dimension + "@" + completedTick;
	}
}
