package gladiatorsarius.coworld.server.syncorder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/** Orders one session's pending snapshots. Owned by the server tick thread. */
public final class BackgroundSyncQueue {
	public record Chunk(Identifier dimension, ChunkPos position) {
		public Chunk {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
		}
	}

	/** An authoritative completed-tick position; mark samples following a teleport or dimension change. */
	public record PlayerSample(long tick, Identifier dimension, double x, double z, boolean discontinuous) {
		public PlayerSample {
			Objects.requireNonNull(dimension, "dimension");
			if (tick < 0) throw new IllegalArgumentException("negative tick");
			chunkCoordinate(x);
			chunkCoordinate(z);
		}
	}

	private static final Comparator<ChunkPos> BY_COORDINATES = Comparator.comparingInt(ChunkPos::x)
		.thenComparingInt(ChunkPos::z);
	private static final Comparator<Identifier> BY_DIMENSION = Comparator.comparing(
		(Identifier dimension) -> dimension.toString().getBytes(StandardCharsets.UTF_8), Arrays::compareUnsigned);

	private ArrayDeque<Chunk> pending = new ArrayDeque<>();
	private Chunk inFlight;

	/**
	 * Replaces pending (never in-flight) work. The caller supplies still-needed ownership and view chunks
	 * in the current dimension, and existing stored background chunks. This queue does not discover or
	 * generate chunks, determine eligibility, account for disk/bandwidth or authorize a send or tick.
	 */
	public void replan(PlayerSample previous, PlayerSample current, Collection<ChunkPos> ownership,
			Collection<ChunkPos> view, Map<Identifier, ? extends Collection<ChunkPos>> storedBackground) {
		int centerX = chunkCoordinate(current.x());
		int centerZ = chunkCoordinate(current.z());
		boolean moving = previous != null && previous.tick() == current.tick() - 1
			&& previous.dimension().equals(current.dimension()) && !previous.discontinuous() && !current.discontinuous();
		double vx = moving ? current.x() - previous.x() : 0;
		double vz = moving ? current.z() - previous.z() : 0;
		Comparator<ChunkPos> nearPlayer = Comparator
			.comparingLong((ChunkPos pos) -> Math.max(Math.abs((long) pos.x() - centerX), Math.abs((long) pos.z() - centerZ)))
			.thenComparingDouble(pos -> facingPriority(pos, centerX, centerZ, vx, vz))
			.thenComparing(BY_COORDINATES);
		var ordered = new ArrayDeque<Chunk>();
		var seen = new HashSet<Chunk>();
		if (inFlight != null) seen.add(inFlight);
		append(ordered, seen, current.dimension(), ownership, nearPlayer);
		append(ordered, seen, current.dimension(), view, nearPlayer);
		var currentBackground = storedBackground.get(current.dimension());
		if (currentBackground != null) append(ordered, seen, current.dimension(), currentBackground, nearPlayer);
		var otherDimensions = new ArrayList<>(storedBackground.keySet());
		otherDimensions.remove(current.dimension());
		otherDimensions.sort(BY_DIMENSION);
		for (var dimension : otherDimensions) {
			append(ordered, seen, dimension, storedBackground.get(dimension), BY_COORDINATES);
		}
		pending = ordered;
	}

	/**
	 * Puts these chunks at the front of the plan, ahead of everything already pending and in the order given.
	 *
	 * <p>A destination cannot prepare a unit until that unit's snapshot arrives, so its chunks do not wait behind the
	 * view square; the offer's own timeout is what a late snapshot costs. A chunk already pending moves rather than
	 * duplicating, and one in flight stays where it is, because a send already going out is not reordered.
	 *
	 * @return how many chunks the plan gained at its front
	 */
	public int prepend(Identifier dimension, Collection<ChunkPos> positions) {
		if (dimension == null || positions == null || positions.isEmpty()) return 0;
		var ordered = new ArrayDeque<Chunk>();
		var placed = new HashSet<Chunk>();
		int added = 0;
		for (var position : positions) {
			if (position == null) continue;
			var chunk = new Chunk(dimension, position);
			if (chunk.equals(inFlight) || !placed.add(chunk)) continue;
			ordered.addLast(chunk);
			added++;
		}
		if (added == 0) return 0;
		for (var chunk : pending) {
			if (!placed.contains(chunk)) ordered.addLast(chunk);
		}
		pending = ordered;
		return added;
	}

