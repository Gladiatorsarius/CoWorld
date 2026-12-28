package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.RngCapture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SubServerChunkRandomsTest {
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

		randoms.adopt(CHUNK, state);

		assertEquals(state, randoms.capture(List.of(CHUNK)).get(CHUNK));
	}

	@Test
	void eachChunkKeepsItsOwnStream() {
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(CHUNK, state(41L, 7));
		randoms.adopt(OTHER, state(42L, 9));

		var captured = randoms.capture(List.of(CHUNK, OTHER));

		assertEquals(state(41L, 7), captured.get(CHUNK));
		assertEquals(state(42L, 9), captured.get(OTHER));
	}

	@Test
	void adoptingAChunkTwiceIsRefused() {
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(CHUNK, state(41L, 7));

		assertThrows(IllegalStateException.class, () -> randoms.adopt(CHUNK, state(42L, 9)));
	}

	@Test
	void capturingAChunkThatWasNeverAdoptedIsRefused() {
		var randoms = new SubServerChunkRandoms();

		assertThrows(IllegalStateException.class, () -> randoms.capture(List.of(CHUNK)));
	}

	@Test
	void aReleasedChunkIsNoLongerOwned() {
		var randoms = new SubServerChunkRandoms();
		randoms.adopt(CHUNK, state(41L, 7));

		assertEquals(state(41L, 7), randoms.release(CHUNK));
		assertThrows(IllegalStateException.class, () -> randoms.capture(List.of(CHUNK)));
		assertThrows(IllegalStateException.class, () -> randoms.release(CHUNK));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		var randoms = new SubServerChunkRandoms();
		assertThrows(NullPointerException.class, () -> randoms.adopt(null, state(41L, 7)));
		assertThrows(NullPointerException.class, () -> randoms.adopt(CHUNK, null));
		assertThrows(NullPointerException.class, () -> randoms.capture(null));
		assertThrows(NullPointerException.class, () -> randoms.release(null));
		assertNotNull(randoms.partitions());
	}

	@Test
	void aChunkHoldsAPartitionOnlyWhileItIsAdopted() {
		var randoms = new SubServerChunkRandoms();

		assertFalse(randoms.holds(CHUNK));
		assertFalse(randoms.holds(null));
		randoms.adopt(CHUNK, state(41L, 7));
		assertTrue(randoms.holds(CHUNK));
		randoms.release(CHUNK);
		assertFalse(randoms.holds(CHUNK));
	}
}
