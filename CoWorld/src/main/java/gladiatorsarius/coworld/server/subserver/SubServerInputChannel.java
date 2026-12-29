package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.inputsync.InputReplayWindow;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.protocol.InputRelay;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The child's input lane for every chunk it owns: a link frame in, the owning lane's answer, and one watermark frame
 * per lane that applied something at a completed tick.
 *
 * <p>This is the join between the loopback link and {@link SubServerInputLane}, and it owns exactly two decisions. The
 * first is which lane a delivery belongs to: the lane is created on demand through {@link Lanes}, which is the child's
 * own ownership and world edit, so a delivery for a chunk this child does not own at that session and generation gets
 * no lane and is refused rather than creating one. The second is when a lane applies: only when the caller says a tick
 * completed, which keeps application at the boundary the docs require.
 *
 * <p>A lane, once created for a chunk, answers for that chunk: a later frame for the same chunk at another session
 * or generation reaches the existing lane and is refused as the wrong scope rather than replacing it, because a
 * second lane would be a second history the real server never sequenced.
 *
 * <p>Nothing here reads the link, owns a thread, decides that a tick completed or proves that the applied inputs match
 * the world. A frame that is not a delivery is refused before it reaches a lane, and a lane that has retired stays
 * retired: a later delivery for the same chunk reports that rather than starting a fresh history the real server does
 * not know about.
 *
 * <p>Its methods are synchronized because the link reader offers deliveries while the server thread applies a tick. The
 * child's own channel is constructed by {@code SubServerAgent}; the ownership it asks belongs to that child.
 */
public final class SubServerInputChannel {
	/** How the child answers one delivery frame. */
	public enum Routed {
		/** The owning lane holds the action now. */
		ACCEPTED,
		/** The owning lane already holds or applied this exact action. */
		DUPLICATE,
		/** The sequence or cause contradicts what the lane knows. */
		CONFLICT,
		/** The frame's scope is not the lane's, which the lane refuses without applying. */
		WRONG_SCOPE,
		/** The action bytes are not one block update. */
		MALFORMED,
		/** The lane for this chunk is retired. */
		RETIRED,
		/** No lane exists for this chunk at that owner session and generation. */
		UNOWNED,
		/** The frame is not an input delivery. */
		NOT_A_DELIVERY
	}

	/** The child's own ownership and world edit, asked for one chunk's lane. */
	public interface Lanes {
		/**
		 * The lane for one chunk at the owner session and generation a delivery names, or empty when this child does
		 * not own that chunk at that generation.
		 */
		Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk, java.util.UUID ownerSession,
			long generation);

