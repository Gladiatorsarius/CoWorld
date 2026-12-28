package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The seed a partition is created from, drawn from a real {@link RandomSource}.
 *
 * <p>The fakes these tests used before drew small values like {@code 42}, which are inside the 48-bit range by
 * accident, so a full-width {@code nextLong()} slipped through every test and threw on a real server instead.
 */
class ServerChunkSeedsTest {
	private static final Identifier OVERWORLD = Identifier.parse("minecraft:overworld");

	@Test
	void everySeededPartitionIsALegacySeed() {
		var seeds = new ServerChunkSeeds(RandomSource.create(0x5EEDL));

		for (int index = 0; index < 4_096; index++) {
			var state = seeds.seedFor(new ChunkHashComparer.ChunkKey(OVERWORLD, new ChunkPos(index, -index)));
			assertEquals(RngCapture.State.LEGACY, state.draws().kind());
			assertTrue(state.draws().seed() >= 0 && state.draws().seed() <= ((1L << 48) - 1),
				"seed " + state.draws().seed() + " is outside the 48-bit range a legacy state keeps");
		}
	}

	@Test
	void aSeedsSourceIsRequired() {
		org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class, () -> new ServerChunkSeeds(null));
	}

	@Test
	void theSourceWouldLeaveThatRangeWithoutTheMask() {
		var source = RandomSource.create(0x5EEDL);
		int outside = 0;

		for (int draw = 0; draw < 64; draw++) {
			long value = source.nextLong();
			if (value < 0 || value > ((1L << 48) - 1)) outside++;
		}

		assertTrue(outside > 0, "the raw draw must leave the 48-bit range, or this test proves nothing");
	}

	@Test
	void eachChunkDrawsItsOwnSeed() {
		var seeds = new ServerChunkSeeds(RandomSource.create(7L));

		var first = seeds.seedFor(new ChunkHashComparer.ChunkKey(OVERWORLD, new ChunkPos(0, 0)));
		var second = seeds.seedFor(new ChunkHashComparer.ChunkKey(OVERWORLD, new ChunkPos(0, 1)));

		assertNotEquals(first.draws().seed(), second.draws().seed());
		assertNotEquals(first.positionState(), second.positionState());
	}
}
