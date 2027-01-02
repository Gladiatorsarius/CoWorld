package gladiatorsarius.coworld.server.subserver;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bookkeeping behind a prepared chunk staying resident. The ticket itself is applied on the server thread, so what
 * is testable here is the part that decides whether a ticket is applied or given back: once, and only while the unit
 * that installed the chunk is still preparing it.
 *
 * <p>A hold left behind forces a chunk in a world another process is about to take over, and a hold given back twice
 * removes a ticket another unit's hold is relying on, which puts the chunk back on the unload path this exists to keep
 * it off.
 */
class PreparationHoldsTest {
	private static final Identifier OVERWORLD = Identifier.tryParse("minecraft:overworld");
	private static final Identifier NETHER = Identifier.tryParse("minecraft:the_nether");
	private static final ChunkPos CHUNK = new ChunkPos(-11, 7);
	private static final ChunkPos OTHER = new ChunkPos(-11, 8);

	@Test
	void aHoldIsTakenOnceAndGivenBackOnce() {
		var holds = new PreparationHolds();

		assertTrue(holds.hold(OVERWORLD, CHUNK), "the first install of a prepared chunk takes the hold");
		assertFalse(holds.hold(OVERWORLD, CHUNK),
			"a chunk installed again on the resend window must not take a second ticket");
		assertEquals(1, holds.size());

		assertTrue(holds.release(OVERWORLD, CHUNK), "the commit gives the unit's hold back");
		assertFalse(holds.release(OVERWORLD, CHUNK),
			"an abort after the commit must not remove a ticket nothing holds any more");
		assertEquals(0, holds.size());
	}

	@Test
	void theSamePositionInAnotherDimensionIsAnotherHold() {
		var holds = new PreparationHolds();

		assertTrue(holds.hold(OVERWORLD, CHUNK));
		assertTrue(holds.hold(NETHER, CHUNK), "a ticket is per dimension as well as per position");
		assertEquals(2, holds.size());

		assertTrue(holds.release(OVERWORLD, CHUNK));
		assertEquals(1, holds.size(), "releasing one dimension's chunk left the other's hold in place");
	}

	@Test
	void releasingOneChunkOfAUnitLeavesTheUnitsOtherHolds() {
		var holds = new PreparationHolds();
		holds.hold(OVERWORLD, CHUNK);
		holds.hold(OVERWORLD, OTHER);

		holds.release(OVERWORLD, CHUNK);

		assertEquals(1, holds.size());
		assertFalse(holds.release(OVERWORLD, CHUNK), "a chunk already given back is not given back again");
		assertTrue(holds.release(OVERWORLD, OTHER), "the unit's other chunk is still held");
	}

	@Test
	void clearingGivesEveryHoldBackAndLeavesNothing() {
		var holds = new PreparationHolds();
		holds.hold(OVERWORLD, CHUNK);
		holds.hold(OVERWORLD, OTHER);
		holds.hold(NETHER, CHUNK);

		List<PreparationHolds.Held> given = holds.clear();

		assertEquals(3, given.size(), "a stopping child has to give back every ticket it took: " + given);
		assertTrue(given.contains(new PreparationHolds.Held(OVERWORLD, CHUNK)));
		assertTrue(given.contains(new PreparationHolds.Held(NETHER, CHUNK)));
		assertEquals(0, holds.size(), "nothing is held after a clear, so the next process starts with no ticket");
		assertTrue(holds.clear().isEmpty(), "a second clear has nothing to give back");
	}

	@Test
	void aMissingDimensionOrPositionIsNotAHold() {
		var holds = new PreparationHolds();

		assertFalse(holds.hold(null, CHUNK));
		assertFalse(holds.hold(OVERWORLD, null));
		assertFalse(holds.release(null, CHUNK));
		assertFalse(holds.release(OVERWORLD, null));
		assertEquals(0, holds.size());
	}
}
