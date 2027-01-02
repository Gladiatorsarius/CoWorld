package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerBorderMovesTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final UUID PLAYER = new UUID(0, 61);
	private static final ChunkPos FROM = new ChunkPos(0, 0);
	private static final ChunkPos TO = new ChunkPos(1, 0);

	private final Map<ChunkPos, TransferUnit> units = new HashMap<>();
	private final PlayerBorderMoves moves = new PlayerBorderMoves();

	@Test
	void theLedgerSeamIsTheLedgersOwnAnswer() {
		var ledger = new OwnershipLedger(10);

		var units = PlayerBorderMoves.unitsOf(ledger);

		assertNotNull(units);
		assertEquals(ledger.unitAt(OVERWORLD, FROM), units.unitAt(OVERWORLD, FROM));
		assertEquals(Optional.empty(), units.unitAt(OVERWORLD, FROM));
	}

	@Test
	void aCrossingOutOfOneUnitAndIntoAnotherMovesBoth() {
		var left = unit(0, 0);
		var entered = unit(1, 0);
		units.put(FROM, left);
		units.put(TO, entered);

		var crossing = moves.movesFor(crossing(7L), (dimension, position) -> Optional.ofNullable(units.get(position)));

		var result = crossing.orElseThrow();
		assertEquals(7L, result.id(), "the crossing keeps the id it was decided under");
		assertEquals(2, result.moves().size());
		assertEquals(new PlayerBorderMoves.Move(left, PlayerBorderMoves.Direction.LEAVING), result.moves().get(0));
		assertEquals(new PlayerBorderMoves.Move(entered, PlayerBorderMoves.Direction.ENTERING), result.moves().get(1));
	}

	@Test
	void aUnitIsNamedWholeNotByTheChunkThePlayerTouched() {
		// The entered unit covers both chunks; entering one of them names all of it.
		var entered = new TransferUnit(OVERWORLD, Set.of(TO, new ChunkPos(2, 0), new ChunkPos(3, 0)));
		units.put(TO, entered);

		var result = moves.movesFor(crossing(1L), (dimension, position) -> Optional.ofNullable(units.get(position))).orElseThrow();

		assertEquals(1, result.moves().size());
		assertEquals(entered, result.moves().getFirst().unit());
		assertEquals(3, result.moves().getFirst().unit().chunks().size());
	}

	@Test
	void aCrossingInsideOneUnitMovesNothing() {
		var both = unit(0, 0);
		units.put(FROM, both);
		units.put(TO, both);

		assertTrue(moves.movesFor(crossing(2L), (dimension, position) -> Optional.ofNullable(units.get(position))).isEmpty(),
			"a player who never left the unit changes no owner");
	}

	@Test
	void aChunkNoUnitCoversHasNothingToMove() {
		units.put(TO, unit(1, 0));

		var result = moves.movesFor(crossing(3L), (dimension, position) -> Optional.ofNullable(units.get(position))).orElseThrow();

		assertEquals(1, result.moves().size(), "only the entered unit moves");
		assertEquals(PlayerBorderMoves.Direction.ENTERING, result.moves().getFirst().direction());
	}

	@Test
	void aCrossingWithNoUnitsAtAllMovesNothing() {
		assertTrue(moves.movesFor(crossing(4L), (dimension, position) -> Optional.ofNullable(units.get(position))).isEmpty());
	}

	private static PlayerBorderCoordinator.Crossing crossing(long id) {
		return new PlayerBorderCoordinator.Crossing(id, PLAYER, OVERWORLD, FROM, OVERWORLD, TO,
			OwnershipLedger.RealServer.INSTANCE, new OwnershipLedger.SubServer(new UUID(0, 62)), 3L, 40L);
	}

	private static TransferUnit unit(int x, int z) {
		return new TransferUnit(OVERWORLD, Set.of(new ChunkPos(x, z)));
	}
}
