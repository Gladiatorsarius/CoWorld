package gladiatorsarius.coworld.common.cyclesync;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class UnitHistoryTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");

	@Test
	void theSameUnitAlwaysNamesTheSameHistory() {
		var unit = new TransferUnit(WORLD, Set.of(new ChunkPos(3, -4), new ChunkPos(0, 0)));

		assertEquals(UnitHistory.of(unit), UnitHistory.of(new TransferUnit(WORLD,
			Set.of(new ChunkPos(0, 0), new ChunkPos(3, -4)))));
	}

	@Test
	void theMembershipOrderDoesNotChangeTheHistory() {
		var ascending = new LinkedHashSet<ChunkPos>();
		ascending.add(new ChunkPos(-2, 5));
		ascending.add(new ChunkPos(0, 0));
		ascending.add(new ChunkPos(7, 1));
		var unsorted = new LinkedHashSet<ChunkPos>();
		unsorted.add(new ChunkPos(7, 1));
		unsorted.add(new ChunkPos(-2, 5));
		unsorted.add(new ChunkPos(0, 0));

		assertEquals(UnitHistory.of(new TransferUnit(WORLD, ascending)),
			UnitHistory.of(new TransferUnit(WORLD, unsorted)), "the history sorts its members, not its input");
	}

	@Test
	void anotherUnitOrDimensionNamesAnotherHistory() {
		var unit = new TransferUnit(WORLD, Set.of(new ChunkPos(0, 0)));

		assertNotEquals(UnitHistory.of(unit), UnitHistory.of(new TransferUnit(WORLD, Set.of(new ChunkPos(1, 0)))));
		assertNotEquals(UnitHistory.of(unit), UnitHistory.of(new TransferUnit(NETHER, Set.of(new ChunkPos(0, 0)))));
		assertEquals(WORLD.toString(), UnitHistory.of(unit).dimension());
	}
}
