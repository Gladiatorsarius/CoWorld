package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NeighborUpdateBoundaryTest {
	@BeforeAll
	static void verifyAccessorShape() throws AdapterAccessor.Mismatch {
		NeighborUpdateBoundary.verifySites();
	}

	@Test
	void acceptsAnEmptyQueue() {
		assertDoesNotThrow(() -> NeighborUpdateBoundary.requireEmpty(
			new NeighborUpdateBoundary.Counts(0, 0, 0)));
	}

	@Test
	void refusesAStackThatStillHoldsAnUpdate() {
		var refused = assertThrows(NeighborUpdateBoundary.Pending.class,
			() -> NeighborUpdateBoundary.requireEmpty(new NeighborUpdateBoundary.Counts(1, 0, 0)));
		assertTrue(refused.getMessage().contains("stack=1"), refused.getMessage());
	}

	@Test
	void refusesALayerThatStillHoldsAnUpdate() {
		assertThrows(NeighborUpdateBoundary.Pending.class,
			() -> NeighborUpdateBoundary.requireEmpty(new NeighborUpdateBoundary.Counts(0, 1, 0)));
	}

	@Test
	void refusesAnOpenCascade() {
		var refused = assertThrows(NeighborUpdateBoundary.Pending.class,
			() -> NeighborUpdateBoundary.requireEmpty(new NeighborUpdateBoundary.Counts(0, 0, 2)));
		assertTrue(refused.getMessage().contains("count=2"), refused.getMessage());
	}

	@Test
	void carriesTheCountsItRefusedOn() {
		var refused = assertThrows(NeighborUpdateBoundary.Pending.class,
			() -> NeighborUpdateBoundary.requireEmpty(new NeighborUpdateBoundary.Counts(2, 1, 3)));
		assertEquals(new NeighborUpdateBoundary.Counts(2, 1, 3), refused.counts());
	}
}
