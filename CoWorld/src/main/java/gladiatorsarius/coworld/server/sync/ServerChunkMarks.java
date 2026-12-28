package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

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

	private final Map<ChunkHashComparer.ChunkKey, EnumSet<Family>> marks = new HashMap<>();

	/**
	 * Makes the native entry points report to this instance. Call once the chain exists, the way
	 * {@code BandChangeTrigger.install} does, because a mixin cannot hold an instance.
	 */
	public static void install(ServerChunkMarks marks) {
		installed = Objects.requireNonNull(marks, "marks");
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
	public static void onBlockStateChanged(LevelChunk chunk, BlockPos pos) {
		ServerChunkMarks marks = installed;
		if (marks == null || marks.marks.isEmpty()) return;
		marks.mark(new ChunkHashComparer.ChunkKey(chunk.getLevel().dimension().identifier(), chunk.getPos()), Family.BLOCK);
	}

	/**
	 * A block entity's data changed, from the block entity's own {@code setChanged}. It is separate from the block
	 * state hook because an inventory or a sign changes the chunk without changing any block state.
	 */
	public static void onBlockEntityChanged(Level level, BlockPos pos) {
		ServerChunkMarks marks = installed;
		if (marks == null || marks.marks.isEmpty()) return;
		marks.mark(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4)), Family.BLOCK_ENTITY);
	}

	/** Record that this chunk changed in this family. An unwatched chunk records nothing. */
	public void mark(ChunkHashComparer.ChunkKey chunk, Family family) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(family, "family");
		EnumSet<Family> families = marks.get(chunk);
		if (families != null) families.add(family);
	}

	/**
	 * An entity entered, left or moved inside this chunk, from the level's own tracking callbacks.
	 *
	 * <p>Called for every tracked entity event on the server, so it returns before doing anything while nothing is
	 * watched: the cost when no transfer is in flight is one volatile read.
	 */
	public static void onEntityChanged(Level level, net.minecraft.world.entity.Entity entity) {
		ServerChunkMarks marks = installed;
		if (marks == null || marks.marks.isEmpty() || entity == null) return;
		marks.mark(new ChunkHashComparer.ChunkKey(level.dimension().identifier(),
			new ChunkPos(entity.getBlockX() >> 4, entity.getBlockZ() >> 4)), Family.ENTITY);
	}

	private static final Map<java.util.UUID, long[]> DEPARTURES = new HashMap<>();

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
		DEPARTURES.put(entity, new long[]{sectionX, sectionZ});
	}

	/** Forgets one entity's recorded departure: it was removed, or it stopped being tracked. */
	public static void clearDeparture(java.util.UUID entity) {
		if (entity == null) return;
		DEPARTURES.remove(entity);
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
		long[] departure = entity == null ? null : DEPARTURES.remove(entity);
		if (departure == null) return;
		markEntityChunk(dimension, (int) departure[0] << 4, (int) departure[1] << 4);
	}

	private static void markEntityChunk(net.minecraft.resources.Identifier dimension, int blockX, int blockZ) {
		ServerChunkMarks marks = installed;
		if (marks == null || marks.marks.isEmpty()) return;
		marks.mark(new ChunkHashComparer.ChunkKey(dimension, new ChunkPos(blockX >> 4, blockZ >> 4)), Family.ENTITY);
	}

	/** Start watching this chunk. */
	public void watch(ChunkHashComparer.ChunkKey chunk) {
		marks.putIfAbsent(Objects.requireNonNull(chunk, "chunk"), EnumSet.noneOf(Family.class));
	}

	/** Stop watching this chunk and forget its marks. */
	public boolean unwatch(ChunkHashComparer.ChunkKey chunk) {
		return marks.remove(Objects.requireNonNull(chunk, "chunk")) != null;
	}

	/** Whether anything changed since the last consumption, clearing the marks either way. */
	public boolean takeChanged(ChunkHashComparer.ChunkKey chunk) {
		EnumSet<Family> families = marks.get(Objects.requireNonNull(chunk, "chunk"));
		if (families == null || families.isEmpty()) return false;
		families.clear();
		return true;
	}

	/** The families currently marked for this chunk. */
	public Set<Family> marked(ChunkHashComparer.ChunkKey chunk) {
		EnumSet<Family> families = marks.get(Objects.requireNonNull(chunk, "chunk"));
		return families == null ? Set.of() : Set.copyOf(families);
	}

	/** Whether this chunk is watched. */
	public boolean watching(ChunkHashComparer.ChunkKey chunk) {
		return marks.containsKey(Objects.requireNonNull(chunk, "chunk"));
	}

	/** How many chunks are watched. */
	public int watchedCount() {
		return marks.size();
	}
}
