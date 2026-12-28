package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The state a crossing owes the destination, built once per ticket and handed to whoever sends it.
 *
 * <p>{@code PlayerBorderCoordinator} decides that a player's authority moved and keeps the ticket for it; what the
 * destination still needs is the player's own state. This is the step between the two: for every player whose ticket
 * this server has not yet built a transfer for, it reads that player's state and hands the transfer on. Nothing here
 * sends anything, decides that a crossing happened, or installs a transfer at the far end.
 *
 * <p>A ticket is built once. The coordinator keeps the last ticket until a later crossing replaces it, so building on
 * every tick would send the same state again and again; the same ticket is remembered per player and skipped. A player
 * whose state cannot be read produces no transfer at all rather than a partial one - the destination then keeps the
 * ledger's authority and the ticket stays owed, which is the state the coordinator already describes as owed state
 * rather than complete.
 *
 * <p>Server thread only, and it moves nobody.
 */
public final class PlayerBorderStateTickets {
	/** One crossing the coordinator is holding: which player, which destination generation, and at which tick. */
	public interface Ticket {
		UUID playerId();

		long destinationGeneration();

		long completedTick();
	}

	/** Where a player's state comes from: a real player, read as the format carries it. */
	public interface StateSource {
		/**
		 * The state transfer for this player at this ticket.
		 *
		 * @throws RuntimeException when the state cannot be read or encoded, in which case nothing is sent
		 */
		PlayerStatePackets.Transfer transfer(UUID playerId, long destinationGeneration, long completedTick);
	}

	/** Where a built transfer goes: the handover trigger's own send path. */
	public interface Sends {
		void send(PlayerStatePackets.Transfer transfer);
	}

	/** The ticket a player's state was last built for. */
	private record Built(long destinationGeneration, long completedTick) {
		private static Built of(Ticket ticket) {
			return new Built(ticket.destinationGeneration(), ticket.completedTick());
		}
	}

	private final Map<UUID, Built> built = new HashMap<>();

	/**
	 * Build and hand on the state for every ticket that is new to this player.
	 *
	 * @return how many transfers were handed on
	 */
	public int offer(List<? extends Ticket> owed, StateSource source, Sends sends) {
		Objects.requireNonNull(owed, "owed");
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(sends, "sends");
		int handed = 0;
		for (Ticket ticket : new ArrayList<>(owed)) {
			Objects.requireNonNull(ticket, "ticket");
			UUID playerId = Objects.requireNonNull(ticket.playerId(), "playerId");
			Built wanted = Built.of(ticket);
			if (wanted.equals(built.get(playerId))) continue;
			PlayerStatePackets.Transfer transfer;
			try {
				transfer = source.transfer(playerId, ticket.destinationGeneration(), ticket.completedTick());
			} catch (RuntimeException unreadable) {
				// The state could not be built whole, so the destination gets nothing: the ticket stays owed rather
				// than being marked done on the strength of a transfer nobody sent.
				CoWorldLog.debug("[playerborder] state not built player={} generation={} reason={}", playerId,
					ticket.destinationGeneration(), unreadable.getMessage());
				continue;
			}
			sends.send(transfer);
			built.put(playerId, wanted);
			handed++;
		}
		return handed;
	}

	/** How many players have a ticket this server has already built state for. */
	public int remembered() {
		return built.size();
	}

	/** A player's connection ended: their next ticket is built afresh. */
	public void forget(UUID playerId) {
		built.remove(Objects.requireNonNull(playerId, "playerId"));
	}

	/** Every record is dropped, for a shutdown. */
	public void clear() {
		built.clear();
	}
}
