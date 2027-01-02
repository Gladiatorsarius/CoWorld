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

	@Test
	void aScheduledTickFromAKnownContainerMarksItsChunk() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		Object container = new Object();
		ServerChunkMarks.registerTickSource(container, DIMENSION);
		marks.watch(CHUNK);

		ServerChunkMarks.onScheduledTick(container, new net.minecraft.core.BlockPos(16, 5, 16));

		assertEquals(Set.of(ServerChunkMarks.Family.SCHEDULED_TICK), marks.marked(CHUNK));
		ServerChunkMarks.clear();
	}

	@Test
	void aSecondTickSourceDoesNotForgetTheFirst() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		Object first = new Object();
		Object second = new Object();
		ServerChunkMarks.registerTickSource(first, DIMENSION);
		ServerChunkMarks.registerTickSource(second, DIMENSION);
		marks.watch(CHUNK);

		ServerChunkMarks.onScheduledTick(first, new net.minecraft.core.BlockPos(16, 5, 16));

		assertEquals(Set.of(ServerChunkMarks.Family.SCHEDULED_TICK), marks.marked(CHUNK),
			"registering a second tick source forgot the first");
		ServerChunkMarks.clear();
	}

	@Test
	void aScheduledTickFromAnUnknownContainerMarksNothing() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		marks.watch(CHUNK);

		ServerChunkMarks.onScheduledTick(new Object(), new net.minecraft.core.BlockPos(16, 5, 16));

		assertTrue(marks.marked(CHUNK).isEmpty());
		ServerChunkMarks.clear();
	}

	@Test
	void anUnregisteredContainerStopsMarking() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		Object container = new Object();
		ServerChunkMarks.registerTickSource(container, DIMENSION);
		marks.watch(CHUNK);

		ServerChunkMarks.unregisterTickSource(container);
		ServerChunkMarks.onScheduledTick(container, new net.minecraft.core.BlockPos(16, 5, 16));

		assertTrue(marks.marked(CHUNK).isEmpty());
		ServerChunkMarks.clear();
	}

	@Test
	void unregisteringOneContainerLeavesTheOtherRegistered() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		Object going = new Object();
		Object staying = new Object();
		ServerChunkMarks.registerTickSource(going, DIMENSION);
		ServerChunkMarks.registerTickSource(staying, DIMENSION);
		marks.watch(CHUNK);

		ServerChunkMarks.unregisterTickSource(going);
		ServerChunkMarks.onScheduledTick(going, new net.minecraft.core.BlockPos(16, 5, 16));
		assertTrue(marks.marked(CHUNK).isEmpty(), "the container that was unregistered must stop marking");

		ServerChunkMarks.onScheduledTick(staying, new net.minecraft.core.BlockPos(16, 5, 16));
		assertEquals(Set.of(ServerChunkMarks.Family.SCHEDULED_TICK), marks.marked(CHUNK),
			"unregistering one container must keep the other one's entry, at the index it was written to");
		ServerChunkMarks.clear();
	}

	@Test
	void aScheduledTickMarksNothingWhileNoChunkIsWatched() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		Object container = new Object();
		ServerChunkMarks.registerTickSource(container, DIMENSION);

		ServerChunkMarks.onScheduledTick(container, new net.minecraft.core.BlockPos(16, 5, 16));

		assertEquals(0, marks.watchedCount());
		ServerChunkMarks.clear();
	}

	@Test
	void watchingAnswersBothWays() {
		var marks = new ServerChunkMarks();

		assertFalse(marks.watching(CHUNK));
		marks.watch(CHUNK);
		assertTrue(marks.watching(CHUNK));
	}

	@Test
	void eachNativeEntryPointMarksItsFamily() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		marks.watch(CHUNK);

		ServerChunkMarks.onBlockStateChanged(DIMENSION, new net.minecraft.core.BlockPos(16, 5, 16));
		ServerChunkMarks.onBlockEntityChanged(DIMENSION, new net.minecraft.core.BlockPos(17, 9, 17));
		ServerChunkMarks.onEntityChanged(DIMENSION, 18, 18);

		assertEquals(Set.of(ServerChunkMarks.Family.BLOCK, ServerChunkMarks.Family.BLOCK_ENTITY,
			ServerChunkMarks.Family.ENTITY), marks.marked(CHUNK));
		ServerChunkMarks.clear();
	}

	@Test
	void aNativeEntryPointForAnotherDimensionMarksNothing() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		marks.watch(CHUNK);
		var other = net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "the_nether");

		ServerChunkMarks.onBlockStateChanged(other, new net.minecraft.core.BlockPos(16, 5, 16));
		ServerChunkMarks.onBlockEntityChanged(other, new net.minecraft.core.BlockPos(16, 5, 16));
		ServerChunkMarks.onEntityChanged(other, 16, 16);

		assertTrue(marks.marked(CHUNK).isEmpty());
		ServerChunkMarks.clear();
	}

	@Test
	void aNativeEntryPointDoesNothingWhileNothingIsWatched() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);

		ServerChunkMarks.onBlockStateChanged(DIMENSION, new net.minecraft.core.BlockPos(16, 5, 16));
		ServerChunkMarks.onBlockEntityChanged(DIMENSION, new net.minecraft.core.BlockPos(16, 5, 16));
		ServerChunkMarks.onEntityChanged(DIMENSION, 16, 16);
		ServerChunkMarks.onScheduledTick(new Object(), new net.minecraft.core.BlockPos(16, 5, 16));

		assertEquals(0, marks.watchedCount());
		ServerChunkMarks.clear();
	}

	@Test
	void watchedCountCountsChunksNotDimensions() {
		var marks = new ServerChunkMarks();
		marks.watch(CHUNK);
		marks.watch(new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(2, 1)));

		assertEquals(2, marks.watchedCount(), "two chunks in one dimension are two watched chunks");

		marks.unwatch(new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(2, 1)));

		assertEquals(1, marks.watchedCount(), "unwatching one chunk leaves the other counted");
	}

	@Test
	void aNativeEntryPointDoesNothingWhenNothingIsInstalled() {
		ServerChunkMarks.clear();

		ServerChunkMarks.onBlockStateChanged(DIMENSION, new net.minecraft.core.BlockPos(16, 5, 16));
		ServerChunkMarks.onBlockEntityChanged(DIMENSION, new net.minecraft.core.BlockPos(16, 5, 16));
		ServerChunkMarks.onEntityChanged(DIMENSION, 16, 16);
		ServerChunkMarks.onScheduledTick(new Object(), new net.minecraft.core.BlockPos(16, 5, 16));

		assertFalse(ServerChunkMarks.watchingInstalled());
	}

	@Test
	void aNativeEntryPointWithoutADimensionMarksNothing() {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		marks.watch(CHUNK);

		ServerChunkMarks.onBlockStateChanged(null, new net.minecraft.core.BlockPos(16, 5, 16));
		ServerChunkMarks.onEntityChanged(null, 16, 16);

		assertTrue(marks.marked(CHUNK).isEmpty());
		ServerChunkMarks.clear();
	}
}
