package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkSnapshotSenderTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID SESSION = new UUID(0L, 121L);
	private static final ChunkPos OWNED = new ChunkPos(1, 1);
	private static final ChunkPos VIEWED = new ChunkPos(9, 9);
	private static final BackgroundSyncQueue.PlayerSample SAMPLE =
		new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 0.0, 0.0, false);

	/** A server tick that moves on with every read, so a test sending twice is not refused by the capture budget. */
	private static final class Clock implements ServerChunkBoundaries.Ticks {
		private long tick = 10L;

		@Override
		public long completedTick() {
			return tick++;
		}
	}

	/** A clock a test can push forward, for the windows measured in ticks. */
	private static final class SettableClock implements ServerChunkBoundaries.Ticks {
		private long tick = 10L;

		@Override
		public long completedTick() {
			return tick;
		}
	}

	/** Records the digests a declaration is answered from, and sends every capture. */
	private static final class RecordingHashes implements ChunkSnapshotSender.Hashes {
		private final java.util.List<gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey> asked =
			new java.util.ArrayList<>();
		private final java.util.List<byte[]> digests = new java.util.ArrayList<>();

		@Override
		public boolean reuse(UUID session, gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey chunk,
				byte[] canonical) {
			return false;
		}

		@Override
		public boolean reuseDigest(UUID session,
				gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey chunk, byte[] digest) {
			asked.add(chunk);
			digests.add(digest);
			return false;
		}
	}

	private static ChunkSnapshotSender.Boundary boundary(long generation) {
		return new ChunkSnapshotSender.Boundary(10L, 3L, generation);
	}

	private static ChunkSnapshotSender sender(ChunkSnapshotSender.Boundaries boundaries,
			ChunkSnapshotSender.Captures captures) {
		return new ChunkSnapshotSender(boundaries, captures, new ServerCaptureBudget(), new Clock());
	}

	private static ChunkSnapshotSender sender(ChunkSnapshotSender.Boundaries boundaries,
			ChunkSnapshotSender.Captures captures, ServerCaptureBudget budget) {
		return new ChunkSnapshotSender(boundaries, captures, budget, new Clock());
	}

	/**
	 * A chunk the session's catch-up relay carries is not offered again on the twenty-tick window. The relay feeds it to
	 * the destination tick by tick from the boundary its snapshot opened at, and a second snapshot would install at a
	 * newer boundary, move the destination's readiness past the relay's baseline and leave every later final marker
	 * refused as behind it.
	 */
	@Test
	void aChunkTheRelayCarriesIsNotOfferedAgainOnTheRetryInterval() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));
		sender.carriedByRelay((session, dimension, chunk) -> true);
		var offered = new ChunkPos(9, -9);
		int sends = 0;
		for (int attempt = 0; attempt < 40; attempt++) {
			var snapshot = sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of(), List.of(offered));
			if (snapshot.isPresent() && snapshot.get().x() == offered.x() && snapshot.get().z() == offered.z()) {
				sends++;
			}
		}

		assertEquals(1, sends, "the relay carries the chunk, so the chain sends it once and never on the timer");
	}

	/** The same forty reads with no relay carrying the chunk keep today's behaviour: it is offered again. */
	@Test
	void aChunkNoRelayCarriesIsStillOfferedAgainOnTheRetryInterval() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));
		var offered = new ChunkPos(9, -9);
		int sends = 0;
		for (int attempt = 0; attempt < 40; attempt++) {
			var snapshot = sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of(), List.of(offered));
			if (snapshot.isPresent() && snapshot.get().x() == offered.x() && snapshot.get().z() == offered.z()) {
				sends++;
			}
		}

		assertTrue(sends > 1, "a chunk nothing carries is still offered again after the window");
	}

	/**
	 * A refusal the destination reports sends that chunk again on demand, and two reports inside the spacing window
	 * clear one record between them, so a child that repeats itself costs one capture rather than one per report.
	 */
	@Test
	void aReportedRefusalSendsTheChunkAgainOnceInsideTheSpacingWindow() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));
		var offered = new ChunkPos(9, -9);
		sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of(), List.of(offered));

		assertTrue(sender.resendOnRefusal(SESSION, SAMPLE.dimension(), offered),
			"the chunk was sent to this session, so a refusal for it clears its delivery record");
		assertFalse(sender.resendOnRefusal(SESSION, SAMPLE.dimension(), offered),
			"a second report inside the spacing window is ignored, so a repeating child cannot drive a capture loop");

		var again = sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of(), List.of(offered));
		assertEquals(offered, new ChunkPos(again.orElseThrow().x(), again.orElseThrow().z()),
			"the cleared record puts the chunk back at the front of the plan");
	}

	/**
	 * A chunk the session's relay carries is fed to the destination tick by tick, so a refusal for it must not put the
	 * chunk back on the snapshot chain's timer: a second snapshot installs at a newer boundary than the relay knows
	 * about, the destination's readiness moves out from under it, and every later final marker is refused as behind it.
	 * The relay's own resend is what rebaselines that chunk.
	 */
	@Test
	void aReportedRefusalForACarriedChunkClearsNothing() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));
		var offered = new ChunkPos(9, -9);
		sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of(), List.of(offered));
		sender.carriedByRelay((session, dimension, chunk) -> chunk.equals(offered));

		assertFalse(sender.resendOnRefusal(SESSION, SAMPLE.dimension(), offered),
			"a carried chunk is not the chain's to send again, however the destination refused it");
		assertFalse(sender.resendOnRefusal(SESSION, SAMPLE.dimension(), offered),
			"and a second report inside the spacing window is still ignored");
	}

	/**
	 * One child's reports cannot spend the capture budget the other sessions are waiting on. The per-chunk spacing
	 * bounds one chunk; a child that refuses every chunk it is sent would otherwise clear every record it has and drive
	 * a capture for each of them in the same window.
	 */
	@Test
	void aSessionsRefusalDrivenCapturesAreCappedInOneWindow() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));
		var offered = new java.util.ArrayList<ChunkPos>();
		for (int i = 0; i < ChunkSnapshotSender.MAX_REFUSAL_RESENDS_PER_WINDOW + 3; i++) {
			offered.add(new ChunkPos(20 + i, -20));
		}
		sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of(), offered);

		int cleared = 0;
		for (var chunk : offered) {
			if (sender.resendOnRefusal(SESSION, SAMPLE.dimension(), chunk)) cleared++;
		}

		assertEquals(ChunkSnapshotSender.MAX_REFUSAL_RESENDS_PER_WINDOW, cleared,
			"one window's worth of reports is the cap, however many chunks the child refuses");
	}

	/**
	 * A retired session's window goes with it: a session id that comes back must start with nothing spent, or its first
	 * window would refuse reports the child is entitled to have acted on.
	 */
	@Test
	void retiringASessionDropsItsRefusalWindow() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));
		var offered = new java.util.ArrayList<ChunkPos>();
		for (int i = 0; i < ChunkSnapshotSender.MAX_REFUSAL_RESENDS_PER_WINDOW + 3; i++) {
			offered.add(new ChunkPos(30 + i, -30));
		}
		sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of(), offered);
		for (var chunk : offered) {
			sender.resendOnRefusal(SESSION, SAMPLE.dimension(), chunk);
		}

		sender.retire(SESSION);
		sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of(), offered);

		int cleared = 0;
		for (var chunk : offered) {
			if (sender.resendOnRefusal(SESSION, SAMPLE.dimension(), chunk)) cleared++;
		}

		assertEquals(ChunkSnapshotSender.MAX_REFUSAL_RESENDS_PER_WINDOW, cleared,
			"the retired session's spent window came back with the session id");
	}

	/** A report about a chunk this session was never sent has nothing to clear and is dropped. */
	@Test
	void aReportForAChunkThisSessionWasNeverSentIsIgnored() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));

		assertFalse(sender.resendOnRefusal(SESSION, SAMPLE.dimension(), new ChunkPos(4, 4)),
			"no delivery record means this server never sent the chunk, so a report about it decides nothing");
	}

	@Test
	void anOfferedChunkIsSentOnceThenLeftAloneUntilTheRetryInterval() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));
		var offered = new ChunkPos(9, -9);

		var first = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(offered));
		var sent = first.orElseThrow();
		assertEquals(offered, new ChunkPos(sent.x(), sent.z()), "the unit being prepared is the next snapshot");

		var second = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(offered));
		var next = second.orElseThrow();
		assertEquals(VIEWED, new ChunkPos(next.x(), next.z()),
			"the unit is prepended every tick but not re-sent inside the retry interval, so the view plan"
				+ " continues behind it");
	}

	@Test
	void anOfferedChunkIsOfferedAgainAfterTheRetryInterval() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));
		var offered = new ChunkPos(9, -9);
		int sends = 0;
		for (int attempt = 0; attempt < 40; attempt++) {
			var snapshot = sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of(), List.of(offered));
			if (snapshot.isPresent() && snapshot.get().x() == offered.x() && snapshot.get().z() == offered.z()) {
				sends++;
			}
		}

		assertTrue(sends > 1, "a snapshot the destination refused has to be offered again, and the tick clock"
			+ " advances one per read in this test, so forty reads pass the retry interval");
	}

	@Test
	void aConfirmedCaptureIsNotSentAndTheChunkIsStillDone() {
		var captured = new java.util.ArrayList<ChunkHashComparer.ChunkKey>();
		var asked = new java.util.ArrayList<ChunkHashComparer.ChunkKey>();
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> {
				captured.add(chunk);
				return ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3});
			}, new ServerCaptureBudget(), new Clock(), (session, chunk, canonical) -> {
				asked.add(chunk);
				return session.equals(SESSION) && chunk.position().equals(OWNED);
			});

		var confirmed = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of());
		var next = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of());

		assertTrue(confirmed.isEmpty(), "a confirmed capture is answered, not sent");
		assertEquals(new ChunkHashComparer.ChunkKey(DIMENSION, OWNED), asked.getFirst());
		assertEquals(1, captured.stream()
			.filter(key -> key.equals(new ChunkHashComparer.ChunkKey(DIMENSION, OWNED))).count(),
			"the confirmed chunk is captured once, and none is taken twice for a comparison");
		assertEquals(VIEWED, new ChunkPos(next.orElseThrow().x(), next.orElseThrow().z()),
			"the confirmed chunk is done, so the plan moves on");
	}

	@Test
	void anUnconfirmedCaptureIsSent() {
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}), new ServerCaptureBudget(), new Clock(),
			(session, chunk, canonical) -> false);

		var first = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of());

		assertEquals(OWNED, new ChunkPos(first.orElseThrow().x(), first.orElseThrow().z()));
	}

	@Test
	void theOwnershipChunkIsSentBeforeTheViewChunk() {
		var order = new java.util.ArrayList<ChunkHashComparer.ChunkKey>();
		var sender = sender(
			chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> {
				order.add(chunk);
				return ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3});
			});

		var first = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of());
		var second = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of());

		assertEquals(new ChunkHashComparer.ChunkKey(DIMENSION, OWNED),
			new ChunkHashComparer.ChunkKey(first.orElseThrow().dimension(),
				new ChunkPos(first.orElseThrow().x(), first.orElseThrow().z())));
		assertEquals(new ChunkHashComparer.ChunkKey(DIMENSION, VIEWED),
			new ChunkHashComparer.ChunkKey(second.orElseThrow().dimension(),
				new ChunkPos(second.orElseThrow().x(), second.orElseThrow().z())));
		assertEquals(2, order.size());
	}

	@Test
	void anEqualChunkSetInANewCollectionDoesNotReplanTheQueue() {
		var order = new java.util.ArrayList<ChunkPos>();
		var sender = sender(
			chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> {
				order.add(chunk.position());
				return ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3});
			});

		var first = sender.next(SESSION, null, SAMPLE, new java.util.ArrayList<>(List.of(OWNED)),
			new java.util.ArrayList<>(List.of(VIEWED)), Map.of());
		var second = sender.next(SESSION, null, SAMPLE, new java.util.ArrayList<>(List.of(OWNED)),
			new java.util.ArrayList<>(List.of(VIEWED)), Map.of());

		assertEquals(OWNED, new ChunkPos(first.orElseThrow().x(), first.orElseThrow().z()));
		assertEquals(VIEWED, new ChunkPos(second.orElseThrow().x(), second.orElseThrow().z()),
			"the same chunks in a new collection are not a reason to send the first chunk again");
		assertEquals(List.of(OWNED, VIEWED), order, "each chunk is captured once");
	}

	@Test
	void thePacketCarriesTheBoundaryTheRealServerStates() {
		var sender = sender(chunk -> Optional.of(boundary(4L)), (chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{7, 8}));

		var snapshot = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).orElseThrow();

		assertEquals(SESSION, snapshot.sessionId());
		assertEquals(DIMENSION, snapshot.dimension());
		assertEquals(OWNED.x(), snapshot.x());
		assertEquals(OWNED.z(), snapshot.z());
		assertEquals(10L, snapshot.completedTick());
		assertEquals(3L, snapshot.version());
		assertEquals(4L, snapshot.generation());
		assertEquals(2, snapshot.canonical().length);
	}

	@Test
	void aChunkWhoseBoundaryCannotBeStatedIsNotSent() {
		var sender = sender(chunk -> Optional.empty(), (chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).isEmpty());
	}

	@Test
	void aChunkThatCannotBeCapturedIsNotSent() {
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> ChunkSnapshotSender.Captures.Captured.declined(false));

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).isEmpty());
	}

	@Test
	void aRefusedChunkDoesNotBlockTheNextOne() {
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> chunk.position().equals(OWNED) ? ChunkSnapshotSender.Captures.Captured.declined(false)
				: ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of()).isEmpty());
		var next = sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), Map.of());

		assertEquals(VIEWED.x(), next.orElseThrow().x());
	}

	@Test
	void aSessionWithNothingPendingSendsNothing() {
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of()).isEmpty());
		assertEquals(1, sender.sessionCount());
	}

	@Test
	void retiringASessionDropsItsQueue() {
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));
		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of());

		sender.retire(SESSION);

		assertEquals(0, sender.sessionCount());
		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(), List.of(), Map.of()).isEmpty());
	}

	@Test
	void eachSessionIsPlannedSeparately() {
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));
		UUID other = new UUID(0L, 122L);

		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of());
		sender.next(other, null, SAMPLE, List.of(OWNED), List.of(), Map.of());

		assertEquals(2, sender.sessionCount());
	}

	@Test
	void aBackgroundChunkIsSentAfterOwnershipAndView() {
		var order = new java.util.ArrayList<ChunkPos>();
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> {
				order.add(chunk.position());
				return ChunkSnapshotSender.Captures.Captured.of(new byte[]{1});
			});
		Map<Identifier, List<ChunkPos>> background = new HashMap<>();
		background.put(DIMENSION, List.of(new ChunkPos(20, 20)));

		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), background);
		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), background);
		sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(VIEWED), background);

		assertEquals(List.of(OWNED, VIEWED, new ChunkPos(20, 20)), order);
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> new ChunkSnapshotSender(chunk -> Optional.empty(),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.declined(false), null, new Clock()));
		assertThrows(NullPointerException.class, () -> new ChunkSnapshotSender(chunk -> Optional.empty(),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.declined(false), new ServerCaptureBudget(), null));
		assertThrows(NullPointerException.class, () -> new ChunkSnapshotSender(null,
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}), new ServerCaptureBudget(), new Clock()));
		assertThrows(NullPointerException.class, () -> new ChunkSnapshotSender(chunk -> Optional.empty(), null, new ServerCaptureBudget(), new Clock()));
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));
		assertThrows(NullPointerException.class,
			() -> sender.next(null, null, SAMPLE, List.of(), List.of(), Map.of()));
		assertThrows(NullPointerException.class,
			() -> sender.next(SESSION, null, null, List.of(), List.of(), Map.of()));
		assertThrows(NullPointerException.class, () -> sender.retire(null));
	}

	@Test
	void aNegativeBoundaryIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> new ChunkSnapshotSender.Boundary(-1L, 0L, 0L));
		assertThrows(IllegalArgumentException.class, () -> new ChunkSnapshotSender.Boundary(0L, -1L, 0L));
		assertThrows(IllegalArgumentException.class, () -> new ChunkSnapshotSender.Boundary(0L, 0L, -1L));
	}

	@Test
	void aBoundaryAtTheStartOfTheWorldIsAccepted() {
		var boundary = new ChunkSnapshotSender.Boundary(0L, 0L, 0L);

		assertEquals(0L, boundary.completedTick(), "tick zero is a boundary, not a negative one");
		assertEquals(0L, boundary.version());
		assertEquals(0L, boundary.generation());
	}

	@Test
	void aCaptureTheBudgetRefusesKeepsItsTurn() {
		var budget = new ServerCaptureBudget();
		var order = new java.util.ArrayList<ChunkHashComparer.ChunkKey>();
		var tick = new long[]{10L};
		var sender = sender(chunk -> Optional.of(new ChunkSnapshotSender.Boundary(tick[0], 3L, 0L)),
			(chunk, at) -> {
				order.add(chunk);
				return ChunkSnapshotSender.Captures.Captured.of(new byte[]{1});
			}, budget);
		assertTrue(budget.tryTake(tick[0], new UUID(0L, 122L)), "the tick's capture was not available");

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED, VIEWED), List.of(), Map.of()).isEmpty());
		assertTrue(order.isEmpty(), "a refused capture captured anyway");

		tick[0] = 11L;
		var deferred = sender.next(SESSION, null, SAMPLE, List.of(OWNED, VIEWED), List.of(), Map.of());

		assertEquals(OWNED, new ChunkPos(deferred.orElseThrow().x(), deferred.orElseThrow().z()));
		assertEquals(1, order.size());
	}

	@Test
	void aDeclineThatReadTheChunkKeepsTheTickSpent() {
		var budget = new ServerCaptureBudget();
		var tick = new long[]{10L};
		var sender = sender(chunk -> Optional.of(new ChunkSnapshotSender.Boundary(tick[0], 3L, 0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.declined(true), budget);

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).isEmpty());

		assertTrue(budget.spent(tick[0]),
			"a capture that read the chunk before the light refused it spent the tick's capture");
	}

	@Test
	void aDeclineBeforeReadingGivesTheTickBack() {
		var budget = new ServerCaptureBudget();
		var tick = new long[]{10L};
		var sender = sender(chunk -> Optional.of(new ChunkSnapshotSender.Boundary(tick[0], 3L, 0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.declined(false), budget);

		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).isEmpty());

		assertFalse(budget.spent(tick[0]), "a capture that read nothing did not spend the tick's capture");
	}

	@Test
	void aChunkTheSessionIsNotOfferedNeverTakesAUnitsTurn() {
		var offered = new ChunkPos(1, 1);
		var newer = new ChunkPos(9, 9);
		var sender = sender(chunk -> Optional.of(chunk.position().equals(newer)
			? new ChunkSnapshotSender.Boundary(11L, 4L, 0L) : boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));

		var first = sender.next(SESSION, null, SAMPLE, List.of(offered), List.of(newer), Map.of(), List.of(offered));

		assertEquals(offered, new ChunkPos(first.orElseThrow().x(), first.orElseThrow().z()),
			"a newer chunk the session is not being offered is not part of the attempt, so it does not take the"
				+ " offered unit's turn and the ring order stands");
	}

	@Test
	void anOlderUnitOfTheAttemptGivesItsTurnAndTakesTheNewerOnesPlace() {
		var older = new ChunkPos(1, 1);
		var newer = new ChunkPos(2, 2);
		var later = new ChunkPos(3, 3);
		var sender = sender(chunk -> Optional.of(chunk.position().equals(newer)
			? new ChunkSnapshotSender.Boundary(12L, 4L, 0L) : boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}));
		var attempt = List.of(older, newer);

		var first = sender.next(SESSION, null, SAMPLE, List.of(older, newer, later), List.of(), Map.of(), attempt);
		assertEquals(newer, new ChunkPos(first.orElseThrow().x(), first.orElseThrow().z()),
			"the newer unit of the attempt takes the turn from the older one");

		var second = sender.next(SESSION, null, SAMPLE, List.of(older, newer, later), List.of(), Map.of(), attempt);
		assertEquals(older, new ChunkPos(second.orElseThrow().x(), second.orElseThrow().z()),
			"the held unit takes the newer unit's place instead of the back of the plan, so its turn comes next");
	}

	@Test
	void retiringASessionReleasesItsBudgetPlace() {
		var budget = new ServerCaptureBudget();
		var sender = sender(chunk -> Optional.of(boundary(0L)), (chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}), budget);
		assertTrue(budget.tryTake(10L, new UUID(0L, 123L)), "another session already has this tick");
		assertTrue(sender.next(SESSION, null, SAMPLE, List.of(OWNED), List.of(), Map.of()).isEmpty());
		assertEquals(1, budget.waitingCount(), "the refused session is waiting for a tick");

		sender.retire(SESSION);

		assertEquals(0, budget.waitingCount(), "a retired session must not keep waiting for a capture");
		assertEquals(0, sender.sessionCount());
	}

	@Test
	void aMovedPlayerRestartsThePlanOnceTheDeliveryWindowHasPassed() {
		var first = new ChunkPos(2, 0);
		var second = new ChunkPos(3, 0);
		var third = new ChunkPos(4, 0);
		var view = List.of(first, second, third);
		var still = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 1.0, 1.0, false);
		var later = new BackgroundSyncQueue.PlayerSample(31L, DIMENSION, 1.0, 1.0, false);
		var nudged = new BackgroundSyncQueue.PlayerSample(32L, DIMENSION, 15.0, 1.0, false);
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		for (int call = 0; call < 3; call++) sender.next(SESSION, null, still, List.of(OWNED), view, Map.of());
		sender.next(SESSION, null, later, List.of(OWNED), view, Map.of());
		var afterMove = sender.next(SESSION, null, nudged, List.of(OWNED), view, Map.of());

		assertEquals(OWNED, new ChunkPos(afterMove.orElseThrow().x(), afterMove.orElseThrow().z()),
			"a player who moved inside one chunk did not restart the plan at the ownership chunk");
	}

	@Test
	void aDifferentViewSetAfterTheWindowRestartsThePlanAndTheSameSetDoesNot() {
		var first = new ChunkPos(2, 0);
		var second = new ChunkPos(3, 0);
		var third = new ChunkPos(4, 0);
		var other = new ChunkPos(5, 0);
		var view = List.of(first, second, third);
		var still = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 1.0, 1.0, false);
		var later = new BackgroundSyncQueue.PlayerSample(31L, DIMENSION, 1.0, 1.0, false);

		var sameSender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));
		for (int call = 0; call < 3; call++) sameSender.next(SESSION, null, still, List.of(OWNED), view, Map.of());
		var continued = sameSender.next(SESSION, null, later, List.of(OWNED), view, Map.of());
		assertEquals(third, new ChunkPos(continued.orElseThrow().x(), continued.orElseThrow().z()),
			"an unchanged view set restarted the plan");

		var changedSender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));
		for (int call = 0; call < 3; call++) changedSender.next(SESSION, null, still, List.of(OWNED), view, Map.of());
		var restarted = changedSender.next(SESSION, null, later, List.of(OWNED), List.of(first, second, other), Map.of());
		assertEquals(OWNED, new ChunkPos(restarted.orElseThrow().x(), restarted.orElseThrow().z()),
			"a different view set did not restart the plan");
	}

	@Test
	void aChunkBeingPreparedIsNotOfferedAgainInsideTheResendWindowAndIsAfterTheWindowIsCleared() {
		var prepared = new ChunkPos(9, -9);
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		var first = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(prepared));
		assertEquals(prepared, new ChunkPos(first.orElseThrow().x(), first.orElseThrow().z()),
			"the chunk being prepared was not offered first");
		var second = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(prepared));
		assertEquals(VIEWED, new ChunkPos(second.orElseThrow().x(), second.orElseThrow().z()),
			"a chunk still inside the resend window was offered again");
		sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of());
		var afterClearing = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(prepared));
		assertEquals(prepared, new ChunkPos(afterClearing.orElseThrow().x(), afterClearing.orElseThrow().z()),
			"the window was not cleared when nothing was being prepared");
	}

	@Test
	void aUnitWithANewerBoundaryTakesTheTurnOfAnOlderUnitOfTheSameAttempt() {
		var older = new ChunkPos(2, 2);
		var newer = new ChunkPos(3, 3);
		var sender = sender(chunk -> Optional.of(chunk.position().equals(newer)
			? new ChunkSnapshotSender.Boundary(11L, 3L, 0L)
			: new ChunkSnapshotSender.Boundary(10L, 3L, 0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		var sent = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(),
			List.of(older, newer));
		assertEquals(newer, new ChunkPos(sent.orElseThrow().x(), sent.orElseThrow().z()),
			"the older unit took the turn ahead of the newer one");
	}

	@Test
	void aChunkBeingPreparedIsOfferedAgainOnceTheResendWindowHasPassed() {
		var prepared = new ChunkPos(9, -9);
		var clock = new SettableClock();
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}), new ServerCaptureBudget(), clock);

		sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(prepared));
		clock.tick += ChunkSnapshotSender.RESEND_TICKS;
		var again = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(prepared));
		assertEquals(prepared, new ChunkPos(again.orElseThrow().x(), again.orElseThrow().z()),
			"a chunk was not offered again after the resend window");
	}

	@Test
	void theNewestBoundaryOfTheAttemptWinsByTickAndThenByVersion() {
		var chosen = new ChunkPos(2, 2);
		var olderTick = new ChunkPos(3, 3);
		var newerTickLowerVersion = new ChunkPos(4, 4);
		var newerTickHigherVersion = new ChunkPos(5, 5);
		var sameTickLowerVersion = new ChunkPos(6, 6);
		var boundaries = Map.of(
			chosen, new ChunkSnapshotSender.Boundary(10L, 3L, 0L),
			olderTick, new ChunkSnapshotSender.Boundary(9L, 9L, 0L),
			newerTickLowerVersion, new ChunkSnapshotSender.Boundary(11L, 2L, 0L),
			newerTickHigherVersion, new ChunkSnapshotSender.Boundary(11L, 5L, 0L),
			sameTickLowerVersion, new ChunkSnapshotSender.Boundary(10L, 2L, 0L));
		var sender = sender(chunk -> Optional.ofNullable(boundaries.get(chunk.position())),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		var sent = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(),
			List.of(chosen, olderTick, newerTickLowerVersion, newerTickHigherVersion, sameTickLowerVersion));
		assertEquals(newerTickHigherVersion, new ChunkPos(sent.orElseThrow().x(), sent.orElseThrow().z()),
			"the newest boundary of the attempt did not take the turn");
	}

	@Test
	void anOlderBoundaryNeverTakesTheTurnEvenWithAHigherVersion() {
		var chosen = new ChunkPos(2, 2);
		var older = new ChunkPos(3, 3);
		var boundaries = Map.of(
			chosen, new ChunkSnapshotSender.Boundary(10L, 3L, 0L),
			older, new ChunkSnapshotSender.Boundary(9L, 99L, 0L));
		var sender = sender(chunk -> Optional.ofNullable(boundaries.get(chunk.position())),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		var sent = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(chosen, older));
		assertEquals(chosen, new ChunkPos(sent.orElseThrow().x(), sent.orElseThrow().z()),
			"an older boundary took the turn from a newer tick");
	}

	@Test
	void theHigherVersionWinsAtTheSameTickEvenWhenItIsTheFirstCandidate() {
		var chosen = new ChunkPos(2, 2);
		var higher = new ChunkPos(3, 3);
		var lower = new ChunkPos(4, 4);
		var boundaries = Map.of(
			chosen, new ChunkSnapshotSender.Boundary(10L, 3L, 0L),
			higher, new ChunkSnapshotSender.Boundary(11L, 5L, 0L),
			lower, new ChunkSnapshotSender.Boundary(11L, 2L, 0L));
		var sender = sender(chunk -> Optional.ofNullable(boundaries.get(chunk.position())),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		var sent = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(),
			List.of(chosen, higher, lower));
		assertEquals(higher, new ChunkPos(sent.orElseThrow().x(), sent.orElseThrow().z()),
			"a lower version at the same tick took the turn from a higher one");
	}

	@Test
	void theFirstCandidateOfTwoWithTheSameTickAndVersionTakesTheTurn() {
		var chosen = new ChunkPos(2, 2);
		var first = new ChunkPos(3, 3);
		var second = new ChunkPos(4, 4);
		var boundaries = Map.of(
			chosen, new ChunkSnapshotSender.Boundary(10L, 3L, 0L),
			first, new ChunkSnapshotSender.Boundary(11L, 5L, 0L),
			second, new ChunkSnapshotSender.Boundary(11L, 5L, 0L));
		var sender = sender(chunk -> Optional.ofNullable(boundaries.get(chunk.position())),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		var sent = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(),
			List.of(chosen, first, second));
		assertEquals(first, new ChunkPos(sent.orElseThrow().x(), sent.orElseThrow().z()),
			"a later candidate with the same tick and version displaced the first one");
	}

	@Test
	void aCandidateWithAnOlderTickThanTheBestOneDoesNotDisplaceIt() {
		var chosen = new ChunkPos(2, 2);
		var best = new ChunkPos(3, 3);
		var olderTickHigherVersion = new ChunkPos(4, 4);
		var boundaries = Map.of(
			chosen, new ChunkSnapshotSender.Boundary(10L, 3L, 0L),
			best, new ChunkSnapshotSender.Boundary(11L, 5L, 0L),
			olderTickHigherVersion, new ChunkSnapshotSender.Boundary(10L, 9L, 0L));
		var sender = sender(chunk -> Optional.ofNullable(boundaries.get(chunk.position())),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		var sent = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(),
			List.of(chosen, best, olderTickHigherVersion));
		assertEquals(best, new ChunkPos(sent.orElseThrow().x(), sent.orElseThrow().z()),
			"a candidate with an older tick displaced a newer best");
	}

	@Test
	void aCandidateAtTheSameTickWithAHigherVersionTakesTheTurn() {
		var chosen = new ChunkPos(2, 2);
		var sameTickHigher = new ChunkPos(3, 3);
		var boundaries = Map.of(
			chosen, new ChunkSnapshotSender.Boundary(10L, 3L, 0L),
			sameTickHigher, new ChunkSnapshotSender.Boundary(10L, 9L, 0L));
		var sender = sender(chunk -> Optional.ofNullable(boundaries.get(chunk.position())),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		var sent = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(),
			List.of(chosen, sameTickHigher));
		assertEquals(sameTickHigher, new ChunkPos(sent.orElseThrow().x(), sent.orElseThrow().z()),
			"a candidate at the same tick with a higher version did not take the turn");
	}

	@Test
	void aCandidateAtTheSameTickWithTheSameVersionDoesNotTakeTheTurn() {
		var chosen = new ChunkPos(2, 2);
		var sameTickSameVersion = new ChunkPos(3, 3);
		var boundaries = Map.of(
			chosen, new ChunkSnapshotSender.Boundary(10L, 3L, 0L),
			sameTickSameVersion, new ChunkSnapshotSender.Boundary(10L, 3L, 0L));
		var sender = sender(chunk -> Optional.ofNullable(boundaries.get(chunk.position())),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		var sent = sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(),
			List.of(chosen, sameTickSameVersion));
		assertEquals(chosen, new ChunkPos(sent.orElseThrow().x(), sent.orElseThrow().z()),
			"a candidate with the same tick and version took the turn");
	}

	@Test
	void aStreamedChunksDigestAnswersADeclarationThatArrivesLater() {
		var streamed = new ChunkPos(9, -9);
		var hashes = new RecordingHashes();
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2, 3}),
			new ServerCaptureBudget(), new Clock(), hashes);

		sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(streamed));
		sender.settle(SESSION, DIMENSION, streamed);

		assertEquals(1, hashes.asked.size(), "the declaration was not answered from the remembered digest");
		assertEquals(streamed, hashes.asked.getFirst().position());
		assertArrayEquals(
			gladiatorsarius.coworld.common.hash.CanonicalChunkHasher.comparison(new byte[]{1, 2, 3}),
			hashes.digests.getFirst(), "the remembered digest was not the comparison digest of the capture");
	}

	@Test
	void aDeclarationForAChunkThisServerNeverStreamedAnswersNothing() {
		var hashes = new RecordingHashes();
		var sender = new ChunkSnapshotSender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}),
			new ServerCaptureBudget(), new Clock(), hashes);

		sender.settle(SESSION, DIMENSION, new ChunkPos(40, 40));

		assertTrue(hashes.asked.isEmpty(), "a chunk that was never streamed was answered from a remembered digest");
	}

	@Test
	void aCaptureDeclaresWhatItCarriesAndWhyItDeclined() {
		var captured = ChunkSnapshotSender.Captures.Captured.of(new byte[]{1, 2});
		assertTrue(captured.bytes().isPresent(), "a capture reported no bytes");
		assertArrayEquals(new byte[]{1, 2}, captured.bytes().orElseThrow());
		assertTrue(captured.declinedBecause().isEmpty(), "a capture that did not decline named a cause");

		var declined = ChunkSnapshotSender.Captures.Captured.declined(false, "not loaded");
		assertTrue(declined.bytes().isEmpty(), "a decline reported bytes");
		assertEquals("not loaded", declined.declinedBecause().orElseThrow());

		assertTrue(ChunkSnapshotSender.Captures.Captured.declined(true).declinedBecause().isEmpty(),
			"a decline with no recorded cause named one");
	}

	@Test
	void aCaptureWithCarriedMembersFallsBackToThePlainCaptureAndNoDigestAnswersWithoutOne() {
		var key = new gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey(DIMENSION, OWNED);
		var expected = ChunkSnapshotSender.Captures.Captured.of(new byte[]{7});
		ChunkSnapshotSender.Captures captures = (chunk, at) -> expected;

		assertEquals(expected, captures.capture(key, boundary(0L), java.util.Set.of(UUID.randomUUID())),
			"the capture that carries member identities did not fall back to the plain capture");
		assertFalse(ChunkSnapshotSender.Hashes.NEVER.reuseDigest(SESSION, key, new byte[]{1}),
			"the default digest answer confirmed a declaration it never saw");
	}

	@Test
	void aPlayerWhoMovedSinceTheLastTickReplansWhereAStillOneDoesNot() {
		var at10 = new BackgroundSyncQueue.PlayerSample(10L, DIMENSION, 1.0, 1.0, false);
		var at11Moved = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, 15.0, 1.0, false);
		var at11Still = new BackgroundSyncQueue.PlayerSample(11L, DIMENSION, 1.0, 1.0, false);
		var first = new ChunkPos(2, 0);
		var second = new ChunkPos(3, 0);
		var view = List.of(first, second);

		var moved = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));
		var still = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));
		for (var each : List.of(moved, still)) {
			each.next(SESSION, null, at10, List.of(OWNED), view, Map.of());
			each.next(SESSION, at10, at10, List.of(OWNED), view, Map.of());
		}
		var movedNext = moved.next(SESSION, at10, at11Moved, List.of(OWNED), view, Map.of());
		var stillNext = still.next(SESSION, at10, at11Still, List.of(OWNED), view, Map.of());

		assertTrue(movedNext.isPresent() && stillNext.isPresent(), "a plan with work left returned nothing");
		assertEquals(OWNED, new ChunkPos(movedNext.orElseThrow().x(), movedNext.orElseThrow().z()),
			"a player who moved did not replan from the ownership chunk");
		assertEquals(second, new ChunkPos(stillNext.orElseThrow().x(), stillNext.orElseThrow().z()),
			"a still player restarted the plan instead of carrying on");
	}

	@Test
	void aHeldBackUnitSaysWhichUnitTookItsTurn() {
		var chosen = new ChunkPos(2, 2);
		var newer = new ChunkPos(3, 3);
		var boundaries = Map.of(
			chosen, new ChunkSnapshotSender.Boundary(10L, 3L, 0L),
			newer, new ChunkSnapshotSender.Boundary(11L, 3L, 0L));
		var sender = sender(chunk -> Optional.ofNullable(boundaries.get(chunk.position())),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}));

		try (var capture = CapturedLog.attach("CoWorldServer")) {
			sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(chosen, newer));

			assertEquals("[sync] unit held back for a newer unit session=" + SESSION
				+ " chunk=2,2 tick=10 version=3 newer=3,3 newer_tick=11 newer_version=3",
				capture.lines().getFirst().message(), "the hold was not reported with the boundaries it compared");
		}
	}

	@Test
	void aUnitCarryingAnIdentityAnotherUnitCarriesSaysSo() {
		var first = new ChunkPos(2, 2);
		var second = new ChunkPos(3, 3);
		var shared = UUID.randomUUID();
		var sender = sender(chunk -> Optional.of(boundary(0L)),
			(chunk, at) -> ChunkSnapshotSender.Captures.Captured.of(new byte[]{1}, List.of(shared)));

		try (var capture = CapturedLog.attach("CoWorldServer")) {
			sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(first));
			sender.next(SESSION, null, SAMPLE, List.of(), List.of(VIEWED), Map.of(), List.of(second));

			assertEquals("[sync] unit carries an identity another unit carries session=" + SESSION
				+ " uuid=" + shared + " chunk=3,3 tick=10 version=3 other=2,2 other_tick=10 other_version=3",
				capture.lines().getFirst().message(), "a shared identity was not reported");
		}
	}
}
