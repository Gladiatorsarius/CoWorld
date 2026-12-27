package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** LRU ordering only. A result is not a reservation or permission to delete. */
final class CacheEvictionOrder {
	private static final Comparator<Ranked> OLDEST_FIRST = Comparator.comparingLong(Ranked::counter)
		.thenComparing(entry -> entry.identity().serverId(), CacheEvictionOrder::compareUuid)
		.thenComparing(entry -> entry.identity().worldId(), CacheEvictionOrder::compareUuid);

	private final CacheUseIndex uses;
	private final CachePins pins;

	CacheEvictionOrder(CacheUseIndex uses, CachePins pins) {
		this.uses = uses;
		this.pins = pins;
	}

	/** Caller supplies the inventory of complete server/world cache directories, not revisions. */
	List<SyncIdentity> candidates(Collection<SyncIdentity> inventory) throws IOException {
		return candidates(inventory, uses::readUses);
	}

	/** Use the same verified root handle that supplied the inventory. */
	List<SyncIdentity> candidates(Collection<SyncIdentity> inventory, SecureDirectoryStream<Path> root)
			throws IOException {
		return candidates(inventory, () -> uses.readUses(root));
	}

	private List<SyncIdentity> candidates(Collection<SyncIdentity> inventory, UseReader reader) throws IOException {
		var distinct = Set.copyOf(inventory);
		List<Ranked> ranked;
		synchronized (uses) {
			var counters = reader.read();
			synchronized (pins) {
				ranked = distinct.stream()
					.filter(identity -> !pins.isPinned(uses.directory(identity)))
					.map(identity -> new Ranked(identity, counters.getOrDefault(identity, 0L)))
					.toList();
			}
		}
		return ranked.stream().sorted(OLDEST_FIRST).map(Ranked::identity).toList();
	}

	private static int compareUuid(UUID first, UUID second) {
		int high = Long.compareUnsigned(first.getMostSignificantBits(), second.getMostSignificantBits());
		return high != 0 ? high : Long.compareUnsigned(first.getLeastSignificantBits(), second.getLeastSignificantBits());
	}

	@FunctionalInterface
	private interface UseReader {
		Map<SyncIdentity, Long> read() throws IOException;
	}

	private record Ranked(SyncIdentity identity, long counter) { }
}
