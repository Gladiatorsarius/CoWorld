package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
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
	}

	/** Where one snapshot goes. The caller owns the connection and the failure handling. */
	public interface Sends {
		void send(UUID session, SnapshotPackets.Snapshot snapshot);
	}

	private final ChunkSnapshotSender sender;
	private final Chunks chunks;
	private final Map<UUID, BackgroundSyncQueue.PlayerSample> last = new HashMap<>();

	public SessionSnapshots(ChunkSnapshotSender sender, Chunks chunks) {
		this.sender = Objects.requireNonNull(sender, "sender");
		this.chunks = Objects.requireNonNull(chunks, "chunks");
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
		var center = new ChunkPos((int) Math.floor(current.x()) >> 4, (int) Math.floor(current.z()) >> 4);
		var sets = chunks.forSession(session, current.dimension(), center);
		var snapshot = sender.next(session, previous, current, sets.ownership(), sets.view(), Map.of());
		last.put(session, current);
		if (snapshot.isEmpty()) return false;
		sends.send(session, snapshot.get());
		return true;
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
