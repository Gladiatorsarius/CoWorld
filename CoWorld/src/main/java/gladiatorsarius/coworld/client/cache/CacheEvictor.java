package gladiatorsarius.coworld.client.cache;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Set;

import gladiatorsarius.coworld.common.sync.CacheEvictionFlow;
import gladiatorsarius.coworld.common.sync.CacheEvictionGuard;
import gladiatorsarius.coworld.common.sync.CachePins;
import gladiatorsarius.coworld.common.sync.CacheUsage;
import gladiatorsarius.coworld.common.sync.CacheUseIndex;
import gladiatorsarius.coworld.common.sync.SyncAllowance;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;

/**
 * The client's serialized cache worker: the one ledger every cache writer shares, the persisted
 * use counters that rank directories, and the whole-directory eviction that keeps the cache inside
 * the client's disk allowance.
 *
 * <p>One instance per game directory. Every method runs on that worker's thread, so the use index,
 * the ledger and the eviction passes cannot interleave with each other. A directory a session uses
 * is pinned through {@link #pin(SyncIdentity)} and stays out of eviction until that pin closes.
 */
public final class CacheEvictor {
	/** Confirmed bytes and the whole directories one {@link #makeRoom} call removed. */
	public record Result(long reclaimedBytes, long creditedBytes, int removedDirectories) {
	}

	private final Path root;
	private final SyncAllowance allowance;
	private final CacheUseIndex uses;
	private final CachePins pins;
	private final CacheEvictionFlow flow;

	private CacheEvictor(Path root, SyncAllowance allowance, CacheUseIndex uses, CachePins pins,
						 CacheEvictionFlow flow) {
		this.root = root;
		this.allowance = allowance;
		this.uses = uses;
		this.pins = pins;
		this.flow = flow;
	}

	/**
	 * Opens the worker over a cache root that already has a use index, with the stored bytes counted
	 * against the allowance. A missing or unreadable index is a repair, not an empty cache, so it
	 * fails instead of starting a new ranking.
	 */
	public static CacheEvictor open(Path cacheRoot, long allowanceBytes, CachePins pins)
		throws IOException, SyncFailure {
		Path root = requireRoot(cacheRoot);
		CacheUseIndex uses = new CacheUseIndex(root);
		long committed = CacheUsage.committedBytes(root);
		SyncAllowance allowance = allowance(allowanceBytes, committed);
		uses.readUses();
		return new CacheEvictor(root, allowance, uses, Objects.requireNonNull(pins),
			new CacheEvictionFlow(root, new CacheEvictionGuard(root, uses, pins), allowance, pins));
	}

	/**
	 * The first setup of a cache root: publishes an empty use index. Never use it to recover a root
	 * whose index is missing or unreadable, because that would rank every cache as never used.
	 */
	public static CacheEvictor create(Path cacheRoot, long allowanceBytes, CachePins pins)
		throws IOException, SyncFailure {
		Path root = requireRoot(cacheRoot);
		CacheUseIndex uses = new CacheUseIndex(root);
		SyncAllowance allowance = allowance(allowanceBytes, CacheUsage.committedBytes(root));
		uses.initialize(allowance);
		return new CacheEvictor(root, allowance, uses, Objects.requireNonNull(pins),
			new CacheEvictionFlow(root, new CacheEvictionGuard(root, uses, pins), allowance, pins));
	}

	public Path root() {
		return root;
	}

	public SyncAllowance allowance() {
		return allowance;
	}

	public Path directory(SyncIdentity identity) {
		return uses.directory(identity);
	}

	/** Bumps and persists the directory's use counter. A failure here must not be treated as recorded. */
	public long recordUse(SyncIdentity identity) throws IOException, SyncFailure {
		return uses.recordUse(identity, allowance);
	}

	public CachePins.Pin pin(SyncIdentity identity) {
		return pins.acquire(uses.directory(identity));
	}

	/**
	 * Frees room for {@code requiredBytes} of new cache data: abandoned staging first, then whole
	 * inactive caches oldest first. {@code activeRevisions} names the staging revisions a writer is
	 * still using, by their directory name. The caller keeps every directory it uses pinned and
	 * decides whether the remaining data can fit.
	 */
	public Result makeRoom(long requiredBytes, Set<String> activeRevisions) throws IOException {
		long swept = flow.sweepAbandonedStaging(activeRevisions);
		CacheEvictionFlow.Result evicted = flow.evictFor(requiredBytes);
		return new Result(Math.addExact(swept, evicted.reclaimedBytes()),
			Math.addExact(swept, evicted.creditedBytes()), evicted.removedDirectories());
	}

	/**
	 * A declared allowance below the bytes already stored would leave the ledger unusable, so the
	 * stored bytes become the capacity and eviction brings it back down.
	 */
	private static SyncAllowance allowance(long allowanceBytes, long committed) {
		if (allowanceBytes < 0) throw new IllegalArgumentException("negative disk allowance");
		return new SyncAllowance(Math.max(allowanceBytes, committed), committed);
	}

	private static Path requireRoot(Path cacheRoot) {
		if (cacheRoot == null || !cacheRoot.isAbsolute() || !cacheRoot.equals(cacheRoot.normalize())
			|| cacheRoot.getParent() == null) {
			throw new IllegalArgumentException(
				"cache root must be a normalized absolute directory below the filesystem root");
		}
		return cacheRoot;
	}
}
