package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerChunkBoundariesTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(1, 1));

	@Test
	void anAnchoredChunkReportsItsOwnTickVersionAndGeneration() {
		var versions = new ServerChunkVersions();
		versions.anchor(CHUNK, 42L, 7L);
		var boundaries = new ServerChunkBoundaries(() -> 99L, versions, chunk -> 3L);

		var boundary = boundaries.boundaryOf(CHUNK).orElseThrow();

		assertEquals(42L, boundary.completedTick());
		assertEquals(7L, boundary.version());
		assertEquals(3L, boundary.generation());
	}

	@Test
	void anUnanchoredChunkHasNoBoundary() {
		var boundaries = new ServerChunkBoundaries(() -> 99L, new ServerChunkVersions(), chunk -> 0L);

		assertTrue(boundaries.boundaryOf(CHUNK).isEmpty());
	}

	@Test
	void aNegativeGenerationIsNoBoundary() {
		var versions = new ServerChunkVersions();
		versions.anchor(CHUNK, 42L, 7L);
		var boundaries = new ServerChunkBoundaries(() -> 99L, versions, chunk -> -1L);

		assertTrue(boundaries.boundaryOf(CHUNK).isEmpty());
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new ServerChunkBoundaries(null, new ServerChunkVersions(),
			chunk -> 0L));
		assertThrows(NullPointerException.class, () -> new ServerChunkBoundaries(() -> 0L, null, chunk -> 0L));
		assertThrows(NullPointerException.class, () -> new ServerChunkBoundaries(() -> 0L, new ServerChunkVersions(),
			null));
		var boundaries = new ServerChunkBoundaries(() -> 0L, new ServerChunkVersions(), chunk -> 0L);
		assertThrows(NullPointerException.class, () -> boundaries.boundaryOf(null));
	}
}
