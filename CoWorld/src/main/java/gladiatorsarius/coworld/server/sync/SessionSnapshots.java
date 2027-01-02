package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Sends at most one chunk snapshot per session per tick, from the sets that session needs.
 *
 * <p>It keeps each session's last authoritative sample, so the ordering queue can tell a moving player from a
 * stationary one, and hands the sender that sample plus the current one. The sender decides which chunk is next and
 * refuses any chunk it cannot state a boundary for; this class only turns the resulting packet into a send and records
 * the sample for the next tick.
 *
 * <p>One snapshot per tick per session is deliberate: the queue keeps one send in flight, and a tick that sent nothing
 * because the next chunk could not be captured must not also try the one after it. A session that disconnects is
 * retired, which drops its sample and its queue; the caller stops ticking that session, and a tick after that would
 * plan it again from scratch.
 *
 * <p>Server thread only. It does not decide that a session may receive chunks, and it does not send anything itself
 * beyond handing the packet to the caller's send.
 */
public final class SessionSnapshots {
	/** The chunk sets one session needs at one centre. */
	public interface Chunks {
		SessionChunkSets.Sets forSession(UUID session, Identifier dimension, ChunkPos center);

		/**
		 * The unit chunk sets this session is preparing, which a snapshot names as its unit's members. A planner that
		 * tracks no units answers empty and its snapshots say nothing about their unit.
		 */
		default java.util.List<? extends java.util.Collection<ChunkPos>> preparingUnits(UUID session,
				Identifier dimension) {
			return java.util.List.of();
		}

		/** One chunk's entity identities as the level holds them now, for the same list. */
		default List<UUID> identitiesOf(Identifier dimension, ChunkPos chunk) {
			return List.of();
		}
	}

	/**
	 * The plan's reader of one chunk's entity identities, bound to the dimension being sent: the sender asks it for
	 * every chunk of the unit, so a snapshot names the whole unit's members rather than only the chunk it carries.
	 */
	record Identities(Chunks chunks, Identifier dimension) implements java.util.function.Function<ChunkPos, List<UUID>> {
		@Override
		public List<UUID> apply(ChunkPos chunk) {
			return chunks.identitiesOf(dimension, chunk);
		}
	}

	/** Where one snapshot goes. The caller owns the connection and the failure handling. */
	public interface Sends {
		void send(UUID session, SnapshotPackets.Snapshot snapshot);

		/**
		 * Whether a snapshot may start for this session this tick. The caller answers false while the parts of the
		 * previous snapshot are still going out: a session keeps one set at a time, so a second snapshot would replace
		 * the unfinished one and no part set would ever complete. Nothing is planned on a tick that answers false, so
		 * the session keeps its place in the plan.
		 */
		default boolean ready(UUID session) {
			return true;
		}
	}

	/**
	 * Where a sent chunk's version starts moving: the chunk the snapshot names, tracked for that session from the tick
	 * the snapshot was taken at, so every later change advances it while the snapshot is in transit.
	 */
	public interface Tracking {
		void track(UUID session, Identifier dimension, ChunkPos chunk, long completedTick, long version);
	}

	/**
	 * The furthest a player can legitimately travel in one tick. Vanilla's fastest movement (riptide, elytra dives)
	 * stays well under this; a sample that jumps further did not move there, it was placed there.
	 */
	static final double MAX_STEP = 16.0;

	private final ChunkSnapshotSender sender;
	private final Chunks chunks;
	private final Tracking tracking;
	private final Map<UUID, BackgroundSyncQueue.PlayerSample> last = new HashMap<>();

	/** The plan this stepper reads, which is the object the sender is handed. */
	Chunks chunks() {
		return chunks;
	}

	public SessionSnapshots(ChunkSnapshotSender sender, Chunks chunks, Tracking tracking) {
		this.sender = Objects.requireNonNull(sender, "sender");
		this.chunks = Objects.requireNonNull(chunks, "chunks");
		this.tracking = Objects.requireNonNull(tracking, "tracking");
	}

	/**
	 * Plan this session's chunks and send its next snapshot, if one is ready.
	 *
	 * @param current the authoritative player sample for this tick
	 * @return true when a snapshot was sent
	 */
	public boolean tick(UUID session, BackgroundSyncQueue.PlayerSample current, Sends sends) {
		Objects.requireNonNull(session, "session");
		Objects.requireNonNull(current, "current sample");
		Objects.requireNonNull(sends, "sends");
		BackgroundSyncQueue.PlayerSample previous = last.get(session);
		BackgroundSyncQueue.PlayerSample authoritative = withDiscontinuity(previous, current);
		if (!sends.ready(session)) {
			// The previous snapshot is still going out in parts. Planning now would hand a second set to a session that
			// keeps one, and the set in flight would never complete; the sample still moves so velocity stays right.
			last.put(session, authoritative);
			return false;
		}
		var center = new ChunkPos((int) Math.floor(current.x()) >> 4, (int) Math.floor(current.z()) >> 4);
		var sets = chunks.forSession(session, current.dimension(), center);
		// While a unit is being prepared the destination can use nothing else: every other snapshot it receives is one
		// it refuses, and the refusal costs the room the unit's own snapshot needs. So the unit is the whole plan.
		boolean preparing = !sets.preparing().isEmpty();
		var snapshot = sender.next(session, previous, authoritative,
			preparing ? List.of() : sets.ownership(), preparing ? List.of() : sets.view(), Map.of(), sets.preparing(),
			chunks.preparingUnits(session, current.dimension()),
			new Identities(chunks, current.dimension()));
		last.put(session, authoritative);
		if (snapshot.isEmpty()) return false;
		var sent = snapshot.get();
		sends.send(session, sent);
		tracking.track(session, sent.dimension(), new ChunkPos(sent.x(), sent.z()), sent.completedTick(),
			sent.version());
		return true;
	}

	/**
	 * Mark this sample discontinuous when the previous one cannot be used to infer velocity.
	 *
	 * <p>A dimension change or a step no player can walk, fly or be knocked covers a teleport, a respawn and a portal
	 * hop alike; the queue then treats the player as stationary instead of reading the jump as speed. A sample the
	 * caller already marked stays marked.
	 */
	public static BackgroundSyncQueue.PlayerSample withDiscontinuity(BackgroundSyncQueue.PlayerSample previous,
			BackgroundSyncQueue.PlayerSample current) {
		Objects.requireNonNull(current, "current sample");
		if (current.discontinuous() || previous == null) return current;
		boolean jumped = !previous.dimension().equals(current.dimension())
			|| Math.abs(current.x() - previous.x()) > MAX_STEP
			|| Math.abs(current.z() - previous.z()) > MAX_STEP;
		if (!jumped) return current;
		return new BackgroundSyncQueue.PlayerSample(current.tick(), current.dimension(), current.x(), current.z(), true);
	}

	/** Forget this session: it disconnected, or it will receive nothing more. */
	public void retire(UUID session) {
		Objects.requireNonNull(session, "session");
		last.remove(session);
		sender.retire(session);
	}

	/** How many sessions this stepper is tracking. */
	public int sessionCount() {
		return last.size();
	}
}
