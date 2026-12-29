package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;

import net.minecraft.resources.Identifier;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The cheap change marks that replace a per-tick full capture.
 *
 * <p>A full capture of a tracked chunk measured at roughly 36 ms, about 70% of a tick, which cannot be paid every tick
 * for every tracked chunk. What a version actually needs to know is only whether the chunk changed, and each family of
 * change can say so far more cheaply than a capture can: a block-state write, a block-entity change, an entity entering,
 * leaving or moving inside the chunk, and a scheduled tick being added or removed.
 *
 * <p>This holds one bit per watched chunk per family. A caller marks the family it saw change; a tick consumes the marks
 * and reports whether anything changed, clearing them. A quiet chunk costs a map lookup and nothing else, so tracking
 * costs what the marks cost rather than what a capture costs.
 *
 * <p>What it cannot see is stated rather than hidden: a change no caller marks is invisible, and a chunk whose contents
 * change through a path nothing marks keeps its version. The capture itself stays where it belongs, in the sender, once
 * per snapshot actually sent.
 *
 * <p>Server thread only.
 */
public final class ServerChunkMarks {
	/** The families of change a snapshot's version has to account for. */
	public enum Family {
		/** A block state changed in the chunk. */
		BLOCK,
		/** A block entity's data changed, with or without a block state change. */
		BLOCK_ENTITY,
		/** An entity was added, removed, or moved into or out of the chunk. */
		ENTITY,
		/** A block or fluid tick was scheduled or removed. */
		SCHEDULED_TICK
	}

	private static volatile ServerChunkMarks installed;

	/**
	 * Which dimension each level's scheduled-tick container belongs to.
	 *
	 * <p>A scheduled tick is the one change that arrives without a level: it is handed to the level's own tick
	 * container, which knows nothing but its filter. The container is registered here when its level is created, so a
	 * scheduled tick can name the chunk it belongs to. Keys are weak, so a level that goes away takes its entries with
	 * it. A container that is not registered marks nothing rather than guessing a dimension.
	 */
	private static volatile Source[] TICK_SOURCES = new Source[0];

	/** Guards registration, which happens once per level rather than on any tick path. */
	private static final Object TICK_SOURCES_LOCK = new Object();

	/**
	 * One level's scheduled-tick container, held weakly so a level that goes away takes its entry with it.
	 *
	 * <p>An array of these rather than a synchronized {@code WeakHashMap}: registration happens once per level, but the
	 * lookup happens on every scheduled tick, and a lookup may not take a lock or hash an identity the map then has to
	 * expunge. A server holds a handful of levels, so the scan is a few weak reads.
	 */
	private record Source(WeakReference<Object> container, Identifier dimension) {
		boolean names(Object candidate) {
			return container.get() == candidate;
		}
	}

	/**
	 * The watched chunks, per dimension, keyed by the packed chunk position instead of a {@link ChunkHashComparer.ChunkKey}.
	 * A native entry point runs on every changed block, block entity, scheduled tick and entity move, so it may not
	 * build a key object per event: the packed position is the same map entry a {@code ChunkKey} names, reached without
	 * allocating, and the outer map is the dimension lookup that key would have hashed anyway.
	 */
	private final Map<Identifier, Long2ObjectOpenHashMap<EnumSet<Family>>> marks = new HashMap<>();

	/**
	 * Makes the native entry points report to this instance. Call once the chain exists, the way
	 * {@code BandChangeTrigger.install} does, because a mixin cannot hold an instance.
	 */
	public static void install(ServerChunkMarks marks) {
		installed = Objects.requireNonNull(marks, "marks");
	}

	/** Whether an instance is installed; the native entry points do nothing when none is. */
	static boolean watchingInstalled() {
		return installed != null;
	}

	/** Stops reporting, so a stopped server marks nothing. */
	public static void clear() {
		installed = null;
		DEPARTURES.clear();
	}

	/**
	 * A block state change in a resident chunk, from the mixin that already reports the same change to the band
	 * trigger. It does nothing at all while nothing is watched, so a server with no transfer in flight pays one
	 * volatile read per changed block.
	 */
	public static void onBlockStateChanged(Identifier dimension, BlockPos pos) {
		markFromNative(Family.BLOCK, dimension, pos.getX(), pos.getZ());
	}

	/**
	 * A block entity's data changed, from the block entity's own {@code setChanged}. It is separate from the block
	 * state hook because an inventory or a sign changes the chunk without changing any block state.
	 */
	public static void onBlockEntityChanged(Identifier dimension, BlockPos pos) {
		markFromNative(Family.BLOCK_ENTITY, dimension, pos.getX(), pos.getZ());
	}

