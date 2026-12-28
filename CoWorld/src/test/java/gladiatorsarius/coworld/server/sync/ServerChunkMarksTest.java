package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerChunkMarksTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(1, 1));

	@Test
	void anUnwatchedChunkRecordsNoMarks() {
		var marks = new ServerChunkMarks();

		marks.mark(CHUNK, ServerChunkMarks.Family.BLOCK);

		assertTrue(marks.marked(CHUNK).isEmpty());
		assertFalse(marks.takeChanged(CHUNK));
	}

	@Test
	void aWatchedChunkRecordsEachFamily() {
		var marks = new ServerChunkMarks();
		marks.watch(CHUNK);

		marks.mark(CHUNK, ServerChunkMarks.Family.BLOCK);
		marks.mark(CHUNK, ServerChunkMarks.Family.ENTITY);

		assertEquals(Set.of(ServerChunkMarks.Family.BLOCK, ServerChunkMarks.Family.ENTITY), marks.marked(CHUNK));
	}

	@Test
	void takingTheMarksClearsThem() {
		var marks = new ServerChunkMarks();
		marks.watch(CHUNK);
		marks.mark(CHUNK, ServerChunkMarks.Family.SCHEDULED_TICK);

		assertTrue(marks.takeChanged(CHUNK));
		assertFalse(marks.takeChanged(CHUNK));
		assertTrue(marks.marked(CHUNK).isEmpty());
	}

	@Test
	void unwatchingForgetsTheMarks() {
		var marks = new ServerChunkMarks();
		marks.watch(CHUNK);
		marks.mark(CHUNK, ServerChunkMarks.Family.BLOCK_ENTITY);

		assertTrue(marks.unwatch(CHUNK));

		assertFalse(marks.watching(CHUNK));
		assertFalse(marks.takeChanged(CHUNK));
		assertFalse(marks.unwatch(CHUNK));
	}

	@Test
	void watchingIsIdempotent() {
		var marks = new ServerChunkMarks();
		marks.watch(CHUNK);
		marks.mark(CHUNK, ServerChunkMarks.Family.BLOCK);

		marks.watch(CHUNK);

		assertEquals(1, marks.watchedCount());
		assertTrue(marks.takeChanged(CHUNK));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		var marks = new ServerChunkMarks();
		assertThrows(NullPointerException.class, () -> marks.mark(null, ServerChunkMarks.Family.BLOCK));
		assertThrows(NullPointerException.class, () -> marks.mark(CHUNK, null));
		assertThrows(NullPointerException.class, () -> marks.watch(null));
		assertThrows(NullPointerException.class, () -> marks.unwatch(null));
		assertThrows(NullPointerException.class, () -> marks.takeChanged(null));
		assertThrows(NullPointerException.class, () -> marks.marked(null));
		assertThrows(NullPointerException.class, () -> marks.watching(null));
	}

	@Test
	void anArrivalMarksTheChunkItReached() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		marks.watch(CHUNK);

		ServerChunkMarks.onEntityArrived(DIMENSION, java.util.UUID.randomUUID(), 16, 16);

		assertEquals(Set.of(ServerChunkMarks.Family.ENTITY), marks.marked(CHUNK));
		ServerChunkMarks.clear();
	}

	@Test
	void aRecordedDepartureIsMarkedWithTheArrivalAndOnlyOnce() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var entity = java.util.UUID.randomUUID();
		var left = new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(0, 0));
		marks.watch(left);
		marks.watch(CHUNK);
		ServerChunkMarks.recordDeparture(entity, 0, 0);

		ServerChunkMarks.onEntityArrived(DIMENSION, entity, 16, 16);
		assertEquals(Set.of(ServerChunkMarks.Family.ENTITY), marks.marked(left));
		assertEquals(Set.of(ServerChunkMarks.Family.ENTITY), marks.marked(CHUNK));

		marks.takeChanged(left);
		ServerChunkMarks.onEntityArrived(DIMENSION, entity, 48, 16);
		assertTrue(marks.marked(left).isEmpty(), "a used departure must not be replayed");
		ServerChunkMarks.clear();
	}

	@Test
	void aDepartureSectionMapsToItsOwnChunk() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var entity = java.util.UUID.randomUUID();
		var left = new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(2, 3));
		marks.watch(left);
		ServerChunkMarks.recordDeparture(entity, 2, 3);

		ServerChunkMarks.onEntityArrived(DIMENSION, entity, 16, 16);

		assertEquals(Set.of(ServerChunkMarks.Family.ENTITY), marks.marked(left));
		ServerChunkMarks.clear();
	}

	@Test
	void anArrivalWithoutAnEntityMarksOnlyTheChunkItReached() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		marks.watch(CHUNK);

		ServerChunkMarks.onEntityArrived(DIMENSION, null, 16, 16);

		assertEquals(Set.of(ServerChunkMarks.Family.ENTITY), marks.marked(CHUNK));
		ServerChunkMarks.clear();
	}

	@Test
	void aClearedDepartureIsForgotten() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var entity = java.util.UUID.randomUUID();
		var left = new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(0, 0));
		marks.watch(left);
		ServerChunkMarks.recordDeparture(entity, 0, 0);
		assertEquals(1, ServerChunkMarks.departures());

		ServerChunkMarks.clearDeparture(entity);
		ServerChunkMarks.onEntityArrived(DIMENSION, entity, 16, 16);

		assertEquals(0, ServerChunkMarks.departures());
		assertTrue(marks.marked(left).isEmpty(), "a cleared departure must not mark anything");
		ServerChunkMarks.clear();
	}

	@Test
	void clearingTheMarksForgetsEveryDeparture() {
		ServerChunkMarks.recordDeparture(java.util.UUID.randomUUID(), 0, 0);
		ServerChunkMarks.recordDeparture(java.util.UUID.randomUUID(), 1, 1);

		ServerChunkMarks.clear();

		assertEquals(0, ServerChunkMarks.departures());
	}

	@Test
	void clearingADepartureWithoutAnEntityIsIgnored() {
		ServerChunkMarks.clearDeparture(null);
		ServerChunkMarks.recordDeparture(null, 0, 0);
		assertEquals(0, ServerChunkMarks.departures());
	}
}
