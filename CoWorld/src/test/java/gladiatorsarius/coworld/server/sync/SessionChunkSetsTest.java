package gladiatorsarius.coworld.server.sync;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionChunkSetsTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID SESSION = new UUID(0L, 141L);
	private static final UUID OTHER = new UUID(0L, 142L);

	private static SessionChunkSets.Owners owning(ChunkPos... chunks) {
		var owned = new HashMap<ChunkPos, UUID>();
		for (ChunkPos chunk : chunks) owned.put(chunk, SESSION);
		return (dimension, position) -> Optional.ofNullable(owned.get(position));
	}

	@Test
	void theOwnershipSquareHoldsOnlyChunksThisSessionOwns() {
		var sets = SessionChunkSets.around(DIMENSION, new ChunkPos(0, 0), 1, 0, SESSION,
			owning(new ChunkPos(1, 0)));

		assertEquals(java.util.List.of(new ChunkPos(1, 0)), sets.ownership());
		assertFalse(sets.view().contains(new ChunkPos(1, 0)), "an owned chunk is not also a view chunk");
	}

	@Test
	void theSquaresAreCentredOnTheSessionsChunk() {
		var sets = SessionChunkSets.around(DIMENSION, new ChunkPos(5, -3), 0, 1, SESSION, owning());

		assertTrue(sets.view().contains(new ChunkPos(6, -2)), "one chunk east of the centre");
		assertTrue(sets.view().contains(new ChunkPos(4, -4)), "one chunk north west of the centre");
	}

	@Test
	void anotherSessionsChunkIsNotThisSessionsOwnership() {
		var sets = SessionChunkSets.around(DIMENSION, new ChunkPos(0, 0), 1, 0, SESSION,
			(dimension, position) -> Optional.of(OTHER));

		assertTrue(sets.ownership().isEmpty());
	}

	@Test
	void aUnitBeingPreparedIsItsOwnClassAheadOfBothSquares() {
		var offered = new ChunkPos(9, -9);
		var sets = SessionChunkSets.around(DIMENSION, new ChunkPos(0, 0), 1, 1, SESSION, owning(),
			(dimension, session) -> java.util.List.of(offered));

		assertEquals(java.util.List.of(offered), sets.preparing(),
			"the destination can prepare nothing until this snapshot arrives, so it comes first");
		assertFalse(sets.ownership().contains(offered), "and it is not repeated as an owned chunk");
		assertFalse(sets.view().contains(offered), "nor as a view chunk");
	}

	@Test
	void aUnitBeingPreparedIsListedOnceAndDoesNotDisplaceTheOwnedChunks() {
		var owned = new ChunkPos(1, 0);
		var offered = new ChunkPos(0, 1);
		var sets = SessionChunkSets.around(DIMENSION, new ChunkPos(0, 0), 1, 1, SESSION, owning(owned),
			(dimension, session) -> java.util.List.of(offered, offered));

		assertEquals(java.util.List.of(offered), sets.preparing(), "the unit once");
		assertEquals(java.util.List.of(owned), sets.ownership(), "the owned chunk keeps its class");
	}

	@Test
	void aSessionPreparingNothingHasNoFirstClass() {
		var sets = SessionChunkSets.around(DIMENSION, new ChunkPos(0, 0), 1, 1, SESSION, owning());

		assertTrue(sets.preparing().isEmpty());
	}

	@Test
	void aChunkInBothSquaresIsOfferedAsOwnership() {
		var sets = SessionChunkSets.around(DIMENSION, new ChunkPos(0, 0), 1, 1, SESSION,
			owning(new ChunkPos(1, 1)));

		assertTrue(sets.ownership().contains(new ChunkPos(1, 1)));
		assertFalse(sets.view().contains(new ChunkPos(1, 1)));
	}

	@Test
	void theViewSquareCoversEverythingInsideTheRadius() {
		var sets = SessionChunkSets.around(DIMENSION, new ChunkPos(0, 0), 0, 1, SESSION, owning());

		assertEquals(9, sets.view().size(), "a radius of one is a three by three square");
		assertTrue(sets.view().contains(new ChunkPos(-1, -1)));
		assertTrue(sets.view().contains(new ChunkPos(0, 0)));
	}

	@Test
	void noRadiusIsNoChunks() {
		var sets = SessionChunkSets.around(DIMENSION, new ChunkPos(5, 5), 0, 0, SESSION, owning());

		assertTrue(sets.ownership().isEmpty());
		assertTrue(sets.view().contains(new ChunkPos(5, 5)));
		assertEquals(1, sets.view().size());
	}

	@Test
	void theSquaresFollowTheCentre() {
		var sets = SessionChunkSets.around(DIMENSION, new ChunkPos(-10, 7), 0, 0, SESSION, owning());

		assertEquals(java.util.List.of(new ChunkPos(-10, 7)), sets.view());
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class,
			() -> SessionChunkSets.around(null, new ChunkPos(0, 0), 0, 0, SESSION, owning()));
		assertThrows(NullPointerException.class,
			() -> SessionChunkSets.around(DIMENSION, null, 0, 0, SESSION, owning()));
		assertThrows(NullPointerException.class,
			() -> SessionChunkSets.around(DIMENSION, new ChunkPos(0, 0), 0, 0, null, owning()));
		assertThrows(NullPointerException.class,
			() -> SessionChunkSets.around(DIMENSION, new ChunkPos(0, 0), 0, 0, SESSION, null));
		assertThrows(IllegalArgumentException.class,
			() -> SessionChunkSets.around(DIMENSION, new ChunkPos(0, 0), -1, 0, SESSION, owning()));
	}
}
