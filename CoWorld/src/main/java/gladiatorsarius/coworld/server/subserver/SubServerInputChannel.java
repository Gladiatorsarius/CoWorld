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
 * <p>A stop takes a chunk's lane and leaves the chunk marked instead of leaving it empty: the lane is out of the map
 * from the capture until the attempt commits or is aborted, and a delivery in that window is refused rather than given
 * a lane at sequence zero, which would sit behind a gap and lose the frozen window the reply has to put back. The mark
 * answers the applied floor the lane had, so the chunk goes on producing while its reply is built.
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
		/** A stop froze this chunk's lane, so the delivery waits for the attempt to be answered. */
		FROZEN,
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
		 * now writes. It answers from the ownership itself rather than by asking {@link #laneFor}, which builds a lane
		 * as a side effect of being asked.
		 */
		boolean owns(ChunkHashComparer.ChunkKey chunk, java.util.UUID ownerSession, long generation);
	}

	/** What this channel holds for one chunk: its lane, or the mark a stop left while that lane is out. */
	private sealed interface Slot permits Live, Frozen {
	}

	private record Live(SubServerInputLane lane) implements Slot {
	}

	/**
	 * A stop took this chunk's lane and the attempt it belongs to has not been answered yet. It keeps the applied floor
	 * the lane had, because the driver asks for it on every tail: a chunk that stopped answering would be dropped from
	 * the driver's track as a lost chunk, which stops the whole dimension's cycle and leaves the reply without the
	 * frontier it needs.
	 */
	private record Frozen(long appliedFloor) implements Slot {
	}

	private final Lanes lanes;
	private final Map<ChunkHashComparer.ChunkKey, Slot> open = new HashMap<>();
	/** How many of those slots are live lanes, kept as it changes: a tail asks every tick, a count is not a scan. */
	private int lanesHeld;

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
		Slot slot = open.get(chunk);
		if (slot instanceof Frozen frozen) {
			// A stop took this chunk's lane and the reply has not gone out or been refused yet. A lane built now would
			// start a history at sequence zero, behind a gap, and the frozen window would have nowhere to go back to.
			return Routed.FROZEN;
		}
		SubServerInputLane lane = slot == null ? null : ((Live) slot).lane();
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
			open.put(chunk, new Live(lane));
			lanesHeld++;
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
		var chunks = new ArrayList<ChunkHashComparer.ChunkKey>();
		for (var entry : open.entrySet()) {
			if (entry.getValue() instanceof Live) chunks.add(entry.getKey());
		}
		chunks.sort(Comparator.comparing((ChunkHashComparer.ChunkKey chunk) -> chunk.dimension().toString())
			.thenComparingInt(chunk -> chunk.position().x())
			.thenComparingInt(chunk -> chunk.position().z()));
		var frames = new ArrayList<byte[]>();
		for (ChunkHashComparer.ChunkKey chunk : chunks) {
			SubServerInputLane lane = ((Live) open.get(chunk)).lane();
			long before = lane.appliedSequence();
			lane.applyAtTick(completedTick)
				.filter(watermark -> watermark.lastAppliedSequence() > before)
				.ifPresent(watermark -> frames.add(InputRelay.watermarkFrame(watermark)));
		}
		return frames;
	}

	/**
	 * The last sequence this chunk applied, which is the watermark the cycle for that chunk carries and the floor the
	 * real server checks it against. A chunk with no lane has applied nothing, so it answers zero rather than nothing:
	 * a driver reading "no answer" as a regression drops the chunk as lost, and a chunk that never received a delivery
	 * would then never produce a cycle at all. A frozen chunk answers the floor it had when the stop took it, for the
	 * same reason - the freeze must not stop the chunk producing while its reply is being built.
	 */
	public synchronized long appliedFloor(net.minecraft.resources.Identifier dimension,
			net.minecraft.world.level.ChunkPos chunk) {
		if (dimension == null || chunk == null) return 0L;
		Slot slot = open.get(new ChunkHashComparer.ChunkKey(dimension, chunk));
		if (slot instanceof Live live) return live.lane().appliedSequence();
		if (slot instanceof Frozen frozen) return frozen.appliedFloor();
		return 0L;
	}

	/**
	 * Put back a lane a stop froze, so a unit that stays this child's - an aborted attempt, or a reply this child could
	 * not send - goes on applying its outside inputs from where it was rather than starting again at zero. The caller
	 * builds the lane, because only it has the child's own world edit; this only refuses to hide one already held.
	 *
	 * <p>Restoring over the mark a stop left is the normal case. A live lane is never replaced: that would drop a
	 * window this child is still applying from.
	 *
	 * @return whether the lane was restored
	 */
	public synchronized boolean restore(ChunkHashComparer.ChunkKey chunk, SubServerInputLane lane) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(lane, "lane");
		if (!chunk.equals(lane.chunk())) throw new IllegalArgumentException("a lane for another chunk");
		if (open.get(chunk) instanceof Live) return false;
		open.put(chunk, new Live(lane));
		lanesHeld++;
		return true;
	}

	/** What a lane held when it was taken: the scope it was at and the window itself, both needed to rebuild it. */
	public record Taken(java.util.UUID ownerSession, long generation,
			gladiatorsarius.coworld.common.inputsync.InputReplayWindow.Snapshot<ChunkHashComparer.ChunkKey,
				InputPackets.BlockUpdate> window) {
	}

	/**
	 * Take this chunk's window and stop holding its lane in one step, leaving the chunk marked as frozen. Two calls
	 * would leave a delivery accepted between them holding a lane that is no longer in the map, so its action would
	 * vanish from the bookkeeping; and an empty slot would let the next delivery build a lane at sequence zero, which
	 * the frozen window could then never be put back over.
	 *
	 * @return the window the lane held, or empty when this child had no lane for the chunk
	 */
	public synchronized Optional<Taken> takeSnapshot(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		Slot slot = open.get(chunk);
		if (!(slot instanceof Live live)) return Optional.empty();
		var lane = live.lane();
		// The mark goes in before the lane is retired, so a delivery that arrives while the window is being read is
		// refused rather than reaching a lane that is already on its way out.
		open.put(chunk, new Frozen(lane.appliedSequence()));
		lanesHeld--;
		try {
			return Optional.of(new Taken(lane.ownerSession(), lane.generation(), lane.snapshot()));
		} catch (IllegalStateException retired) {
			// A lane already retired has no window to hand out, and the mark it just got would refuse every delivery for
			// a chunk nothing can restore: the mark goes with the answer.
			open.remove(chunk);
			return Optional.empty();
		} finally {
			lane.retire();
		}
	}

	/** The lane this channel holds for one chunk, or empty when it holds none - a frozen chunk holds none. */
	public synchronized Optional<SubServerInputLane> lane(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		return open.get(chunk) instanceof Live live ? Optional.of(live.lane()) : Optional.empty();
	}

	/**
	 * Stop keeping anything for this chunk. The caller has already decided it no longer owns the chunk - a commit that
	 * moved it away, which is what releases a mark a stop left behind. A frozen mark goes with the lane, so the chunk is
	 * not left refusing deliveries for an attempt that is over.
	 */
	public synchronized void forget(ChunkHashComparer.ChunkKey chunk) {
		Slot slot = open.remove(Objects.requireNonNull(chunk, "chunk"));
		if (slot instanceof Live live) {
			live.lane().retire();
			lanesHeld--;
		}
	}

	/** How many chunks this child currently holds a lane for, so a caller can skip the work of a child with none. */
	public synchronized int laneCount() {
		return lanesHeld;
	}
}
