package gladiatorsarius.coworld.server.subserver;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerChunkVersionsTest {
	private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
	private static final ChunkPos CHUNK = new ChunkPos(-2, 3);
	private final SubServerChunkVersions versions = new SubServerChunkVersions();

	@Test
	void anAnchoredChunkKeepsTheBoundaryItWasInstalledAt() {
		assertTrue(versions.anchor(WORLD, CHUNK, 100, 5));

		var boundary = versions.boundary(WORLD, CHUNK).orElseThrow();
		assertEquals(100, boundary.completedTick());
		assertEquals(5, boundary.version());
	}

	@Test
	void aChunkThatWasNeverAnchoredIsNotHeld() {
		assertTrue(versions.boundary(WORLD, CHUNK).isEmpty());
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
	void aProducedBoundaryThatWouldMoveTheChunkBackIsRefused() {
		assertTrue(versions.anchor(WORLD, CHUNK, 100, 5));
		assertTrue(versions.produced(WORLD, CHUNK, 105, 6));

		assertFalse(versions.produced(WORLD, CHUNK, 104, 6), "production cannot move a chunk back");
		assertFalse(versions.produced(WORLD, CHUNK, 105, 5), "production cannot take a version back");

		assertEquals(new SubServerChunkVersions.Boundary(105, 6), versions.boundary(WORLD, CHUNK).orElseThrow());
		assertEquals(new SubServerChunkVersions.Boundary(100, 5),
			versions.installedAnchor(WORLD, CHUNK).orElseThrow(), "production moved the install anchor");
	}

	@Test
	void aDroppedChunkLosesItsInstallAnchorToo() {
		assertTrue(versions.anchor(WORLD, CHUNK, 100, 5));
		assertTrue(versions.produced(WORLD, CHUNK, 105, 6));

		assertTrue(versions.drop(WORLD, CHUNK));

		assertTrue(versions.boundary(WORLD, CHUNK).isEmpty());
		assertTrue(versions.installedAnchor(WORLD, CHUNK).isEmpty(), "the dropped chunk kept its install anchor");
	}

	@Test
	void theCatchUpBoundaryIsTheSamePair() {
		versions.anchor(WORLD, CHUNK, 100, 5);

		assertEquals(java.util.Optional.of(new SubServerChunkVersions.Boundary(100, 5)),
			versions.boundary(WORLD, CHUNK));
		assertEquals(versions.boundary(WORLD, CHUNK), versions.installedAnchor(WORLD, CHUNK),
			"an anchor writes the produced boundary and the install anchor from the same pair");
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
		assertFalse(versions.drop(WORLD, null));
		assertFalse(versions.drop(null, CHUNK));
	}

	@Test
	void aBoundaryAtTheFirstTickIsAllowed() {
		var boundary = new SubServerChunkVersions.Boundary(0, 0);

		assertEquals(0, boundary.completedTick(), "a boundary at tick zero is not negative");
		assertEquals(0, boundary.version());
	}

	@Test
	void aBoundaryAtTheOneTheChunkAlreadyHasIsAccepted() {
		versions.anchor(WORLD, CHUNK, 100, 5);

		assertTrue(versions.anchor(WORLD, CHUNK, 100, 5), "an anchor at the boundary the chunk already has was refused");
		assertTrue(versions.produced(WORLD, CHUNK, 100, 5), "a produced boundary at the one it already has was refused");
	}

}
