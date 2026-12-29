package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The player states that arrived for this child, waiting for the next tick tail to become players.
 *
 * <p>A transfer arrives on the link's reader thread, and making a player touches a level, so it cannot be done there:
 * the arrival is queued and taken at the tail, the same way a snapshot is. One arrival per tail and the newest wins,
 * because a player is spawned from the state the real server last sent, not from every state it ever sent.
 *
 * <p>The spawn itself is the caller's: this class decides which transfer is taken and when, not how a player is made.
 * Server thread for {@link #take}.
 */
public final class ChildPlayerArrivals {
	/** Makes the player a transfer describes, or empty when the transfer does not read. */
	public interface Spawns {
		Optional<?> spawn(PlayerStatePackets.Transfer transfer);
	}

	private final ConcurrentLinkedQueue<PlayerStatePackets.Transfer> waiting = new ConcurrentLinkedQueue<>();

	/** One transfer arrived. Safe from the link's reader thread. */
	public void arrived(PlayerStatePackets.Transfer transfer) {
		Objects.requireNonNull(transfer, "transfer");
		waiting.add(transfer);
	}

	/**
	 * Take the newest arrival, if there is one, and spawn the player it describes.
	 *
	 * @return the spawned player, or empty when nothing arrived or the transfer did not read
	 */
	public Optional<?> take(Spawns spawns) {
		Objects.requireNonNull(spawns, "spawns");
		PlayerStatePackets.Transfer newest = null;
		PlayerStatePackets.Transfer next;
		while ((next = waiting.poll()) != null) {
			newest = next;
		}
		if (newest == null) return Optional.empty();
		return spawns.spawn(newest);
	}

	/** How many arrivals are waiting. */
	public int waiting() {
		return waiting.size();
	}

	/** Every arrival is dropped, for a shutdown or a session that ended. */
	public void clear() {
		waiting.clear();
	}
}
