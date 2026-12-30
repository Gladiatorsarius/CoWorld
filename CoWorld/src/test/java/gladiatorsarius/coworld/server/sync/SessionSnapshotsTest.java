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

	/** Records what the stepper asks tracking to follow, so a test can see the boundary it started from. */
	private static final class Recording implements SessionSnapshots.Tracking {
		private final List<String> calls = new ArrayList<>();

		@Override
		public void track(UUID session, Identifier dimension, ChunkPos chunk, long completedTick, long version) {
			calls.add(session + "|" + dimension + "|" + chunk.x() + "," + chunk.z() + "|" + completedTick);
		}
	}

	private static SessionSnapshots stepper(List<SnapshotPackets.Snapshot> sent,
			SessionChunkSets.Sets sets) {
		return stepper(sent, sets, new Recording());
	}

	private static SessionSnapshots stepper(List<SnapshotPackets.Snapshot> sent,
			SessionChunkSets.Sets sets, SessionSnapshots.Tracking tracking) {
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(new ChunkSnapshotSender.Boundary(5L, 1L, 0L)),
			(chunk, boundary) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2}), new ServerCaptureBudget(), new Clock());
		return new SessionSnapshots(sender, (session, dimension, center) -> sets, tracking);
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
			(chunk, boundary) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}), new ServerCaptureBudget(), new Clock());
		var stepper = new SessionSnapshots(sender,
			(session, dimension, center) -> new SessionChunkSets.Sets(List.of(CENTER), List.of()), new Recording());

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
			(chunk, boundary) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}), new ServerCaptureBudget(), new Clock());
		var stepper = new SessionSnapshots(sender, (session, dimension, center) -> {
			centres.add(center);
			return new SessionChunkSets.Sets(List.of(), List.of());
		}, new Recording());

		stepper.tick(SESSION, new BackgroundSyncQueue.PlayerSample(1L, DIMENSION, 48.0, -16.5, false),
			(session, snapshot) -> { });

		assertEquals(new ChunkPos(3, -2), centres.get(0));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new SessionSnapshots(null,
			(session, dimension, center) -> new SessionChunkSets.Sets(List.of(), List.of()), new Recording()));
		assertThrows(NullPointerException.class, () -> new SessionSnapshots(
			new ChunkSnapshotSender(chunk -> Optional.empty(), (chunk, boundary) -> ChunkSnapshotSender.Captures.Captured.declined(false), new ServerCaptureBudget(), new Clock()), null,
			new Recording()));
		assertThrows(NullPointerException.class, () -> new SessionSnapshots(
			new ChunkSnapshotSender(chunk -> Optional.empty(), (chunk, boundary) -> ChunkSnapshotSender.Captures.Captured.declined(false), new ServerCaptureBudget(), new Clock()),
			(session, dimension, center) -> new SessionChunkSets.Sets(List.of(), List.of()), null));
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

	@Test
	void aSentChunkStartsBeingTrackedAtTheSnapshotBoundary() {
		var tracking = new Recording();
		var stepper = stepper(new ArrayList<>(), new SessionChunkSets.Sets(List.of(CENTER), List.of()), tracking);

		stepper.tick(SESSION, sample(1L), (session, snapshot) -> { });

		assertEquals(1, tracking.calls.size());
		assertEquals(SESSION + "|" + DIMENSION + "|0,0|5", tracking.calls.get(0));
	}

	@Test
	void aChunkThatWasNotSentIsNotTracked() {
		var tracking = new Recording();
		var sender = new ChunkSnapshotSender(chunk -> Optional.empty(), (chunk, boundary) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}), new ServerCaptureBudget(), new Clock());
		var stepper = new SessionSnapshots(sender,
			(session, dimension, center) -> new SessionChunkSets.Sets(List.of(CENTER), List.of()), tracking);

		stepper.tick(SESSION, sample(1L), (session, snapshot) -> { });

		assertTrue(tracking.calls.isEmpty());
	}

	@Test
	void aStepOfExactlyTheMaximumIsStillMovement() {
		var previous = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 0.0, false);
		var edge = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, SessionSnapshots.MAX_STEP, 0.0, false);

		assertFalse(SessionSnapshots.withDiscontinuity(previous, edge).discontinuous());
	}

	@Test
	void aStepJustOverTheMaximumIsDiscontinuous() {
		var previous = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 0.0, false);
		var over = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, SessionSnapshots.MAX_STEP + 0.001, 0.0, false);

		assertTrue(SessionSnapshots.withDiscontinuity(previous, over).discontinuous());
	}

	@Test
	void aBackwardJumpOverTheMaximumIsDiscontinuous() {
		var previous = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 20.0, 0.0, false);
		var jumped = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, -20.0, 0.0, false);

		assertTrue(SessionSnapshots.withDiscontinuity(previous, jumped).discontinuous());
	}

	@Test
	void aBackwardStepInZOverTheMaximumIsDiscontinuous() {
		var previous = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 20.0, false);
		var jumped = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, 0.0, -20.0, false);

		assertTrue(SessionSnapshots.withDiscontinuity(previous, jumped).discontinuous());
	}

	@Test
	void theStepperCountsTheSessionItTracks() {
		var stepper = stepper(new ArrayList<>(), new SessionChunkSets.Sets(List.of(CENTER), List.of()));

		stepper.tick(SESSION, sample(1L), (session, snapshot) -> { });

		assertEquals(1, stepper.sessionCount());
	}

	@Test
	void aZStepOfExactlyTheMaximumIsStillMovement() {
		var previous = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 0.0, false);
		var edge = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, 0.0, SessionSnapshots.MAX_STEP, false);
		var over = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, 0.0, SessionSnapshots.MAX_STEP + 0.001, false);

		assertFalse(SessionSnapshots.withDiscontinuity(previous, edge).discontinuous());
		assertTrue(SessionSnapshots.withDiscontinuity(previous, over).discontinuous());
	}

	/**
	 * The tick after a snapshot went out is the one that matters: the parts of that snapshot are still leaving, so the
	 * session must not be handed a second one, and the chunk it kept must still be first when the queue drains.
	 */
	@Test
	void aSessionStillSendingItsSnapshotIsNotOfferedAnother() {
		var sent = new ArrayList<SnapshotPackets.Snapshot>();
		var stepper = stepper(sent, new SessionChunkSets.Sets(List.of(CENTER, new ChunkPos(1, 0)), List.of()));
		var stillSending = new boolean[]{true};
		SessionSnapshots.Sends sends = new SessionSnapshots.Sends() {
			@Override
			public boolean ready(UUID session) {
				return !stillSending[0];
			}

			@Override
			public void send(UUID session, SnapshotPackets.Snapshot snapshot) {
				sent.add(snapshot);
			}
		};

		assertFalse(stepper.tick(SESSION, sample(1L), sends), "a set still in flight holds the next snapshot back");
		assertTrue(sent.isEmpty());

		stillSending[0] = false;
		assertTrue(stepper.tick(SESSION, sample(2L), sends));

		assertEquals(1, sent.size());
		assertEquals(CENTER.x(), sent.get(0).x(), "the held-back tick planned nothing, so the first chunk is still first");
	}

	/** A server tick that moves on with every read, so a session sending twice is not refused by the capture budget. */
	private static final class Clock implements ServerChunkBoundaries.Ticks {
		private long tick = 10L;

		@Override
		public long completedTick() {
			return tick++;
		}
	}
}
