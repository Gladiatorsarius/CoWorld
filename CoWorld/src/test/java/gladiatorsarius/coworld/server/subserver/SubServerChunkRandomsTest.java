package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.RngCapture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SubServerChunkRandomsTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Identifier NETHER = Identifier.fromNamespaceAndPath("minecraft", "the_nether");
	private static final ChunkPos CHUNK = new ChunkPos(2, -3);
	private static final ChunkPos OTHER = new ChunkPos(3, -3);

	private static RngCapture.PartitionState state(long seed, int positionState) {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", seed);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", positionState);
		return RngCapture.PartitionState.read(draws);
	}

	@Test
	void anAdoptedPartitionIsCapturedBackUnchanged() {
		var randoms = new SubServerChunkRandoms();
		var state = state(41L, 7);

		randoms.adopt(DIMENSION, CHUNK, state);

		assertEquals(state, randoms.capture(DIMENSION, List.of(CHUNK)).get(CHUNK));
	}

	@Test
	void eachChunkKeepsItsOwnStream() {
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(DIMENSION, CHUNK, state(41L, 7));
		randoms.adopt(DIMENSION, OTHER, state(42L, 9));

		var captured = randoms.capture(DIMENSION, List.of(CHUNK, OTHER));

		assertEquals(state(41L, 7), captured.get(CHUNK));
		assertEquals(state(42L, 9), captured.get(OTHER));
	}

	@Test
	void adoptingAChunkTwiceIsRefused() {
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(DIMENSION, CHUNK, state(41L, 7));

		assertThrows(IllegalStateException.class, () -> randoms.adopt(DIMENSION, CHUNK, state(42L, 9)));
	}

	@Test
	void capturingAChunkThatWasNeverAdoptedIsRefused() {
		var randoms = new SubServerChunkRandoms();

		assertThrows(IllegalStateException.class, () -> randoms.capture(DIMENSION, List.of(CHUNK)));
	}

	@Test
	void aReleasedChunkIsNoLongerOwned() {
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(DIMENSION, CHUNK, state(41L, 7));

		assertEquals(state(41L, 7), randoms.release(DIMENSION, CHUNK));
		assertThrows(IllegalStateException.class, () -> randoms.capture(DIMENSION, List.of(CHUNK)));
		assertThrows(IllegalStateException.class, () -> randoms.release(DIMENSION, CHUNK));
	}

	@Test
	void theSamePositionInTwoDimensionsIsTwoStreams() {
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(DIMENSION, CHUNK, state(41L, 7));
		randoms.adopt(NETHER, CHUNK, state(42L, 9));

		assertEquals(state(41L, 7), randoms.capture(DIMENSION, List.of(CHUNK)).get(CHUNK));
		assertEquals(state(42L, 9), randoms.capture(NETHER, List.of(CHUNK)).get(CHUNK));

		// Releasing the nether's chunk hands back the nether's stream and leaves the overworld's alone.
		assertEquals(state(42L, 9), randoms.release(NETHER, CHUNK));
		assertTrue(randoms.holds(DIMENSION, CHUNK), "the overworld chunk still owns its stream");
		assertFalse(randoms.holds(NETHER, CHUNK));
		assertEquals(state(41L, 7), randoms.capture(DIMENSION, List.of(CHUNK)).get(CHUNK),
			"a release in one dimension must not touch the other's stream");
	}

	@Test
	void heldChunksNamesEveryHeldPositionByDimension() {
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(DIMENSION, CHUNK, state(41L, 7));
		randoms.adopt(NETHER, OTHER, state(42L, 9));

		assertEquals(Map.of(DIMENSION, List.of(CHUNK), NETHER, List.of(OTHER)), randoms.heldChunks());
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		var randoms = new SubServerChunkRandoms();
		assertThrows(NullPointerException.class, () -> randoms.adopt(DIMENSION, null, state(41L, 7)));
		assertThrows(NullPointerException.class, () -> randoms.adopt(DIMENSION, CHUNK, null));
		assertThrows(NullPointerException.class, () -> randoms.capture(DIMENSION, null));
		assertThrows(NullPointerException.class, () -> randoms.release(DIMENSION, null));
		assertNotNull(randoms.partitions(DIMENSION));
	}

	@Test
	void aChunkHoldsAPartitionOnlyWhileItIsAdopted() {
		var randoms = new SubServerChunkRandoms();

		assertFalse(randoms.holds(DIMENSION, CHUNK));
		assertFalse(randoms.holds(DIMENSION, null));
		randoms.adopt(DIMENSION, CHUNK, state(41L, 7));
		assertTrue(randoms.holds(DIMENSION, CHUNK));
		randoms.release(DIMENSION, CHUNK);
		assertFalse(randoms.holds(DIMENSION, CHUNK));
	}
}
