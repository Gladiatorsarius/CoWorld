package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static gladiatorsarius.coworld.server.sync.ServerChunkTracking.Outcome;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerChunkTrackingTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final ChunkHashComparer.ChunkKey CHUNK =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(1, 1));
	private static final ChunkHashComparer.ChunkKey OTHER =
		new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(2, 1));
	private static final UUID SESSION = new UUID(0L, 161L);
	private static final UUID OTHER_SESSION = new UUID(0L, 162L);

	/** Captures whatever the test says the chunk currently holds. */
	private static final class World implements ServerChunkTracking.Captures {
		private final List<ChunkHashComparer.ChunkKey> captured = new ArrayList<>();
		private final java.util.Map<ChunkHashComparer.ChunkKey, byte[]> states = new java.util.HashMap<>();

		@Override
		public Optional<byte[]> capture(ChunkHashComparer.ChunkKey chunk, long completedTick) {
			captured.add(chunk);
			byte[] state = states.get(chunk);
			return state == null ? Optional.empty() : Optional.of(state);
		}
	}

	private static World world(byte[] state) {
		var world = new World();
		world.states.put(CHUNK, state);
		world.states.put(OTHER, state);
		return world;
	}

	@Test
	void aTrackedChunkThatChangedAdvancesItsVersion() {
		var world = world(new byte[]{1});
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, world, 8);
		assertTrue(tracking.track(CHUNK, SESSION, 10L));

		world.states.put(CHUNK, new byte[]{2});
		assertEquals(Outcome.CHANGED, tracking.tick(CHUNK, 11L));

		assertEquals(new ServerChunkVersions.Boundary(11L, 1L), versions.boundary(CHUNK).orElseThrow());
	}

	@Test
	void aTrackedChunkThatDidNotChangeKeepsItsVersion() {
		var world = world(new byte[]{1});
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, world, 8);
		tracking.track(CHUNK, SESSION, 10L);

		assertEquals(Outcome.UNCHANGED, tracking.tick(CHUNK, 11L));

		assertEquals(new ServerChunkVersions.Boundary(11L, 0L), versions.boundary(CHUNK).orElseThrow());
	}

	@Test
	void anUntrackedChunkIsNeverCaptured() {
		var world = world(new byte[]{1});
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), world, 8);

		assertEquals(Outcome.UNTRACKED, tracking.tick(CHUNK, 11L));

		assertTrue(world.captured.isEmpty(), "an untracked chunk costs nothing");
	}

	@Test
	void aChunkThatCannotBeCapturedDoesNotMoveItsBoundary() {
		var world = world(new byte[]{1});
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, world, 8);
		tracking.track(CHUNK, SESSION, 10L);
		world.states.remove(CHUNK);

		assertEquals(Outcome.UNCAPTURED, tracking.tick(CHUNK, 11L));

		assertEquals(new ServerChunkVersions.Boundary(10L, 0L), versions.boundary(CHUNK).orElseThrow());
	}

	@Test
	void aChunkThatCannotBeCapturedAtAllIsNotTracked() {
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), new World(), 8);

		assertFalse(tracking.track(CHUNK, SESSION, 10L));

		assertEquals(0, tracking.trackedCount());
	}

	@Test
	void theTrackedSetIsBounded() {
		var world = world(new byte[]{1});
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), world, 1);
		assertTrue(tracking.track(CHUNK, SESSION, 10L));

		assertFalse(tracking.track(OTHER, SESSION, 10L), "the set is full");

		assertEquals(1, tracking.trackedCount());
	}

	@Test
	void aChunkIsTrackedOnce() {
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), world(new byte[]{1}), 8);
		tracking.track(CHUNK, SESSION, 10L);

		assertFalse(tracking.track(CHUNK, SESSION, 10L));
		assertEquals(1, tracking.trackedCount());
	}

	@Test
	void releasingAChunkStopsItsCost() {
		var world = world(new byte[]{1});
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), world, 8);
		tracking.track(CHUNK, SESSION, 10L);

		assertTrue(tracking.release(CHUNK));

		world.captured.clear();
		assertEquals(Outcome.UNTRACKED, tracking.tick(CHUNK, 11L));
		assertTrue(world.captured.isEmpty());
		assertFalse(tracking.release(CHUNK));
	}

	@Test
	void endingASessionReleasesOnlyItsChunks() {
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), world(new byte[]{1}), 8);
		tracking.track(CHUNK, SESSION, 10L);
		tracking.track(OTHER, OTHER_SESSION, 10L);

		assertEquals(1, tracking.releaseSession(SESSION));

		assertEquals(java.util.Set.of(OTHER), tracking.tracked());
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new ServerChunkTracking(null, new World(), 8));
		assertThrows(NullPointerException.class, () -> new ServerChunkTracking(new ServerChunkVersions(), null, 8));
		assertThrows(IllegalArgumentException.class,
			() -> new ServerChunkTracking(new ServerChunkVersions(), new World(), 0));
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), new World(), 8);
		assertThrows(NullPointerException.class, () -> tracking.track(null, SESSION, 0L));
		assertThrows(NullPointerException.class, () -> tracking.track(CHUNK, null, 0L));
		assertThrows(NullPointerException.class, () -> tracking.tick(null, 0L));
		assertThrows(NullPointerException.class, () -> tracking.release(null));
		assertThrows(NullPointerException.class, () -> tracking.releaseSession(null));
	}
}