	/** Takes the next snapshot only if no previous send is active. Use the returned instance to finish. */
	public Optional<Chunk> beginNext() {
		if (inFlight != null) return Optional.empty();
		inFlight = pending.pollFirst();
		return Optional.ofNullable(inFlight);
	}

	/**
	 * Puts an in-flight chunk back at the front of the plan, for a send that was deferred before it could capture
	 * anything. A deferred chunk keeps its turn instead of losing it to the rest of the plan.
	 */
	public boolean requeueFront(Chunk chunk) {
		if (chunk == null || chunk != inFlight) return false;
		inFlight = null;
		pending.addFirst(chunk);
		return true;
	}

	/** The units still waiting for their turn, in the plan's order. A snapshot of the plan, not a view of it. */
	public java.util.List<Chunk> waiting() {
		return java.util.List.copyOf(pending);
	}

	/**
	 * Gives a waiting chunk the in-flight chunk's turn, and leaves the in-flight chunk in that waiting chunk's place.
	 *
	 * <p>For a send that is still owed but not yet, and that may not go out before the chunk it is traded for: the held
	 * chunk keeps its place in the plan - the place the other one was holding - and loses only this turn, so nothing is
	 * dropped and no chunk is pushed behind the rest of the plan. Everything else in the plan keeps its order, and the
	 * plan keeps its length, because the two chunks exchange places.
	 *
	 * @return whether the chunk was waiting and took the turn
	 */
	public boolean promote(Chunk newer) {
		if (newer == null || inFlight == null || newer.equals(inFlight)) return false;
		var ordered = new ArrayDeque<Chunk>(pending.size());
		boolean waiting = false;
		for (var chunk : pending) {
			if (!waiting && chunk.equals(newer)) {
				ordered.addLast(inFlight);
				waiting = true;
			} else {
				ordered.addLast(chunk);
			}
		}
		if (!waiting) return false;
		pending = ordered;
		inFlight = newer;
		return true;
	}

	/** Ends this exact send. The caller decides whether a failed send should be pending on a later replan. */
	public boolean finish(Chunk sent) {
		if (sent == null || sent != inFlight) return false;
		inFlight = null;
		return true;
	}

	private static void append(ArrayDeque<Chunk> ordered, Set<Chunk> seen, Identifier dimension,
			Collection<ChunkPos> positions, Comparator<ChunkPos> priority) {
		var newChunks = new ArrayList<Chunk>();
		for (var position : positions) {
			var chunk = new Chunk(dimension, position);
			if (seen.add(chunk)) newChunks.add(chunk);
		}
		newChunks.sort(Comparator.comparing(Chunk::position, priority));
		ordered.addAll(newChunks);
	}

	/**
	 * How much this chunk lies along the direction of travel: positive ahead, negative behind, zero beside. Only the
	 * order of these keys decides the plan, so the key itself is pinned by its own test rather than through a plan.
	 */
	static double facingPriority(ChunkPos pos, int centerX, int centerZ, double vx, double vz) {
		double dot = ((long) pos.x() - centerX) * vx + ((long) pos.z() - centerZ) * vz;
		return dot == 0 ? 0 : -dot;
	}

	private static int chunkCoordinate(double blocks) {
		double chunk = Math.floor(Math.floor(blocks) / 16.0);
		if (!Double.isFinite(chunk) || chunk < Integer.MIN_VALUE || chunk > Integer.MAX_VALUE) {
			throw new IllegalArgumentException("position outside chunk coordinate range");
		}
		return (int) chunk;
	}
}
