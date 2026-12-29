package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.log.CoWorldLog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The crossings this server has decided and not yet handed on, one per player, each with the units it moves.
 *
 * <p>The coordinator decides a crossing and keeps it under a monotonic id; the moves name the units that follow from
 * it. This is the loop that puts the two together once per tick, so whoever triggers handovers - lane D's trigger, or
 * a caller of its own - reads a stream of crossings rather than walking the coordinator itself.
 *
 * <p>A crossing is handed on once. The id is monotonic, so a crossing read again on a later tick is the same crossing
 * and is skipped; a new crossing for the same player has a higher id and is handed on. A player whose crossing moves
 * no unit is not handed on at all, and its id is still remembered so it is not reconsidered every tick.
 *
 * <p>Server thread only. It starts nothing: it names what should move and leaves the handover to its caller.
 */
public final class PlayerBorderCrossingFeed {
	/** Where a player's last decided crossing comes from. */
	public interface Crossings {
		/** The last crossing this player's authority produced, or null when there has not been one. */
		PlayerBorderCoordinator.Crossing crossing(UUID playerId);
	}

	/** Where a handed-on crossing goes. */
	public interface Sends {
		void crossing(PlayerBorderMoves.Crossing crossing);
	}

	private final PlayerBorderMoves moves = new PlayerBorderMoves();
	private final Map<UUID, Long> handed = new HashMap<>();

	/** The coordinator as this feed, so a caller wires one method and gets the stream. */
	public static Crossings crossingsOf(PlayerBorderCoordinator coordinator) {
		Objects.requireNonNull(coordinator, "coordinator");
		return coordinator::crossing;
	}

	/**
	 * Hand on every crossing that is new since this was last asked about that player.
	 *
	 * @return how many crossings were handed on
	 */
	public int tick(List<UUID> players, Crossings crossings, PlayerBorderMoves.Units units, Sends sends) {
		Objects.requireNonNull(players, "players");
		Objects.requireNonNull(crossings, "crossings");
		Objects.requireNonNull(units, "units");
		Objects.requireNonNull(sends, "sends");
		int handedOn = 0;
		// The caller built this list for this call - the standing set of one tick - so it is walked as it is rather
		// than copied. A copy per tick is a per-tick allocation on the server thread for a list nobody else holds.
		for (UUID playerId : players) {
			Objects.requireNonNull(playerId, "playerId");
			PlayerBorderCoordinator.Crossing crossing = crossings.crossing(playerId);
			if (crossing == null) continue;
			Long last = handed.get(playerId);
			if (last != null && last >= crossing.id()) continue;
			Optional<PlayerBorderMoves.Crossing> moves = this.moves.movesFor(crossing, units);
			handed.put(playerId, crossing.id());
			if (moves.isEmpty()) {
				CoWorldLog.debug("[playerborder] crossing moves nothing player={} crossing={}", playerId,
					crossing.id());
				continue;
			}
			sends.crossing(moves.get());
			handedOn++;
		}
		return handedOn;
	}

	/** How many players this feed has already handed a crossing on for. */
	public int remembered() {
		return handed.size();
	}

	/** A player's connection ended: their next crossing is handed on afresh. */
	public void forget(UUID playerId) {
		handed.remove(Objects.requireNonNull(playerId, "playerId"));
	}

	/** Every record is dropped, for a shutdown. */
	public void clear() {
		handed.clear();
	}
}