	/** Record that this chunk changed in this family. An unwatched chunk records nothing. */
	public void mark(ChunkHashComparer.ChunkKey chunk, Family family) {
		Objects.requireNonNull(chunk, "chunk");
		mark(chunk.dimension(), chunk.position().x(), chunk.position().z(), family);
	}

	/** The same mark for a chunk a native entry point already holds as block coordinates. */
	void mark(Identifier dimension, int chunkX, int chunkZ, Family family) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(family, "family");
		Long2ObjectOpenHashMap<EnumSet<Family>> watched = marks.get(dimension);
		if (watched == null) return;
		EnumSet<Family> families = watched.get(pack(chunkX, chunkZ));
		if (families != null) families.add(family);
	}

	/** One chunk's identity as a long, exact for every int chunk coordinate. */
	private static long pack(int chunkX, int chunkZ) {
		return ((long) chunkX << 32) ^ (chunkZ & 0xffffffffL);
	}

	/**
	 * An entity entered, left or moved inside this chunk, from the level's own tracking callbacks.
	 *
	 * <p>Called for every tracked entity event on the server, so it returns before doing anything while nothing is
	 * watched: the cost when no transfer is in flight is one volatile read.
	 */
	public static void onEntityChanged(Identifier dimension, int blockX, int blockZ) {
		markFromNative(Family.ENTITY, dimension, blockX, blockZ);
	}

	/** The one place a native entry point turns a position into a marked chunk, so all three behave alike. */
	private static void markFromNative(Family family, Identifier dimension, int blockX, int blockZ) {
		ServerChunkMarks marks = installed;
		if (marks == null || marks.marks.isEmpty()) return;
		if (dimension == null) return;
		marks.mark(dimension, blockX >> 4, blockZ >> 4, family);
	}

	/** Register a level's scheduled-tick container against the dimension it belongs to. */
	public static void registerTickSource(Object levelTicks, Identifier dimension) {
		Objects.requireNonNull(levelTicks, "levelTicks");
		Objects.requireNonNull(dimension, "dimension");
		synchronized (TICK_SOURCES_LOCK) {
			Source[] current = TICK_SOURCES;
			Source[] updated = new Source[current.length + 1];
			int kept = 0;
			for (Source source : current) {
				Object container = source.container().get();
				if (container == null || container == levelTicks) continue;
				updated[kept++] = source;
			}
			updated[kept] = new Source(new WeakReference<>(levelTicks), dimension);
			TICK_SOURCES = Arrays.copyOf(updated, kept + 1);
		}
	}

	/** Forget a container whose level is going away. */
	public static void unregisterTickSource(Object levelTicks) {
		Objects.requireNonNull(levelTicks, "levelTicks");
		synchronized (TICK_SOURCES_LOCK) {
			Source[] current = TICK_SOURCES;
			Source[] updated = new Source[current.length];
			int kept = 0;
			for (Source source : current) {
				if (source.names(levelTicks)) continue;
				updated[kept++] = source;
			}
			TICK_SOURCES = Arrays.copyOf(updated, kept);
		}
	}

	/** The dimension a level's scheduled-tick container belongs to, or null when it is not registered. */
	private static Identifier dimensionOf(Object levelTicks) {
		for (Source source : TICK_SOURCES) {
			if (source.names(levelTicks)) return source.dimension();
		}
		return null;
	}

	/**
	 * A block or fluid tick was scheduled, from the level's own tick container.
	 *
	 * <p>This is the only place a schedule passes through, so it is the only hook that can see every one. A container
	 * whose level is unknown marks nothing.
	 */
	public static void onScheduledTick(Object levelTicks, BlockPos pos) {
		ServerChunkMarks marks = installed;
		if (marks == null || marks.marks.isEmpty()) return;
		Identifier dimension = dimensionOf(levelTicks);
		if (dimension == null) return;
		markFromNative(Family.SCHEDULED_TICK, dimension, pos.getX(), pos.getZ());
	}

	/** No departure is recorded for an entity. */
	private static final long NO_DEPARTURE = Long.MIN_VALUE;

	/**
	 * The section each entity is leaving, keyed by the entity.
	 *
	 * <p>A primitive-valued map rather than a {@code long[]} per entity: this is written on every tracked entity's
	 * section change, so the record may not allocate. The absent value is outside the range a section packs to, so a
	 * departure from section (0, 0) is still a departure.
	 */
	private static final Object2LongOpenHashMap<java.util.UUID> DEPARTURES = new Object2LongOpenHashMap<>();

	static {
		DEPARTURES.defaultReturnValue(NO_DEPARTURE);
	}

	/**
	 * Remember the section an entity is leaving, from the section manager's own record of it.
	 *
	 * <p>The manager knows the section an entity was registered in; the entity does not, because a move updates its own
	 * position and chunk before the callback runs. The record is consumed by the level's section-change callback, which
	 * is what can name a dimension, and it is dropped when the entity stops being tracked, so a record cannot outlive
	 * the entity it describes.
	 */
	public static void recordDeparture(java.util.UUID entity, int sectionX, int sectionZ) {
		if (entity == null) return;
		DEPARTURES.put(entity, pack(sectionX, sectionZ));
	}

	/** Forgets one entity's recorded departure: it was removed, or it stopped being tracked. */
	public static void clearDeparture(java.util.UUID entity) {
		if (entity == null) return;
		DEPARTURES.removeLong(entity);
	}

	/** How many departures are recorded, so a caller can tell that cleanup works. */
	static int departures() {
		return DEPARTURES.size();
	}

	/**
	 * An entity arrived in a chunk, from the level's section-change callback.
	 *
	 * <p>Marks the chunk it arrived in and, when the section manager recorded one, the chunk it left. A departure is
	 * dropped once it has been used, so a later arrival cannot mark a chunk the entity left long ago.
	 */
	public static void onEntityArrived(net.minecraft.resources.Identifier dimension, java.util.UUID entity,
									   int blockX, int blockZ) {
		markEntityChunk(dimension, blockX, blockZ);
		long departure = entity == null ? NO_DEPARTURE : DEPARTURES.removeLong(entity);
		if (departure == NO_DEPARTURE) return;
		markEntityChunk(dimension, (int) (departure >> 32) << 4, (int) departure << 4);
	}

	private static void markEntityChunk(net.minecraft.resources.Identifier dimension, int blockX, int blockZ) {
		ServerChunkMarks marks = installed;
		if (marks == null || marks.marks.isEmpty()) return;
		marks.mark(dimension, blockX >> 4, blockZ >> 4, Family.ENTITY);
	}

	/**
	 * Start watching this chunk, and return the set its marks go into.
	 *
	 * <p>The set is returned rather than only stored because the per-tick walk holds the set itself: a tracked chunk
	 * keeps the set it was watched with for as long as it is tracked, so its tick tests one set instead of finding the
	 * set again by dimension and position. Nothing replaces a watched chunk's set while it is watched.
	 */
	public EnumSet<Family> watch(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		Long2ObjectOpenHashMap<EnumSet<Family>> watched =
			marks.computeIfAbsent(chunk.dimension(), dimension -> new Long2ObjectOpenHashMap<>());
		long packed = pack(chunk.position().x(), chunk.position().z());
		EnumSet<Family> families = watched.get(packed);
		if (families == null) {
			families = EnumSet.noneOf(Family.class);
			watched.put(packed, families);
		}
		return families;
	}

	/** Stop watching this chunk and forget its marks. */
	public boolean unwatch(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		Long2ObjectOpenHashMap<EnumSet<Family>> watched = marks.get(chunk.dimension());
		if (watched == null || watched.remove(pack(chunk.position().x(), chunk.position().z())) == null) {
			return false;
		}
		if (watched.isEmpty()) marks.remove(chunk.dimension());
		return true;
	}

	/** Whether anything changed since the last consumption, clearing the marks either way. */
	public boolean takeChanged(ChunkHashComparer.ChunkKey chunk) {
		return takeMarked(families(Objects.requireNonNull(chunk, "chunk")));
	}

	/**
	 * The same for a caller that already holds the set, which is the per-tick walk: it keeps the set {@link #watch}
	 * returned, so a tracked chunk's tick pays one set test rather than a dimension lookup, a position lookup and the
	 * set test.
	 */
	boolean takeMarked(EnumSet<Family> families) {
		if (families == null || families.isEmpty()) return false;
		families.clear();
		return true;
	}

	/** The families currently marked for this chunk. */
	public Set<Family> marked(ChunkHashComparer.ChunkKey chunk) {
		EnumSet<Family> families = families(Objects.requireNonNull(chunk, "chunk"));
		return families == null ? Set.of() : Set.copyOf(families);
	}

	/** Whether this chunk is watched. */
	public boolean watching(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		return families(chunk) != null;
	}

	private EnumSet<Family> families(ChunkHashComparer.ChunkKey chunk) {
		Long2ObjectOpenHashMap<EnumSet<Family>> watched = marks.get(chunk.dimension());
		return watched == null ? null : watched.get(pack(chunk.position().x(), chunk.position().z()));
	}

	/** How many chunks are watched, across every dimension. */
	public int watchedCount() {
		int watched = 0;
		for (Long2ObjectOpenHashMap<EnumSet<Family>> dimension : marks.values()) {
			watched += dimension.size();
		}
		return watched;
	}
}
