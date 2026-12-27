package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Header;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Target;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Routes one installed cycle's changed chunks to the sessions that need them. Run on the real server's serialized
 * thread, after installation and before the caller encodes anything; this class chooses recipients, it does not
 * encode, send, retry or own a transport.
 *
 * <p>A changed chunk goes to every session whose view or cache holds it, except the session that produced it: the
 * producer already has that result, and another owner's result is relayed rather than simulated here. A chunk that
 * reached nobody, and every entity-group record, which belongs to the entity path rather than this one, are reported
 * as unrouted instead of being dropped silently. A session is never sent a chunk version it already received, so a
 * repeated plan of the same cycle delivers nothing; the record of what was delivered is pruned to the recipients this
 * call routed, so it stays bounded by the current view.
 *
 * <p>The caller supplies each session's chunk set and the producing session, and remains responsible for ownership,
 * authorization, the per-recipient envelope and the delivery itself. Nothing here decides that a recipient's cache is
 * caught up or that a chunk is visible to a player.
 */
public final class ResultBroadcaster {
	/** One session that could receive results, with the chunks its view or cache holds. */
	public record Subscriber(UUID session, Set<Chunk> chunks) {
		public Subscriber {
			Objects.requireNonNull(session, "session");
			chunks = Set.copyOf(chunks);
		}
	}

	/** Which targets each session receives, and the changed targets that went to nobody. */
	public record Plan(Map<UUID, Set<Target>> deliveries, Set<Target> unrouted) {
		public Plan {
			var copy = new HashMap<UUID, Set<Target>>();
			deliveries.forEach((session, targets) -> copy.put(session, Set.copyOf(targets)));
			deliveries = Map.copyOf(copy);
			unrouted = Set.copyOf(unrouted);
		}
	}

	// Chunk version last routed to each session; pruned to the recipients of the most recent plan.
	private Map<UUID, Map<Chunk, Long>> delivered = Map.of();

	/**
	 * Route one installed cycle. {@code producer} is the session that produced it, and {@code subscribers} carries
	 * every other session's chunk set for this moment.
	 */
	public Plan plan(Header header, Map<Target, Change> records, UUID producer, List<Subscriber> subscribers) {
		Objects.requireNonNull(header, "header");
		Objects.requireNonNull(records, "records");
		Objects.requireNonNull(producer, "producer");
		Objects.requireNonNull(subscribers, "subscribers");
		if (!records.keySet().equals(header.inventory())) throw new IllegalArgumentException("records do not match the inventory");
		var sessions = new HashSet<UUID>();
		for (Subscriber subscriber : subscribers) {
			if (!sessions.add(subscriber.session())) throw new IllegalArgumentException("duplicate subscriber session");
		}
		var deliveries = new HashMap<UUID, Set<Target>>();
		var unrouted = new HashSet<Target>();
		var next = new HashMap<UUID, Map<Chunk, Long>>();
		for (Target target : header.inventory()) {
			if (!(target instanceof Chunk chunk)) {
				unrouted.add(target);
				continue;
			}
			long version = version(header, chunk);
			boolean routed = false;
			for (Subscriber subscriber : subscribers) {
				if (subscriber.session().equals(producer) || !subscriber.chunks().contains(chunk)) continue;
				Long previous = delivered.getOrDefault(subscriber.session(), Map.of()).get(chunk);
				if (previous != null && previous >= version) continue;
				deliveries.computeIfAbsent(subscriber.session(), session -> new LinkedHashSet<>()).add(target);
				next.computeIfAbsent(subscriber.session(), session -> new HashMap<>()).put(chunk, version);
				routed = true;
			}
			if (!routed) unrouted.add(target);
		}
		delivered = next;
		return new Plan(deliveries, unrouted);
	}

	private static long version(Header header, Chunk chunk) {
		for (Frontier frontier : header.frontiers().values()) {
			var boundary = frontier.chunks().get(chunk);
			if (boundary != null) return boundary.version();
		}
		throw new IllegalArgumentException("chunk is not in the cycle frontier");
	}
}
