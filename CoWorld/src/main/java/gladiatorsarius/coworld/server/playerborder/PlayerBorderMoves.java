package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The units one player crossing moves, and which way each goes.
 *
 * <p>A crossing is this server's decision that a player's authority moved from the chunk they stood in to the chunk
 * they entered. What follows from it is that units have to move: the unit the player left belongs back to the real
 * server, and the unit they entered is the one the destination may claim. This class turns that decision into the
 * units themselves, and nothing else - it sends nothing, starts no handover and moves no ownership.
 *
 * <p>A unit is named whole. {@code docs/player-border-handover.md} treats a transfer as one unit of several chunks, so
 * entering one chunk of a unit means the whole unit moves, never the single chunk the player happened to touch.
 *
 * <p>A crossing that stays inside one unit moves nothing: the player never left it, so no owner changes. A chunk no
 * unit has ever covered has nothing to move either, which is what a chunk the real server has always owned looks like.
 * That empty answer is load-bearing today: it is what the crossing feed uses to decide that a crossing moves nobody,
 * so a player is never frozen for a crossing with nothing behind it.
 *
 * <p>The units a crossing does move are carried for the consumer that actually moves them - the ownership side that
 * hands a unit back and lets the destination claim one. Nothing in this branch reads them yet, and a reader looking for
 * their consumer should know that rather than conclude they are dead.
 *
 * <p>Server thread only.
 */
public final class PlayerBorderMoves {
	/** Which way a unit moves. */
	public enum Direction {
		/** The player left this unit: it belongs back to the real server. */
		LEAVING,
		/** The player entered this unit: the destination may claim it. */
		ENTERING
	}

	/** One unit that moves, and which way. */
	public record Move(TransferUnit unit, Direction direction) {
		public Move {
			Objects.requireNonNull(unit, "unit");
			Objects.requireNonNull(direction, "direction");
		}
	}

	/** Everything one crossing moves, tagged with the crossing it came from so a repeat cannot start it twice. */
	public record Crossing(long id, java.util.UUID playerId, List<Move> moves) {
		public Crossing {
			Objects.requireNonNull(playerId, "playerId");
			moves = List.copyOf(moves);
		}
	}

	/** Where a chunk's committed unit comes from. */
	public interface Units {
		/** The committed unit containing this chunk, or empty when no unit has ever covered it. */
		Optional<TransferUnit> unitAt(Identifier dimension, ChunkPos position);
	}

	/**
	 * The ledger as this seam, so a caller has nothing to fill in: the ledger now names the unit each chunk was
	 * committed under, which is exactly what a crossing has to move.
	 */
	public static Units unitsOf(gladiatorsarius.coworld.server.ownership.OwnershipLedger ledger) {
		Objects.requireNonNull(ledger, "ledger");
		return ledger::unitAt;
	}

	/**
	 * The moves this crossing produces.
	 *
	 * @return the crossing with its moves, or empty when this crossing moves nothing
	 */
	public Optional<Crossing> movesFor(PlayerBorderCoordinator.Crossing crossing, Units units) {
		Objects.requireNonNull(crossing, "crossing");
		Objects.requireNonNull(units, "units");
		// The chunk the player left may be in another dimension - a portal is a crossing too - so each side is looked
		// up in its own.
		Optional<TransferUnit> left = units.unitAt(crossing.fromDimension(), crossing.from());
		Optional<TransferUnit> entered = units.unitAt(crossing.toDimension(), crossing.to());
		if (left.isPresent() && entered.isPresent() && left.get().equals(entered.get())) {
			// The player crossed a chunk border inside one unit: nothing changed hands.
			return Optional.empty();
		}
		var moves = new ArrayList<Move>(2);
		left.ifPresent(unit -> moves.add(new Move(unit, Direction.LEAVING)));
		entered.ifPresent(unit -> moves.add(new Move(unit, Direction.ENTERING)));
		if (moves.isEmpty()) return Optional.empty();
		return Optional.of(new Crossing(crossing.id(), crossing.playerId(), moves));
	}
}
