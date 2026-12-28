package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionSnapshotsTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID SESSION = new UUID(0L, 151L);
	private static final ChunkPos CENTER = new ChunkPos(0, 0);

	private static BackgroundSyncQueue.PlayerSample sample(long tick) {
		return new BackgroundSyncQueue.PlayerSample(tick, DIMENSION, 0.0, 0.0, false);
	}

	private static SessionSnapshots stepper(List<SnapshotPackets.Snapshot> sent,
			SessionChunkSets.Sets sets) {
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(new ChunkSnapshotSender.Boundary(5L, 1L, 0L)),
			(chunk, boundary) -> Optional.of(new byte[]{1, 2}));
		return new SessionSnapshots(sender, (session, dimension, center) -> sets);
	}

	@Test
	void aReadyChunkIsSent() {
		var sent = new ArrayList<SnapshotPackets.Snapshot>();
		var stepper = stepper(sent, new SessionChunkSets.Sets(List.of(CENTER), List.of()));

		assertTrue(stepper.tick(SESSION, sample(1L), (session, snapshot) -> sent.add(snapshot)));

		assertEquals(1, sent.size());
		assertEquals(SESSION, sent.get(0).sessionId());
		assertEquals(CENTER.x(), sent.get(0).x());
	}

	@Test
	void oneSnapshotPerTickEvenWhenMoreArePending() {
		var sent = new ArrayList<SnapshotPackets.Snapshot>();
		var stepper = stepper(sent, new SessionChunkSets.Sets(List.of(CENTER, new ChunkPos(1, 0)), List.of()));

		stepper.tick(SESSION, sample(1L), (session, snapshot) -> sent.add(snapshot));

		assertEquals(1, sent.size());
	}

	@Test
	void aSessionWithNothingToSendSendsNothing() {
		var sent = new ArrayList<SnapshotPackets.Snapshot>();
		var stepper = stepper(sent, new SessionChunkSets.Sets(List.of(), List.of()));

		assertFalse(stepper.tick(SESSION, sample(1L), (session, snapshot) -> sent.add(snapshot)));

		assertTrue(sent.isEmpty());
	}

	@Test
	void aChunkWithNoBoundaryIsNotSent() {
		var sent = new ArrayList<SnapshotPackets.Snapshot>();
		var sender = new ChunkSnapshotSender(chunk -> Optional.empty(),
			(chunk, boundary) -> Optional.of(new byte[]{1}));
		var stepper = new SessionSnapshots(sender,
			(session, dimension, center) -> new SessionChunkSets.Sets(List.of(CENTER), List.of()));

		assertFalse(stepper.tick(SESSION, sample(1L), (session, snapshot) -> sent.add(snapshot)));

		assertTrue(sent.isEmpty());
	}

	@Test
	void retiringASessionForgetsItsSampleAndQueue() {
		var sent = new ArrayList<SnapshotPackets.Snapshot>();
		var stepper = stepper(sent, new SessionChunkSets.Sets(List.of(CENTER), List.of()));
		stepper.tick(SESSION, sample(1L), (session, snapshot) -> sent.add(snapshot));

		stepper.retire(SESSION);

		assertEquals(0, stepper.sessionCount());
		assertTrue(stepper.tick(SESSION, sample(2L), (session, snapshot) -> sent.add(snapshot)),
			"a tick after a retire plans the session again; the caller stops ticking a disconnected session");
	}

	@Test
	void theCentreComesFromThePlayerSample() {
		var centres = new ArrayList<ChunkPos>();
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(new ChunkSnapshotSender.Boundary(5L, 1L, 0L)),
			(chunk, boundary) -> Optional.of(new byte[]{1}));
		var stepper = new SessionSnapshots(sender, (session, dimension, center) -> {
			centres.add(center);
			return new SessionChunkSets.Sets(List.of(), List.of());
		});

		stepper.tick(SESSION, new BackgroundSyncQueue.PlayerSample(1L, DIMENSION, 48.0, -16.5, false),
			(session, snapshot) -> { });

		assertEquals(new ChunkPos(3, -2), centres.get(0));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new SessionSnapshots(null,
			(session, dimension, center) -> new SessionChunkSets.Sets(List.of(), List.of())));
		assertThrows(NullPointerException.class, () -> new SessionSnapshots(
			new ChunkSnapshotSender(chunk -> Optional.empty(), (chunk, boundary) -> Optional.empty()), null));
		var stepper = stepper(new ArrayList<>(), new SessionChunkSets.Sets(List.of(), List.of()));
		assertThrows(NullPointerException.class, () -> stepper.tick(null, sample(1L), (session, snapshot) -> { }));
		assertThrows(NullPointerException.class, () -> stepper.tick(SESSION, null, (session, snapshot) -> { }));
		assertThrows(NullPointerException.class, () -> stepper.tick(SESSION, sample(1L), null));
		assertThrows(NullPointerException.class, () -> stepper.retire(null));
	}

	@Test
	void aTeleportIsMarkedDiscontinuous() {
		var previous = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 0.0, false);
		var teleported = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, 5000.0, -3000.0, false);

		var derived = SessionSnapshots.withDiscontinuity(previous, teleported);

		assertTrue(derived.discontinuous());
		assertEquals(teleported.x(), derived.x());
		assertEquals(teleported.tick(), derived.tick());
	}

	@Test
	void aDimensionChangeIsMarkedDiscontinuous() {
		var previous = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 0.0, false);
		var other = new BackgroundSyncQueue.PlayerSample(11L, Identifier.fromNamespaceAndPath("minecraft", "the_nether"), 0.0, 0.0, false);

		assertTrue(SessionSnapshots.withDiscontinuity(previous, other).discontinuous());
	}

	@Test
	void ordinaryMovementStaysContinuous() {
		var previous = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 0.0, false);
		var walked = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, 0.3, -0.28, false);

		assertFalse(SessionSnapshots.withDiscontinuity(previous, walked).discontinuous());
	}

	@Test
	void theFirstSampleOfASessionIsNeverMarkedByThisStepper() {
		var first = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 5000.0, 5000.0, false);

		assertFalse(SessionSnapshots.withDiscontinuity(null, first).discontinuous());
	}

	@Test
	void anAlreadyMarkedSampleStaysMarked() {
		var previous = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 0.0, false);
		var marked = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, 0.1, 0.1, true);

		assertTrue(SessionSnapshots.withDiscontinuity(previous, marked).discontinuous());
	}
}
