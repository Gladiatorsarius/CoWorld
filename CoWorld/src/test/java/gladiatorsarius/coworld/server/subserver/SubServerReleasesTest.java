package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerReleasesTest {
	private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(new ChunkPos(1, 1)));
	private static final TransferUnit OTHER = new TransferUnit(WORLD, Set.of(new ChunkPos(2, 1)));

	@Test
	void aQueuedUnitIsDroppedOnlyWhenATailDrainsIt() {
		var releases = new SubServerReleases();
		var dropped = new ArrayList<TransferUnit>();

		// The reader queues; nothing is dropped on its thread, which is the whole point of the class.
		releases.release(UNIT);
		releases.release(OTHER);
		assertTrue(dropped.isEmpty(), "a release drops nothing until a tail takes it");

		assertEquals(2, releases.drain(dropped::add), "both units are taken");
		assertEquals(List.of(UNIT, OTHER), dropped, "in the order they were queued");
		assertEquals(0, releases.drain(dropped::add), "and a second drain has nothing left");
		assertEquals(2, dropped.size(), "so it drops nothing twice");
	}

	@Test
	void aUnitReleasedTwiceIsDroppedTwice() {
		var releases = new SubServerReleases();
		var dropped = new ArrayList<TransferUnit>();

		releases.release(UNIT);
		releases.release(UNIT);

		assertEquals(2, releases.drain(dropped::add), "the drop itself decides what a second release costs");
	}

	@Test
	void nothingIsQueuedWithoutAUnit() {
		var releases = new SubServerReleases();
		assertThrows(NullPointerException.class, () -> releases.release(null));
		assertThrows(NullPointerException.class, () -> releases.drain(null));
		assertEquals(0, releases.drain(unit -> { }), "and a queue that never saw a unit stays empty");
	}

	@Test
	void anEmptyQueueDropsNothingAtAll() {
		var releases = new SubServerReleases();

		assertEquals(0, releases.drain(unit -> {
			throw new AssertionError("an empty queue handed out " + unit);
		}));
	}

}
