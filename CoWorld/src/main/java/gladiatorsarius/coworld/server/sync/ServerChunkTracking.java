package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Tracks the chunks whose snapshot or transfer is in flight, so their versions advance while they travel.
 *
 * <p>docs/sync.md requires capturing a snapshot at an identified tick and tracking every later change while it is in
 * transit. The first attempt tracked a chunk by capturing it every tick and comparing the capture, which measured at
 * roughly 36 ms per tracked chunk per tick - about 70% of a tick - and cannot be paid on a production path. Detection is
 * therefore driven by {@link ServerChunkMarks}: a caller marks the family it saw change, and a tick consumes the marks
 * and moves the version. A quiet tracked chunk costs one set test and one field write, and the full capture happens
 * only when a snapshot is actually sent.
 *
 * <p>Cost is bounded by design: only chunks a caller tracked are ever looked at, a chunk is released when its transfer
 * completes or aborts and when it unloads, a session's chunks are released when the session ends, the tracked set has a
 * hard limit and refuses to grow rather than tracking without bound, and a tracker with nothing tracked does nothing at
 * all - so a server nobody is offloading from pays nothing.
 *
 * <p>The set is keyed per dimension by the packed chunk position, and each entry holds the two objects its tick moves -
 * the marks it is watched in and the boundary it is anchored at - by reference. A tracked chunk's tick is therefore one
 * set test and one field write: no {@code ChunkKey} hash, no map lookup and no key allocation per tracked chunk per
 * tick. What that costs is stated rather than hidden: two references per tracked chunk for as long as it is tracked, and
 * the entry must be dropped when the boundary it holds is dropped, which is why {@link #release} and
 * {@link #releaseSession} drop the version with the entry.
 *
 * <p>What this cannot see is what nothing marks: a change no caller marks keeps the version, and a snapshot taken from
 * such a chunk would describe state its version does not distinguish. The marks are the coverage.
 *
 * <p>Server thread only.
 */
public final class ServerChunkTracking {
	/** What one tracked tick did to a chunk. */
	public enum Outcome {
		/** The chunk was marked as changed: its version advanced by one for this tick. */
		CHANGED,
		/** Nothing marked the chunk as changed: the tick moved and the version stayed. */
		UNCHANGED,
		/** The chunk is not tracked, so nothing was recorded. */
		UNTRACKED
	}

	/**
	 * One tracked chunk: the session holding it, and the two objects its tick moves.
	 *
	 * <p>Both are resolved once, when the chunk starts being tracked, and held by reference because neither is replaced
	 * while the chunk is tracked: a mark is an {@link EnumSet} that {@link ServerChunkMarks} mutates in place, and a
	 * boundary is a {@link ServerChunkVersions.Stamps} that {@link ServerChunkVersions} mutates in place. Neither class
	 * hands out a second object for a chunk it already holds one for, so the references cannot go stale while the entry
	 * is in the set, and the entry leaves the set in the same call that drops the stamps.
	 */
	private static final class Tracked {
		private final UUID session;
		private final EnumSet<ServerChunkMarks.Family> families;
		private final ServerChunkVersions.Stamps boundary;

		private Tracked(UUID session, EnumSet<ServerChunkMarks.Family> families,
				ServerChunkVersions.Stamps boundary) {
			this.session = session;
			this.families = families;
			this.boundary = boundary;
		}
	}

	private final ServerChunkVersions versions;
	private final ServerChunkMarks marks;
	private final int limit;
	private final Map<Identifier, Long2ObjectOpenHashMap<Tracked>> byDimension = new HashMap<>();
	private int tracked;

	public ServerChunkTracking(ServerChunkVersions versions, ServerChunkMarks marks, int limit) {
		this.versions = Objects.requireNonNull(versions, "versions");
		this.marks = Objects.requireNonNull(marks, "marks");
		if (limit <= 0) throw new IllegalArgumentException("invalid tracking limit");
		this.limit = limit;
	}

	/** Whether a snapshot of this chunk is in flight, which is what owns its anchor. */
	public boolean tracks(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		Long2ObjectOpenHashMap<Tracked> positions = byDimension.get(chunk.dimension());
		return positions != null && positions.containsKey(pack(chunk.position().x(), chunk.position().z()));
	}

	/**
	 * Start tracking this chunk for a session, at the boundary its state is taken from. No capture happens here: the
	 * caller has just sent a snapshot, and the marks start clean.
	 *
	 * <p>The boundary and the marks are resolved here rather than on the tick path, which is what makes a tracked
	 * chunk's tick a set test and a field write.
	 *
	 * @return false when the set is full or the chunk is already tracked
	 */
	public boolean track(ChunkHashComparer.ChunkKey chunk, UUID session, long completedTick) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(session, "session");
		Long2ObjectOpenHashMap<Tracked> positions = byDimension.get(chunk.dimension());
		long position = pack(chunk.position().x(), chunk.position().z());
		if (positions != null && positions.containsKey(position)) return false;
		if (tracked >= limit) return false;
		versions.anchor(chunk, completedTick, 0L);
		EnumSet<ServerChunkMarks.Family> families = marks.watch(chunk);
		ServerChunkVersions.Stamps boundary = versions.stamps(chunk);
		if (boundary == null) throw new IllegalStateException("a tracked chunk has no boundary");
		if (positions == null) {
			positions = new Long2ObjectOpenHashMap<>();
			byDimension.put(chunk.dimension(), positions);
		}
		positions.put(position, new Tracked(session, families, boundary));
		tracked++;
		return true;
	}

	/** Consume this chunk's marks and move its boundary. Nothing is captured. */
	public Outcome tick(ChunkHashComparer.ChunkKey chunk, long completedTick) {
		Objects.requireNonNull(chunk, "chunk");
		Long2ObjectOpenHashMap<Tracked> positions = byDimension.get(chunk.dimension());
		if (positions == null) return Outcome.UNTRACKED;
		Tracked entry = positions.get(pack(chunk.position().x(), chunk.position().z()));
		return entry == null ? Outcome.UNTRACKED : tickTracked(entry, completedTick);
	}

	/**
	 * Consume every tracked chunk's marks for this completed tick. This is the tick loop itself, so a per-tick caller
	 * does not have to copy the tracked set to walk it; a chunk this is not tracking costs nothing either way.
	 *
	 * <p>The walk reads each entry's own marks and boundary rather than looking them up again by key: every chunk in the
	 * loop is tracked by construction, so the probe {@link #tick} needs is one hash of the chunk's key per tracked chunk
	 * per tick that this loop does not pay, and the entry it walks is the entry that was resolved when the chunk started
	 * being tracked.
	 */
	public void tickAll(long completedTick) {
		for (Long2ObjectOpenHashMap<Tracked> positions : byDimension.values()) {
			var entries = positions.long2ObjectEntrySet().fastIterator();
			while (entries.hasNext()) tickTracked(entries.next().getValue(), completedTick);
		}
	}

	/** One tracked chunk's tick, without the probe that asks whether it is tracked at all. */
	private Outcome tickTracked(Tracked entry, long completedTick) {
		if (!marks.takeMarked(entry.families)) {
			return versions.unchangedAt(entry.boundary, completedTick) ? Outcome.UNCHANGED : Outcome.UNTRACKED;
		}
		return versions.advanceAt(entry.boundary, completedTick) ? Outcome.CHANGED : Outcome.UNTRACKED;
	}

	/** Every tracked chunk, for a caller that needs to look at the set itself. */
	public java.util.Set<ChunkHashComparer.ChunkKey> tracked() {
		Set<ChunkHashComparer.ChunkKey> chunks = new LinkedHashSet<>();
		for (var dimension : byDimension.entrySet()) {
			var positions = dimension.getValue().long2ObjectEntrySet().fastIterator();
			while (positions.hasNext()) {
				long position = positions.next().getLongKey();
				chunks.add(new ChunkHashComparer.ChunkKey(dimension.getKey(),
					new ChunkPos((int) (position >> 32), (int) position)));
			}
		}
		return chunks;
	}

	/**
	 * Stop tracking one chunk: its transfer completed, aborted, or the chunk unloaded.
	 *
	 * <p>The version goes with it. A chunk that unloads and comes back cannot be trusted to have changed nothing while
	 * it was gone - its saved scheduled ticks come back without a mark - so a stale version must not survive to be read
	 * as a boundary. Tracking it again anchors a fresh version from the state that is sent then.
	 */
	public boolean release(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		Long2ObjectOpenHashMap<Tracked> positions = byDimension.get(chunk.dimension());
		boolean wasTracked = positions != null && positions.remove(pack(chunk.position().x(), chunk.position().z())) != null;
		if (positions != null && positions.isEmpty()) byDimension.remove(chunk.dimension());
		marks.unwatch(chunk);
		versions.drop(chunk);
		if (wasTracked) tracked--;
		return wasTracked;
	}

	/** Stop tracking everything one session held: it ended. */
	public int releaseSession(UUID session) {
		Objects.requireNonNull(session, "session");
		int dropped = 0;
		var dimensions = byDimension.entrySet().iterator();
		while (dimensions.hasNext()) {
			var dimension = dimensions.next();
			Long2ObjectOpenHashMap<Tracked> positions = dimension.getValue();
			var entries = positions.long2ObjectEntrySet().iterator();
			while (entries.hasNext()) {
				var entry = entries.next();
				if (!entry.getValue().session.equals(session)) continue;
				long position = entry.getLongKey();
				entries.remove();
				var chunk = new ChunkHashComparer.ChunkKey(dimension.getKey(),
					new ChunkPos((int) (position >> 32), (int) position));
				marks.unwatch(chunk);
				versions.drop(chunk);
				dropped++;
			}
			if (positions.isEmpty()) dimensions.remove();
		}
		tracked -= dropped;
		return dropped;
	}

	/** How many chunks are tracked. */
	public int trackedCount() {
		return tracked;
	}

	/** One chunk position as a long, exact for every int chunk coordinate, which is the key the set is kept under. */
	private static long pack(int chunkX, int chunkZ) {
		return ((long) chunkX << 32) ^ (chunkZ & 0xffffffffL);
	}
}
