package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerChunkRandomsTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final Identifier NETHER = Identifier.fromNamespaceAndPath("minecraft", "the_nether");
	private static final ChunkPos POSITION = new ChunkPos(1, 2);
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(OVERWORLD, POSITION);

	private static RngCapture.PartitionState state(long seed) {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", seed);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 5);
		return RngCapture.PartitionState.read(draws);
	}

	@Test
	void adoptingAChunkInstallsTheServersSeed() {
		var randoms = new ServerChunkRandoms(chunk -> state(11L));

		assertTrue(randoms.adopt(CHUNK));

		assertTrue(randoms.holds(CHUNK));
		assertEquals(state(11L), randoms.partitions(OVERWORLD).captureAll(List.of(POSITION)).get(POSITION));
	}

	@Test
	void aChunkIsAdoptedOnce() {
		var randoms = new ServerChunkRandoms(chunk -> state(11L));
		randoms.adopt(CHUNK);

		assertFalse(randoms.adopt(CHUNK));
		assertEquals(1, randoms.heldCount());
	}

	@Test
	void aReleasedChunkHoldsNothingAndCapturesNothing() {
		var randoms = new ServerChunkRandoms(chunk -> state(11L));
		randoms.adopt(CHUNK);

		assertTrue(randoms.release(CHUNK));

		assertFalse(randoms.holds(CHUNK));
		assertThrows(IllegalStateException.class,
			() -> randoms.partitions(OVERWORLD).captureAll(List.of(POSITION)));
		assertFalse(randoms.release(CHUNK));
	}

	@Test
	void endingASessionDropsOnlyItsDimension() {
		var randoms = new ServerChunkRandoms(chunk -> state(11L));
		randoms.adopt(CHUNK);
		randoms.adopt(new ChunkHashComparer.ChunkKey(NETHER, POSITION));

		assertEquals(1, randoms.releaseAll(OVERWORLD));

		assertFalse(randoms.holds(CHUNK));
		assertTrue(randoms.holds(new ChunkHashComparer.ChunkKey(NETHER, POSITION)));
		assertEquals(1, randoms.heldCount());
	}

	@Test
	void eachDimensionHasItsOwnPartitions() {
		var randoms = new ServerChunkRandoms(chunk -> state(11L));
		randoms.adopt(new ChunkHashComparer.ChunkKey(OVERWORLD, POSITION));

		assertThrows(IllegalStateException.class,
			() -> randoms.partitions(NETHER).captureAll(List.of(POSITION)));
	}

	@Test
	void aChunkThatWasNeverAdoptedIsNotTouched() {
		var randoms = new ServerChunkRandoms(chunk -> {
			throw new AssertionError("the seed must not be asked for a chunk that is not adopted");
		});

		assertFalse(randoms.holds(CHUNK));
		assertEquals(0, randoms.heldCount());
		assertFalse(randoms.release(CHUNK));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new ServerChunkRandoms(null));
		var randoms = new ServerChunkRandoms(chunk -> state(11L));
		assertThrows(NullPointerException.class, () -> randoms.adopt(null));
		assertThrows(NullPointerException.class, () -> randoms.partitions(null));
		assertThrows(NullPointerException.class, () -> randoms.release(null));
		assertThrows(NullPointerException.class, () -> randoms.releaseAll(null));
	}
}
