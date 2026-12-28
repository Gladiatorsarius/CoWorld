package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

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

	private static ServerChunkMarks marks() {
		return new ServerChunkMarks();
	}

	@Test
	void aMarkedChunkAdvancesItsVersion() {
		var marks = marks();
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, marks, 8);
		assertTrue(tracking.track(CHUNK, SESSION, 10L));

		marks.mark(CHUNK, ServerChunkMarks.Family.BLOCK);
		assertEquals(Outcome.CHANGED, tracking.tick(CHUNK, 11L));

		assertEquals(new ServerChunkVersions.Boundary(11L, 1L), versions.boundary(CHUNK).orElseThrow());
	}

	@Test
	void aQuietChunkKeepsItsVersionWithoutAnyCapture() {
		var marks = marks();
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, marks, 8);
		tracking.track(CHUNK, SESSION, 10L);

		assertEquals(Outcome.UNCHANGED, tracking.tick(CHUNK, 11L));
		assertEquals(Outcome.UNCHANGED, tracking.tick(CHUNK, 12L));

		assertEquals(new ServerChunkVersions.Boundary(12L, 0L), versions.boundary(CHUNK).orElseThrow());
	}

	@Test
	void everyFamilyCountsAsAChange() {
		for (ServerChunkMarks.Family family : ServerChunkMarks.Family.values()) {
			var marks = marks();
			var versions = new ServerChunkVersions();
			var tracking = new ServerChunkTracking(versions, marks, 8);
			tracking.track(CHUNK, SESSION, 10L);

			marks.mark(CHUNK, family);

			assertEquals(Outcome.CHANGED, tracking.tick(CHUNK, 11L), family.name());
			assertEquals(1L, versions.boundary(CHUNK).orElseThrow().version(), family.name());
		}
	}

	@Test
	void aMarkIsConsumedOnce() {
		var marks = marks();
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), marks, 8);
		tracking.track(CHUNK, SESSION, 10L);
		marks.mark(CHUNK, ServerChunkMarks.Family.ENTITY);

		assertEquals(Outcome.CHANGED, tracking.tick(CHUNK, 11L));
		assertEquals(Outcome.UNCHANGED, tracking.tick(CHUNK, 12L));
	}

	@Test
	void anUntrackedChunkRecordsNothing() {
		var marks = marks();
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), marks, 8);
		marks.mark(CHUNK, ServerChunkMarks.Family.BLOCK);

		assertEquals(Outcome.UNTRACKED, tracking.tick(CHUNK, 11L));
		assertFalse(marks.watching(CHUNK));
	}

	@Test
	void theTrackedSetIsBounded() {
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), marks(), 1);
		assertTrue(tracking.track(CHUNK, SESSION, 10L));

		assertFalse(tracking.track(OTHER, SESSION, 10L));
		assertEquals(1, tracking.trackedCount());
	}

	@Test
	void aChunkIsTrackedOnce() {
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), marks(), 8);
		tracking.track(CHUNK, SESSION, 10L);

		assertFalse(tracking.track(CHUNK, SESSION, 10L));
		assertEquals(1, tracking.trackedCount());
	}

	@Test
	void releasingAChunkStopsWatchingIt() {
		var marks = marks();
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), marks, 8);
		tracking.track(CHUNK, SESSION, 10L);

		assertTrue(tracking.release(CHUNK));

		assertFalse(marks.watching(CHUNK));
		assertEquals(Outcome.UNTRACKED, tracking.tick(CHUNK, 11L));
		assertFalse(tracking.release(CHUNK));
	}

	@Test
	void theWholeTrackedSetIsTickedAtOnce() {
		var marks = marks();
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, marks, 8);
		tracking.track(CHUNK, SESSION, 10L);
		tracking.track(OTHER, OTHER_SESSION, 10L);
		marks.mark(CHUNK, ServerChunkMarks.Family.BLOCK);

		tracking.tickAll(11L);

		assertEquals(new ServerChunkVersions.Boundary(11L, 1L), versions.boundary(CHUNK).orElseThrow());
		assertEquals(new ServerChunkVersions.Boundary(11L, 0L), versions.boundary(OTHER).orElseThrow());
	}

	@Test
	void endingASessionReleasesOnlyItsChunks() {
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), marks(), 8);
		tracking.track(CHUNK, SESSION, 10L);
		tracking.track(OTHER, OTHER_SESSION, 10L);

		assertEquals(1, tracking.releaseSession(SESSION));

		assertEquals(java.util.Set.of(OTHER), tracking.tracked());
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new ServerChunkTracking(null, marks(), 8));
		assertThrows(NullPointerException.class, () -> new ServerChunkTracking(new ServerChunkVersions(), null, 8));
		assertThrows(IllegalArgumentException.class,
			() -> new ServerChunkTracking(new ServerChunkVersions(), marks(), 0));
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), marks(), 8);
		assertThrows(NullPointerException.class, () -> tracking.track(null, SESSION, 0L));
		assertThrows(NullPointerException.class, () -> tracking.track(CHUNK, null, 0L));
		assertThrows(NullPointerException.class, () -> tracking.tick(null, 0L));
		assertThrows(NullPointerException.class, () -> tracking.release(null));
		assertThrows(NullPointerException.class, () -> tracking.releaseSession(null));
	}

	@Test
	void aBoundaryFromBeforeAReleaseCannotMatchTheReanchoredOne() {
		var marks = marks();
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, marks, 8);
		tracking.track(CHUNK, SESSION, 100L);
		// The snapshot sent before the unload carried this boundary.
		var inFlight = versions.boundary(CHUNK).orElseThrow();
		tracking.release(CHUNK);
		tracking.track(CHUNK, SESSION, 900L);
		var reanchored = versions.boundary(CHUNK).orElseThrow();

		assertEquals(0L, inFlight.version());
		assertEquals(0L, reanchored.version());
		assertTrue(inFlight.completedTick() != reanchored.completedTick());
		assertFalse(inFlight.equals(reanchored));
	}

	@Test
	void releasingAChunkDropsItsVersion() {
		var marks = marks();
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, marks, 8);
		tracking.track(CHUNK, SESSION, 10L);
		marks.mark(CHUNK, ServerChunkMarks.Family.BLOCK);
		tracking.tick(CHUNK, 11L);
		assertEquals(1L, versions.boundary(CHUNK).orElseThrow().version());

		tracking.release(CHUNK);

		assertTrue(versions.boundary(CHUNK).isEmpty());
	}

	@Test
	void trackingAChunkAgainReanchorsItAtVersionZero() {
		var marks = marks();
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, marks, 8);
		tracking.track(CHUNK, SESSION, 10L);
		marks.mark(CHUNK, ServerChunkMarks.Family.BLOCK);
		tracking.tick(CHUNK, 11L);
		tracking.release(CHUNK);

		assertTrue(tracking.track(CHUNK, SESSION, 500L));

		assertEquals(new ServerChunkVersions.Boundary(500L, 0L), versions.boundary(CHUNK).orElseThrow());
		assertTrue(marks.watching(CHUNK));
	}

	@Test
	void endingASessionDropsItsVersionsToo() {
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, marks(), 8);
		tracking.track(CHUNK, SESSION, 10L);
		tracking.track(OTHER, OTHER_SESSION, 10L);

		tracking.releaseSession(SESSION);

		assertTrue(versions.boundary(CHUNK).isEmpty());
		assertTrue(versions.boundary(OTHER).isPresent());
	}
}
