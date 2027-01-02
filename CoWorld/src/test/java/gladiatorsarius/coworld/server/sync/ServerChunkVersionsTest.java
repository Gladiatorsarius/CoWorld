package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerChunkVersionsTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Identifier NETHER = Identifier.fromNamespaceAndPath("minecraft", "the_nether");
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(OVERWORLD, new ChunkPos(1, 1));

	private static ServerChunkVersions anchored() {
		var versions = new ServerChunkVersions();
		versions.anchor(CHUNK, 10L, 4L);
		return versions;
	}

	@Test
	void aChangedTickAdvancesTheVersionByOne() {
		var versions = anchored();

		assertTrue(versions.advance(CHUNK, 11L));

		assertEquals(new ServerChunkVersions.Boundary(11L, 5L), versions.boundary(CHUNK).orElseThrow());
	}

	@Test
	void anUnchangedTickKeepsTheVersion() {
		var versions = anchored();

		assertTrue(versions.unchanged(CHUNK, 11L));

		assertEquals(new ServerChunkVersions.Boundary(11L, 4L), versions.boundary(CHUNK).orElseThrow());
	}

	@Test
	void aChunkThatWasNeverAnchoredCannotAdvance() {
		var versions = new ServerChunkVersions();

		assertFalse(versions.advance(CHUNK, 11L));
		assertFalse(versions.unchanged(CHUNK, 11L));
		assertTrue(versions.boundary(CHUNK).isEmpty());
	}

	@Test
	void aTickThatDoesNotMoveForwardIsRefused() {
		var versions = anchored();

		assertFalse(versions.advance(CHUNK, 10L));
		assertFalse(versions.advance(CHUNK, 9L));
		assertFalse(versions.unchanged(CHUNK, 10L));
		assertEquals(new ServerChunkVersions.Boundary(10L, 4L), versions.boundary(CHUNK).orElseThrow());
	}

	@Test
	void anOlderAnchorIsRefusedAndANewerOneWins() {
		var versions = anchored();

		assertFalse(versions.anchor(CHUNK, 9L, 3L));
		assertTrue(versions.anchor(CHUNK, 12L, 6L));
		assertEquals(new ServerChunkVersions.Boundary(12L, 6L), versions.boundary(CHUNK).orElseThrow());
	}

	@Test
	void anAnchorEqualToTheCurrentOneIsAccepted() {
		var versions = anchored();

		assertTrue(versions.anchor(CHUNK, 10L, 4L),
			"an install that anchors the boundary the chunk already has is not refused");

		assertEquals(new ServerChunkVersions.Boundary(10L, 4L), versions.boundary(CHUNK).orElseThrow());
	}

	@Test
	void dimensionsAreSeparateChunks() {
		var versions = anchored();
		var nether = new ChunkHashComparer.ChunkKey(NETHER, new ChunkPos(1, 1));
		versions.anchor(nether, 10L, 1L);

		versions.advance(nether, 11L);

		assertEquals(4L, versions.boundary(CHUNK).orElseThrow().version());
		assertEquals(2L, versions.boundary(nether).orElseThrow().version());
		assertEquals(Set.of(CHUNK, nether), versions.chunks());
	}

	@Test
	void droppingAChunkStartsCleanNextTime() {
		var versions = anchored();

		assertTrue(versions.drop(CHUNK));

		assertTrue(versions.boundary(CHUNK).isEmpty());
		assertFalse(versions.advance(CHUNK, 11L));
		assertFalse(versions.drop(CHUNK));
		assertTrue(versions.chunks().isEmpty());
	}

	@Test
	void aNegativeBoundaryIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new ServerChunkVersions.Boundary(-1L, 0L));
		assertThrows(IllegalArgumentException.class, () -> new ServerChunkVersions.Boundary(0L, -1L));
	}

	@Test
	void aBoundaryAtTheStartOfTheWorldIsAccepted() {
		var boundary = new ServerChunkVersions.Boundary(0L, 0L);

		assertEquals(0L, boundary.completedTick(), "tick zero is a boundary, not a negative one");
		assertEquals(0L, boundary.version());
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		var versions = new ServerChunkVersions();
		assertThrows(NullPointerException.class, () -> versions.anchor(null, 0L, 0L));
		assertFalse(versions.advance(null, 1L));
		assertFalse(versions.unchanged(null, 1L));
		assertTrue(versions.boundary(null).isEmpty());
		assertFalse(versions.drop(null));
	}

	@Test
	void anAnchorAtTheFirstTickIsAccepted() {
		var versions = new ServerChunkVersions();

		assertTrue(versions.anchor(CHUNK, 0L, 0L), "an anchor at tick zero and version zero was refused");
		assertEquals(new ServerChunkVersions.Boundary(0L, 0L), versions.boundary(CHUNK).orElseThrow());
	}

}
