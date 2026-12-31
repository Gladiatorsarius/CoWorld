package gladiatorsarius.coworld.server.rejoin;

import gladiatorsarius.coworld.server.arbitration.TpsGuard;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActiveCacheAreaTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Identifier NETHER = Identifier.fromNamespaceAndPath("minecraft", "the_nether");

	@Test
	void floorsNegativeBlockCoordinates() {
		var area = ActiveCacheArea.around(OVERWORLD, -0.25, -16.25, 0, 0, 0, 0);

		assertEquals(new ChunkPos(-1, -2), area.center());
	}

	@Test
	void zeroRadiiIncludeOnlyTheCenterInTheCurrentDimension() {
		var area = ActiveCacheArea.around(OVERWORLD, 0, 16, 0, 8, 0, 8);

		assertTrue(area.contains(OVERWORLD, new ChunkPos(0, 1)));
		assertFalse(area.contains(OVERWORLD, new ChunkPos(0, 2)));
		assertFalse(area.contains(NETHER, new ChunkPos(0, 1)));
	}

	@Test
	void largerCappedViewSquareIncludesCornersButDoesNotAddRadii() {
		var area = ActiveCacheArea.around(OVERWORLD, 0, 0, 2, 8, 10, 4);

		assertEquals(2, area.baseOwnershipRadius());
		assertEquals(4, area.viewRadius());
		assertTrue(area.contains(OVERWORLD, new ChunkPos(-4, 4)));
		assertFalse(area.contains(OVERWORLD, new ChunkPos(-5, 0)));
	}

	@Test
	void coverageKeepsTheBaseOwnershipSquareAfterTpsReduction() {
		int effective = TpsGuard.effectiveRadius(8, 5, 4);
		var area = ActiveCacheArea.around(OVERWORLD, 0, 0, 8, 5, 2, 8);

		assertEquals(1, effective);
		assertEquals(5, area.baseOwnershipRadius());
		assertEquals(2, area.viewRadius());
		assertTrue(area.contains(OVERWORLD, new ChunkPos(5, -5)));
		assertFalse(area.contains(OVERWORLD, new ChunkPos(6, 0)));
	}

	@Test
	void coordinateDistanceDoesNotWrap() {
		var area = ActiveCacheArea.around(OVERWORLD, 16.0 * Integer.MAX_VALUE, 0, 1, 1, 1, 1);

		assertFalse(area.contains(OVERWORLD, new ChunkPos(Integer.MIN_VALUE, 0)));
	}

	@Test
	void rejectsAWorldPositionWithoutARepresentableChunk() {
		assertThrows(IllegalArgumentException.class,
			() -> ActiveCacheArea.around(OVERWORLD, Double.NaN, 0, 1, 1, 1, 1));
		assertThrows(IllegalArgumentException.class,
			() -> ActiveCacheArea.around(OVERWORLD, 0, 16.0 * (Integer.MAX_VALUE + 1L), 1, 1, 1, 1));
	}

	@Test
	void rejectsNegativeDistancesAndCaps() {
		assertThrows(IllegalArgumentException.class,
			() -> ActiveCacheArea.around(OVERWORLD, 0, 0, -1, 8, 8, 8));
		assertThrows(IllegalArgumentException.class,
			() -> ActiveCacheArea.around(OVERWORLD, 0, 0, 8, 8, 8, -1));
	}

	@Test
	void theBlockCoordinateRangeIsAcceptedAtBothEndsAndRefusedBeyondThem() {
		double lowest = 16.0 * Integer.MIN_VALUE;
		double highest = 16.0 * Integer.MAX_VALUE;

		assertEquals(new ChunkPos(Integer.MIN_VALUE, Integer.MAX_VALUE),
			ActiveCacheArea.around(OVERWORLD, lowest, highest, 2, 4, 4, 4).center());
		assertThrows(IllegalArgumentException.class,
			() -> ActiveCacheArea.around(OVERWORLD, lowest - 16.0, 0, 2, 4, 4, 4));
		assertThrows(IllegalArgumentException.class,
			() -> ActiveCacheArea.around(OVERWORLD, highest + 16.0, 0, 2, 4, 4, 4));
	}
}
