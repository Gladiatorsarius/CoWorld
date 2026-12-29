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
	private static final String DIMENSION = "minecraft:overworld";
	private static final String NETHER = "minecraft:the_nether";
	private static final ChunkPos CHUNK = new ChunkPos(-2, 3);
	private static final long GENERATION = 3;
	private final SubServerChunkVersions versions = new SubServerChunkVersions();

	@Test
	void anAnchoredChunkKeepsTheBoundaryItWasInstalledAt() {
		assertTrue(versions.anchor(DIMENSION, CHUNK, 100, 5, GENERATION));

		var boundary = versions.boundary(DIMENSION, CHUNK).orElseThrow();
		assertEquals(100, boundary.completedTick());
		assertEquals(5, boundary.version());
		assertEquals(Set.of(new SubServerChunkVersions.Key(DIMENSION, CHUNK)), versions.chunks());
	}

	@Test
	void aChangedTickAdvancesTheVersionByExactlyOne() {
		versions.anchor(DIMENSION, CHUNK, 100, 5, GENERATION);

		assertTrue(versions.advance(DIMENSION, CHUNK, 101));

		var boundary = versions.boundary(DIMENSION, CHUNK).orElseThrow();
		assertEquals(101, boundary.completedTick());
		assertEquals(6, boundary.version());
	}

	@Test
	void anUnchangedTickMovesTheBoundaryAndKeepsTheVersion() {
		versions.anchor(DIMENSION, CHUNK, 100, 5, GENERATION);

		assertTrue(versions.unchanged(DIMENSION, CHUNK, 101));

		var boundary = versions.boundary(DIMENSION, CHUNK).orElseThrow();
		assertEquals(101, boundary.completedTick());
		assertEquals(5, boundary.version());
	}

	@Test
	void aTickThatDoesNotMoveForwardIsRefused() {
		versions.anchor(DIMENSION, CHUNK, 100, 5, GENERATION);

		assertFalse(versions.advance(DIMENSION, CHUNK, 100), "the same tick cannot count twice");
		assertFalse(versions.advance(DIMENSION, CHUNK, 99), "a stale tick cannot move the boundary back");
		assertFalse(versions.unchanged(DIMENSION, CHUNK, 100));
		assertEquals(5, versions.boundary(DIMENSION, CHUNK).orElseThrow().version());
	}

	@Test
	void aChunkThatWasNeverAnchoredCannotAdvance() {
		assertFalse(versions.advance(DIMENSION, CHUNK, 101));
		assertFalse(versions.unchanged(DIMENSION, CHUNK, 101));
		assertTrue(versions.boundary(DIMENSION, CHUNK).isEmpty());
		assertTrue(versions.chunks().isEmpty());
	}

	@Test
	void anOlderAnchorIsRefusedAndANewerOneWins() {
		versions.anchor(DIMENSION, CHUNK, 100, 5, GENERATION);

		assertFalse(versions.anchor(DIMENSION, CHUNK, 99, 4, GENERATION), "an install cannot move a chunk back");
		assertTrue(versions.anchor(DIMENSION, CHUNK, 102, 6, GENERATION));

		assertEquals(102, versions.boundary(DIMENSION, CHUNK).orElseThrow().completedTick());
		assertEquals(6, versions.boundary(DIMENSION, CHUNK).orElseThrow().version());
	}

	@Test
	void aBoundaryFromAnotherGenerationIsReplacedRatherThanCompared() {
		versions.anchor(DIMENSION, CHUNK, 500, 20, GENERATION);

		// A chunk handed out again starts a new ownership, and a version from the previous one says nothing about the
		// new one: it can be lower without being older.
		assertTrue(versions.anchor(DIMENSION, CHUNK, 40, 1, GENERATION + 1),
			"a new generation is not compared with the old one");

		var boundary = versions.boundary(DIMENSION, CHUNK).orElseThrow();
		assertEquals(40, boundary.completedTick());
		assertEquals(1, boundary.version());
		assertEquals(GENERATION + 1, boundary.generation());
		assertFalse(versions.anchor(DIMENSION, CHUNK, 30, 0, GENERATION + 1),
			"inside the new generation it still cannot move back");
	}

	@Test
	void theSamePositionInTwoDimensionsIsTwoChunks() {
		// A child holds the same position in the overworld and in the nether at once, and the two have nothing to do
		// with each other. A boundary keyed by position alone would make the overworld's version refuse the nether's,
		// and a nether chunk whose version can never overtake is refused stale on every resend.
		assertTrue(versions.anchor(DIMENSION, CHUNK, 900, 30, GENERATION));

		assertTrue(versions.anchor(NETHER, CHUNK, 5, 0, GENERATION),
			"the nether's chunk is not compared with the overworld's");

		assertEquals(30, versions.boundary(DIMENSION, CHUNK).orElseThrow().version());
		assertEquals(0, versions.boundary(NETHER, CHUNK).orElseThrow().version());
		assertEquals(2, versions.chunks().size());

		assertTrue(versions.drop(NETHER, CHUNK));
		assertEquals(30, versions.boundary(DIMENSION, CHUNK).orElseThrow().version(),
			"dropping one dimension's chunk leaves the other's boundary standing");
	}

	@Test
	void aDroppedChunkStartsCleanWhenItIsAnchoredAgain() {
		versions.anchor(DIMENSION, CHUNK, 100, 5, GENERATION);

		assertTrue(versions.drop(DIMENSION, CHUNK));
		assertTrue(versions.boundary(DIMENSION, CHUNK).isEmpty());
		assertFalse(versions.drop(DIMENSION, CHUNK), "a chunk that is not held cannot be dropped twice");

		assertTrue(versions.anchor(DIMENSION, CHUNK, 100, 5, GENERATION),
			"a fresh anchor is not compared with the dropped one");
	}

	@Test
	void theCatchUpBoundaryIsTheSamePair() {
		versions.anchor(DIMENSION, CHUNK, 100, 5, GENERATION);

		assertEquals(new ChunkCatchUp.Boundary(100, 5), versions.catchUpBoundary(DIMENSION, CHUNK).orElseThrow());
		assertTrue(versions.catchUpBoundary(DIMENSION, new ChunkPos(9, 9)).isEmpty());
	}

	@Test
	void aNegativeBoundaryIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new SubServerChunkVersions.Boundary(-1, 0, 0));
		assertThrows(IllegalArgumentException.class, () -> new SubServerChunkVersions.Boundary(0, -1, 0));
		assertThrows(NullPointerException.class, () -> versions.anchor(null, CHUNK, 0, 0, 0));
		assertThrows(NullPointerException.class, () -> versions.anchor(DIMENSION, null, 0, 0, 0));
	}

	@Test
	void aNullChunkIsNeverHeld() {
		assertTrue(versions.boundary(DIMENSION, null).isEmpty());
		assertTrue(versions.catchUpBoundary(DIMENSION, null).isEmpty());
		assertFalse(versions.drop(DIMENSION, null));
		assertFalse(versions.advance(DIMENSION, null, 1));
	}
}
