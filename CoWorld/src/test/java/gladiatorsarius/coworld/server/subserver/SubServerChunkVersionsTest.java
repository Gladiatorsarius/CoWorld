package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerChunkVersionsTest {
	private static final ChunkPos CHUNK = new ChunkPos(-2, 3);
	private static final long GENERATION = 3;
	private final SubServerChunkVersions versions = new SubServerChunkVersions();

	@Test
	void anAnchoredChunkKeepsTheBoundaryItWasInstalledAt() {
		assertTrue(versions.anchor(CHUNK, 100, 5, GENERATION));

		var boundary = versions.boundary(CHUNK).orElseThrow();
		assertEquals(100, boundary.completedTick());
		assertEquals(5, boundary.version());
		assertEquals(Set.of(CHUNK), versions.chunks());
	}

	@Test
	void aChangedTickAdvancesTheVersionByExactlyOne() {
		versions.anchor(CHUNK, 100, 5, GENERATION);

		assertTrue(versions.advance(CHUNK, 101));

		var boundary = versions.boundary(CHUNK).orElseThrow();
		assertEquals(101, boundary.completedTick());
		assertEquals(6, boundary.version());
	}

	@Test
	void anUnchangedTickMovesTheBoundaryAndKeepsTheVersion() {
		versions.anchor(CHUNK, 100, 5, GENERATION);

		assertTrue(versions.unchanged(CHUNK, 101));

		var boundary = versions.boundary(CHUNK).orElseThrow();
		assertEquals(101, boundary.completedTick());
		assertEquals(5, boundary.version());
	}

	@Test
	void aTickThatDoesNotMoveForwardIsRefused() {
		versions.anchor(CHUNK, 100, 5, GENERATION);

		assertFalse(versions.advance(CHUNK, 100), "the same tick cannot count twice");
		assertFalse(versions.advance(CHUNK, 99), "a stale tick cannot move the boundary back");
		assertFalse(versions.unchanged(CHUNK, 100));
		assertEquals(5, versions.boundary(CHUNK).orElseThrow().version());
	}

	@Test
	void aChunkThatWasNeverAnchoredCannotAdvance() {
		assertFalse(versions.advance(CHUNK, 101));
		assertFalse(versions.unchanged(CHUNK, 101));
		assertTrue(versions.boundary(CHUNK).isEmpty());
		assertTrue(versions.chunks().isEmpty());
	}

	@Test
	void anOlderAnchorIsRefusedAndANewerOneWins() {
		versions.anchor(CHUNK, 100, 5, GENERATION);

		assertFalse(versions.anchor(CHUNK, 99, 4, GENERATION), "an install cannot move a chunk back");
		assertTrue(versions.anchor(CHUNK, 102, 6, GENERATION));

		assertEquals(102, versions.boundary(CHUNK).orElseThrow().completedTick());
		assertEquals(6, versions.boundary(CHUNK).orElseThrow().version());
	}

	@Test
	void aBoundaryFromAnotherGenerationIsReplacedRatherThanCompared() {
		versions.anchor(CHUNK, 500, 20, GENERATION);

		// A chunk handed out again starts a new ownership, and a version from the previous one says nothing about the
		// new one: it can be lower without being older.
		assertTrue(versions.anchor(CHUNK, 40, 1, GENERATION + 1), "a new generation is not compared with the old one");

		var boundary = versions.boundary(CHUNK).orElseThrow();
		assertEquals(40, boundary.completedTick());
		assertEquals(1, boundary.version());
		assertEquals(GENERATION + 1, boundary.generation());
		assertFalse(versions.anchor(CHUNK, 30, 0, GENERATION + 1), "inside the new generation it still cannot move back");
	}

	@Test
	void aDroppedChunkStartsCleanWhenItIsAnchoredAgain() {
		versions.anchor(CHUNK, 100, 5, GENERATION);

		assertTrue(versions.drop(CHUNK));
		assertTrue(versions.boundary(CHUNK).isEmpty());
		assertFalse(versions.drop(CHUNK), "a chunk that is not held cannot be dropped twice");

		assertTrue(versions.anchor(CHUNK, 100, 5, GENERATION), "a fresh anchor is not compared with the dropped one");
	}

	@Test
	void theCatchUpBoundaryIsTheSamePair() {
		versions.anchor(CHUNK, 100, 5, GENERATION);

		assertEquals(new ChunkCatchUp.Boundary(100, 5), versions.catchUpBoundary(CHUNK).orElseThrow());
		assertTrue(versions.catchUpBoundary(new ChunkPos(9, 9)).isEmpty());
	}

	@Test
	void aNegativeBoundaryIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new SubServerChunkVersions.Boundary(-1, 0, 0));
		assertThrows(IllegalArgumentException.class, () -> new SubServerChunkVersions.Boundary(0, -1, 0));
		assertThrows(NullPointerException.class, () -> versions.anchor(null, 0, 0, 0));
	}

	@Test
	void aNullChunkIsNeverHeld() {
		assertTrue(versions.boundary(null).isEmpty());
		assertTrue(versions.catchUpBoundary(null).isEmpty());
		assertFalse(versions.drop(null));
		assertFalse(versions.advance(null, 1));
	}
}
