package gladiatorsarius.coworld.server.subserver;

import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerCycleDriverTest {
	private static SubServerCycleDriver empty() {
		return new SubServerCycleDriver(null, null, null, chunk -> OptionalLong.empty());
	}

	@Test
	void aDriverWithNothingTrackedEmitsNothing() {
		var driver = empty();

		assertTrue(driver.tail(100L, List.of()).isEmpty());
		assertEquals(0, driver.trackedCount());
		assertTrue(driver.frontiers().isEmpty());
	}

	@Test
	void retiringAChunkItDoesNotTrackChangesNothing() {
		var driver = empty();

		driver.retire(new ChunkPos(1, 1));

		assertEquals(0, driver.trackedCount());
	}

	@Test
	void theFrontiersAreReadOnly() {
		var driver = empty();

		assertThrows(UnsupportedOperationException.class,
			() -> driver.frontiers().put(null, null));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new SubServerCycleDriver(null, null, null, null));
		var driver = empty();
		assertThrows(NullPointerException.class, () -> driver.tail(100L, null));
		assertThrows(NullPointerException.class, () -> driver.retire(null));
		assertThrows(NullPointerException.class,
			() -> SubServerCycleDriver.forLevel(null, null, null, null, chunk -> OptionalLong.empty()));
	}
}
