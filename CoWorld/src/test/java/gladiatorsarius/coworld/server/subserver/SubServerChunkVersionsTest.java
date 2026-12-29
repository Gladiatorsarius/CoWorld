package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerChunkVersionsTest {
	private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
	private static final Identifier NETHER = Identifier.parse("minecraft:the_nether");
	private static final ChunkPos CHUNK = new ChunkPos(-2, 3);
	private final SubServerChunkVersions versions = new SubServerChunkVersions();

	@Test
	void anAnchoredChunkKeepsTheBoundaryItWasInstalledAt() {
		assertTrue(versions.anchor(WORLD, CHUNK, 100, 5));

		var boundary = versions.boundary(WORLD, CHUNK).orElseThrow();
		assertEquals(100, boundary.completedTick());
		assertEquals(5, boundary.version());
		assertEquals(Set.of(new SubServerChunkVersions.Key(WORLD, CHUNK)), versions.chunks());
	}

	@Test
	void aChangedTickAdvancesTheVersionByExactlyOne() {
		versions.anchor(WORLD, CHUNK, 100, 5);

		assertTrue(versions.advance(WORLD, CHUNK, 101));

		var boundary = versions.boundary(WORLD, CHUNK).orElseThrow();
		assertEquals(101, boundary.completedTick());
		assertEquals(6, boundary.version());
	}

	@Test
	void anUnchangedTickMovesTheBoundaryAndKeepsTheVersion() {
		versions.anchor(WORLD, CHUNK, 100, 5);

		assertTrue(versions.unchanged(WORLD, CHUNK, 101));

		var boundary = versions.boundary(WORLD, CHUNK).orElseThrow();
		assertEquals(101, boundary.completedTick());
		assertEquals(5, boundary.version());
	}

	@Test
	void aTickThatDoesNotMoveForwardIsRefused() {
		versions.anchor(WORLD, CHUNK, 100, 5);

		assertFalse(versions.advance(WORLD, CHUNK, 100), "the same tick cannot count twice");
		assertFalse(versions.advance(WORLD, CHUNK, 99), "a stale tick cannot move the boundary back");
		assertFalse(versions.unchanged(WORLD, CHUNK, 100));
		assertEquals(5, versions.boundary(WORLD, CHUNK).orElseThrow().version());
	}

	@Test
	void aChunkThatWasNeverAnchoredCannotAdvance() {
		assertFalse(versions.advance(WORLD, CHUNK, 101));
		assertFalse(versions.unchanged(WORLD, CHUNK, 101));
		assertTrue(versions.boundary(WORLD, CHUNK).isEmpty());
		assertTrue(versions.chunks().isEmpty());
	}

	@Test
	void anOlderAnchorIsRefusedAndANewerOneWins() {
		versions.anchor(WORLD, CHUNK, 100, 5);

		assertFalse(versions.anchor(WORLD, CHUNK, 99, 4), "an install cannot move a chunk back");
		assertTrue(versions.anchor(WORLD, CHUNK, 102, 6));

		assertEquals(102, versions.boundary(WORLD, CHUNK).orElseThrow().completedTick());
		assertEquals(6, versions.boundary(WORLD, CHUNK).orElseThrow().version());
	}

	@Test
	void aDroppedChunkStartsCleanWhenItIsAnchoredAgain() {
		versions.anchor(WORLD, CHUNK, 100, 5);

		assertTrue(versions.drop(WORLD, CHUNK));
		assertTrue(versions.boundary(WORLD, CHUNK).isEmpty());
		assertFalse(versions.drop(WORLD, CHUNK), "a chunk that is not held cannot be dropped twice");

		assertTrue(versions.anchor(WORLD, CHUNK, 100, 5), "a fresh anchor is not compared with the dropped one");
	}

	@Test
	void theCatchUpBoundaryIsTheSamePair() {
		versions.anchor(WORLD, CHUNK, 100, 5);

		assertEquals(new ChunkCatchUp.Boundary(100, 5), versions.catchUpBoundary(WORLD, CHUNK).orElseThrow());
		assertTrue(versions.catchUpBoundary(WORLD, new ChunkPos(9, 9)).isEmpty());
	}

	@Test
	void theSamePositionInTwoDimensionsKeepsTwoBoundaries() {
		assertTrue(versions.anchor(WORLD, CHUNK, 100, 5));
		assertTrue(versions.anchor(NETHER, CHUNK, 20, 2));

		assertTrue(versions.advance(WORLD, CHUNK, 101), "a completed tick in one dimension moves its own boundary");

		assertEquals(101, versions.boundary(WORLD, CHUNK).orElseThrow().completedTick(),
			"the overworld chunk reached the tick it completed");
		assertEquals(20, versions.boundary(NETHER, CHUNK).orElseThrow().completedTick(),
			"while the nether chunk at the same coordinates did not move");
		assertEquals(2, versions.boundary(NETHER, CHUNK).orElseThrow().version());
		assertTrue(versions.drop(WORLD, CHUNK), "and dropping one dimension's chunk leaves the other alone");
		assertTrue(versions.boundary(NETHER, CHUNK).isPresent());
	}

	@Test
	void aNegativeBoundaryIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new SubServerChunkVersions.Boundary(-1, 0));
		assertThrows(IllegalArgumentException.class, () -> new SubServerChunkVersions.Boundary(0, -1));
		assertThrows(NullPointerException.class, () -> versions.anchor(null, CHUNK, 0, 0));
	}

	@Test
	void aNullChunkIsNeverHeld() {
		assertTrue(versions.boundary(null, CHUNK).isEmpty());
		assertTrue(versions.boundary(WORLD, null).isEmpty());
		assertTrue(versions.catchUpBoundary(WORLD, null).isEmpty());
		assertFalse(versions.drop(WORLD, null));
		assertFalse(versions.drop(null, CHUNK));
		assertFalse(versions.advance(WORLD, null, 1));
	}
}