		/**
		 * Whether this child still owns the chunk at that session and generation, asked before a held lane is used
		 * again: a lane left behind by a unit that left would otherwise keep applying inputs into a chunk another owner
		 * now writes. The default answers through {@link #laneFor}, which allocates; a factory that can answer cheaply
		 * overrides it.
		 */
		default boolean owns(ChunkHashComparer.ChunkKey chunk, java.util.UUID ownerSession, long generation) {
			return laneFor(chunk, ownerSession, generation).isPresent();
		}
	}

	private final Lanes lanes;
	private final Map<ChunkHashComparer.ChunkKey, SubServerInputLane> open = new HashMap<>();

	public SubServerInputChannel(Lanes lanes) {
		this.lanes = Objects.requireNonNull(lanes, "lanes");
	}

	/**
	 * Take one frame from the link. A frame that is not a delivery is refused before any lane sees it, and a chunk
	 * with no lane at the frame's owner session and generation is refused rather than given one.
	 *
	 * <p>Called from the link's reader thread while {@link #tick} runs on the server thread, so both hold this
	 * channel's lock. A lane cannot be offered an input in the middle of applying a tick: the window refuses that
	 * outright, and a delivery arriving then would otherwise take the link's reader down with it.
	 */
	public synchronized Routed receive(byte[] frame) {
		if (!InputRelay.isDeliveryFrame(frame)) return Routed.NOT_A_DELIVERY;
		InputPackets.Delivery delivery;
		try {
			delivery = InputRelay.delivery(frame);
		} catch (RuntimeException undecodable) {
			return Routed.MALFORMED;
		}
		var scope = delivery.scope();
		var chunk = new ChunkHashComparer.ChunkKey(scope.dimension(),
			new net.minecraft.world.level.ChunkPos(scope.x(), scope.z()));
		SubServerInputLane lane = open.get(chunk);
		if (lane != null && !lanes.owns(chunk, lane.ownerSession(), lane.generation())) {
			// The unit this lane belonged to is gone, so the lane goes with it rather than applying into a chunk another
			// owner writes. The question is about the lane's own scope, not the delivery's: a delivery naming another
			// session is still the lane's to refuse as the wrong scope, not a reason to drop a lane this child holds.
			forget(chunk);
			return Routed.UNOWNED;
		}
		if (lane == null) {
			var found = lanes.laneFor(chunk, scope.ownerSession(), scope.generation());
			if (found.isEmpty()) return Routed.UNOWNED;
			lane = found.get();
			open.put(chunk, lane);
		}
		return switch (lane.accept(delivery)) {
			case ACCEPTED -> Routed.ACCEPTED;
			case DUPLICATE -> Routed.DUPLICATE;
			case CONFLICT -> Routed.CONFLICT;
			case WRONG_SCOPE -> Routed.WRONG_SCOPE;
			case MALFORMED -> Routed.MALFORMED;
			case RETIRED -> Routed.RETIRED;
		};
	}

	/**
	 * Apply every lane at one completed tick boundary and return the frames to send back, in a stable order so a
	 * caller's log and a test's expectation agree. Only a lane whose applied floor advanced produces a frame: a tick
	 * that applied nothing, or one whose next input is still behind a gap, says nothing new to the real server.
	 */
	public synchronized List<byte[]> tick(long completedTick) {
		var chunks = new ArrayList<>(open.keySet());
		chunks.sort(Comparator.comparing((ChunkHashComparer.ChunkKey chunk) -> chunk.dimension().toString())
			.thenComparingInt(chunk -> chunk.position().x())
			.thenComparingInt(chunk -> chunk.position().z()));
		var frames = new ArrayList<byte[]>();
		for (ChunkHashComparer.ChunkKey chunk : chunks) {
			SubServerInputLane lane = open.get(chunk);
			long before = lane.appliedSequence();
			lane.applyAtTick(completedTick)
				.filter(watermark -> watermark.lastAppliedSequence() > before)
				.ifPresent(watermark -> frames.add(InputRelay.watermarkFrame(watermark)));
		}
		return frames;
	}

	/**
	 * The last sequence this chunk's lane applied, which is the watermark the cycle for that chunk carries. A chunk
	 * with no lane has applied nothing, and sequence zero is what "no sequenced outside input has been applied" means.
	 */
	public synchronized java.util.OptionalLong appliedFor(net.minecraft.resources.Identifier dimension,
			net.minecraft.world.level.ChunkPos chunk) {
		if (dimension == null || chunk == null) return java.util.OptionalLong.empty();
		var lane = open.get(new ChunkHashComparer.ChunkKey(dimension, chunk));
		return lane == null ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(lane.appliedSequence());
	}

	/**
	 * Put back a lane a stop froze, so a unit that stays this child's - an aborted attempt, or a reply this child could
	 * not send - goes on applying its outside inputs from where it was rather than starting again at zero. The caller
	 * builds the lane, because only it has the child's own world edit; this only refuses to hide one already held.
	 *
	 * @return whether the lane was restored
	 */
	public synchronized boolean restore(ChunkHashComparer.ChunkKey chunk, SubServerInputLane lane) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(lane, "lane");
		if (!chunk.equals(lane.chunk())) throw new IllegalArgumentException("a lane for another chunk");
		return open.putIfAbsent(chunk, lane) == null;
	}

	/** What a lane held when it was taken: the scope it was at and the window itself, both needed to rebuild it. */
	public record Taken(java.util.UUID ownerSession, long generation,
			gladiatorsarius.coworld.common.inputsync.InputReplayWindow.Snapshot<ChunkHashComparer.ChunkKey,
				InputPackets.BlockUpdate> window) {
	}

	/**
	 * Take this chunk's window and stop holding its lane in one step. Two calls would leave a delivery accepted between
	 * them holding a lane that is no longer in the map, so its action would vanish from the bookkeeping.
	 *
	 * @return the window the lane held, or empty when this child had no lane for the chunk
	 */
	public synchronized Optional<Taken> takeSnapshotAndForget(ChunkHashComparer.ChunkKey chunk) {
		var lane = open.remove(Objects.requireNonNull(chunk, "chunk"));
		if (lane == null) return Optional.empty();
		// The lane's own window and scope, read once here: asking the map would answer empty for the lane it just gave
		// up, and reading the scope separately would be a second look at a lane that is already on its way out.
		try {
			return Optional.of(new Taken(lane.ownerSession(), lane.generation(), lane.snapshot()));
		} catch (IllegalStateException retired) {
			return Optional.empty();
		} finally {
			lane.retire();
		}
	}

	/** The lane this channel holds for one chunk, or empty when it holds none. */
	public synchronized Optional<SubServerInputLane> lane(ChunkHashComparer.ChunkKey chunk) {
		return Optional.ofNullable(open.get(Objects.requireNonNull(chunk, "chunk")));
	}

	/** Stop keeping this chunk's lane; the caller has already decided it no longer owns the chunk. */
	public synchronized void forget(ChunkHashComparer.ChunkKey chunk) {
		var lane = open.remove(Objects.requireNonNull(chunk, "chunk"));
		if (lane != null) lane.retire();
	}

	/** How many chunks this child currently holds a lane for, so a caller can skip the work of a child with none. */
	public synchronized int laneCount() {
		return open.size();
	}
}
