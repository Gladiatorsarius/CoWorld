package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CachePinsTest {
	@TempDir Path root;

	@Test
	void duplicateCloseDoesNotReleaseAnotherHolder() {
		var pins = new CachePins();
		var first = pins.acquire(root);
		var second = pins.acquire(root);

		first.close();
		first.close();

		assertTrue(pins.isPinned(root));
		second.close();
		assertFalse(pins.isPinned(root));
	}

	@Test
	void aPinAnswersItsOwnOpenState() {
		var pins = new CachePins();
		var pin = pins.acquire(root);

		assertTrue(pin.isOpen(), "a fresh pin is open");
		pin.close();
		assertFalse(pin.isOpen(), "a closed pin reports itself closed");
	}

	@Test
	void separateWorldsHaveIndependentPins() {
		var pins = new CachePins();
		Path world = root.resolve("world-one");
		Path other = root.resolve("world-two");
		try (var pin = pins.acquire(world)) {
			assertTrue(pins.isPinned(world));
			assertFalse(pins.isPinned(other));
		}
	}
}
