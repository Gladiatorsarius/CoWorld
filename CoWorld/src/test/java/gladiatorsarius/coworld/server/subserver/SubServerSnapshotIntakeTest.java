package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerSnapshotIntakeTest {
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final UUID OTHER_SESSION = new UUID(0L, 0xBB);
	private static final long ATTEMPT = 7L;
	private static final long GENERATION = 3L;
	private static final ChunkPos CHUNK = new ChunkPos(4, 5);
	private static final ChunkPos OTHER_CHUNK = new ChunkPos(6, 5);
	private static final long TICK = 100L;
	private static final long VERSION = 2L;

	private final SubServerOwnership ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
		@Override
		public void retain(TransferUnit unit) {
		}

		@Override
		public void release(TransferUnit unit) {
		}
	});
	private final SubServerOffers offers = new SubServerOffers();
	private final SubServerChunkVersions versions = new SubServerChunkVersions();
	/** The chunks the fake install path was asked to install, in the order it was asked. */
	private final List<ChunkPos> attempted = new ArrayList<>();
	/** The outcome the fake install path answers per chunk; anything else is installed. */
	private final Map<ChunkPos, SubServerSnapshotInstall.Outcome> outcomes = new HashMap<>();
	/** The chunks whose fake install leaves the chunk written and waiting for its light to publish. */
	private final Set<ChunkPos> pendingChunks = new java.util.HashSet<>();
	/** The completed ticks whose fake install could not read the chunk at all, so the snapshot is offered again. */
	private final Set<Long> deferringTicks = new java.util.HashSet<>();
	/** What the fake install does mid-attempt, per chunk, before it answers. */
	private final Map<ChunkPos, Runnable> duringInstall = new HashMap<>();

	private SubServerSnapshotInstall.Intake intake(int capacity) {
		return new SubServerSnapshotInstall.Intake(ownership, offers, versions, capacity);
	}

	private static Snapshot snapshot(UUID session, ChunkPos chunk, long tick, long version, long generation) {
		return new Snapshot(session, DIMENSION, chunk.x(), chunk.z(), tick, version, generation, new byte[] {1});
	}

	private static Snapshot snapshot(ChunkPos chunk) {
		return snapshot(SESSION, chunk, TICK, VERSION, GENERATION);
	}

	/**
	 * A view snapshot refused for room is a skip, not a refusal, and the difference is load-bearing: the client's
	 * forwarded-action test waits on the refusal line as the reason a unit never commits, so a view chunk turned away
	 * while the room is kept for the unit stopped that wait two seconds before the child answered ready for the same
	 * unit (run 53339990087). Nothing about the snapshot itself changes; what changes is that the line says which of
	 * the two happened.
	 */
	@Test
	void aViewSnapshotRefusedForRoomIsLoggedAsASkip() {
		// The one slot is the unit's own snapshot: makeRoomFor can only evict a snapshot no offer covers, so a queue
		// holding the unit leaves a view chunk nowhere to go but the skip.
		offer(CHUNK, OTHER_CHUNK);
		var intake = intake(1);
		assertTrue(intake.accept(snapshot(CHUNK)), "the unit's snapshot takes the one slot");

		CoWorldLog.configure("debug");
		try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
			assertFalse(intake.accept(snapshot(new ChunkPos(9, 9))),
				"a view snapshot does not fit and does not get the unit's room");

			var lines = capture.lines().stream().map(line -> line.message()).toList();
			assertTrue(lines.stream().anyMatch(line -> line.contains("[subserver] snapshot skipped chunk=9,9")),
				"a view snapshot turned away for room is logged as the skip it is: " + lines);
			assertFalse(lines.stream().anyMatch(line -> line.contains("[subserver] snapshot refused chunk=9,9")),
				"and never as a refusal, which is what a wait for a unit's commit stops on: " + lines);
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	/** Owns one unit at this generation, as a commit would. */
	private void own(ChunkPos... chunks) {
		ownership.session(SESSION);
		var unit = new TransferUnit(DIMENSION, Set.of(chunks));
		ownership.stopped(ATTEMPT, unit);
		ownership.committed(ATTEMPT, new HandoverPackets.OwnerRef(SESSION), GENERATION);
	}

	/** One offer for this child's session, as a handover's preparation would send it. */
	private void offer(ChunkPos... chunks) {
		ownership.session(SESSION);
		var generations = new HashMap<ChunkPos, Long>();
		for (ChunkPos chunk : chunks) generations.put(chunk, GENERATION);
		offers.offer(new HandoverPackets.Offer(ATTEMPT, new TransferUnit(DIMENSION, Set.of(chunks)),
			new HandoverPackets.OwnerRef(OTHER_SESSION), new HandoverPackets.OwnerRef(SESSION), generations), SESSION);
	}

	private SubServerSnapshotInstall.Intake.Installer installer() {
		return (snapshot, session) -> {
			var chunk = new ChunkPos(snapshot.x(), snapshot.z());
			attempted.add(chunk);
			var during = duringInstall.remove(chunk);
			if (during != null) during.run();
			if (deferringTicks.contains(snapshot.completedTick())) {
				return new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION,
					null);
			}
			if (pendingChunks.contains(chunk)) {
				return new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION,
					null, pendingState(snapshot, session));
			}
			var outcome = outcomes.getOrDefault(chunk, SubServerSnapshotInstall.Outcome.INSTALLED);
			if (outcome != SubServerSnapshotInstall.Outcome.INSTALLED) {
				return new SubServerSnapshotInstall.Result(outcome, null);
			}
			return new SubServerSnapshotInstall.Result(outcome, new SubServerSnapshotInstall.Anchor(chunk,
				snapshot.completedTick(), snapshot.version(), snapshot.generation(),
				new BlockPos(chunk.getMinBlockX(), 0, chunk.getMinBlockZ())));
		};
	}

	/** The state a deferred install carries; only the snapshot and the session are read before its verification. */
	private static SubServerSnapshotInstall.Pending pendingState(Snapshot snapshot, ChunkCatchUpSession session) {
		var chunk = new ChunkPos(snapshot.x(), snapshot.z());
		return new SubServerSnapshotInstall.Pending(snapshot, new byte[] {1}, new net.minecraft.nbt.CompoundTag(),
			List.of(), null, null, new ChunkCatchUp.Scope(UUID.randomUUID(), DIMENSION, chunk, GENERATION),
			new ChunkCatchUp.Boundary(snapshot.completedTick(), snapshot.version()), null, null, session, null,
			new BlockPos(chunk.getMinBlockX(), 0, chunk.getMinBlockZ()));
	}

	/** A verifier that answers one outcome for every pending install. */
	private static SubServerSnapshotInstall.Intake.Verifier verifier(SubServerSnapshotInstall.Outcome outcome) {
		return state -> {
			var pending = (SubServerSnapshotInstall.Pending) state;
			if (outcome == SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION) {
				return new SubServerSnapshotInstall.Result(outcome, null, pending);
			}
			if (outcome != SubServerSnapshotInstall.Outcome.INSTALLED) {
				return new SubServerSnapshotInstall.Result(outcome, null);
			}
			var snapshot = pending.snapshot();
			return new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.INSTALLED,
				new SubServerSnapshotInstall.Anchor(pending.position(), snapshot.completedTick(),
					snapshot.version(), snapshot.generation(), pending.selected()));
		};
	}

	@Test
	void aSnapshotForAnotherSessionNeverWaits() {
		own(CHUNK);
		var intake = intake(4);

		assertFalse(intake.accept(snapshot(OTHER_SESSION, CHUNK, TICK, VERSION, GENERATION)));
		assertEquals(0, intake.waiting());
	}

	@Test
	void aChildWithoutASessionHoldsNothing() {
		var intake = intake(4);

		assertFalse(intake.accept(snapshot(CHUNK)));
		assertEquals(0, intake.waiting());
	}

	@Test
	void aNullSnapshotIsRefused() {
		assertFalse(intake(4).accept(null));
	}

	@Test
	void anIntakeNeedsRoomForOneSnapshot() {
		assertThrows(IllegalArgumentException.class, () -> intake(0));
	}

	@Test
	void snapshotsInstallAtTheTailInArrivalOrder() {
		own(CHUNK, OTHER_CHUNK);
		var intake = intake(4);
		assertTrue(intake.accept(snapshot(OTHER_CHUNK)));
		assertTrue(intake.accept(snapshot(CHUNK)));

		var installed = intake.drainAtTickTail(installer());

		assertEquals(List.of(OTHER_CHUNK, CHUNK), attempted);
		assertEquals(2, installed.stream().filter(attempt -> attempt.installed() != null).count());
		assertEquals(0, intake.waiting());
	}

	@Test
	void anInstallLeavesTheBoundaryTheProducerStartsFrom() {
		own(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));

		var installed = intake.drainAtTickTail(installer());

		assertEquals(1, installed.stream().filter(attempt -> attempt.installed() != null).count());
		assertEquals(new SubServerChunkVersions.Boundary(TICK, VERSION), versions.boundary(DIMENSION, CHUNK).orElseThrow());
		assertEquals(VERSION, installed.getFirst().installed().anchor().version());
		assertEquals(GENERATION, installed.getFirst().installed().anchor().generation());
		assertTrue(installed.getFirst().refusal() == null);
	}

	@Test
	void aRepeatOfAWaitingSnapshotIsRefused() {
		own(CHUNK);
		var intake = intake(4);

		assertTrue(intake.accept(snapshot(CHUNK)));
		assertFalse(intake.accept(snapshot(CHUNK)));
		assertEquals(1, intake.waiting());
	}

	@Test
	void aSnapshotAlreadyInstalledIsRefused() {
		own(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		intake.drainAtTickTail(installer());

		assertFalse(intake.accept(snapshot(CHUNK)));
		assertEquals(0, intake.waiting());
	}

	@Test
	void aFullIntakeRefusesTheExtra() {
		own(CHUNK, OTHER_CHUNK);
		var intake = intake(1);

		assertTrue(intake.accept(snapshot(CHUNK)));
		assertFalse(intake.accept(snapshot(OTHER_CHUNK)));
		assertEquals(1, intake.waiting());
	}

	@Test
	void anUnownedChunkNeverReachesTheInstallPath() {
		ownership.session(SESSION);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));

		var installed = intake.drainAtTickTail(installer());

		assertTrue(installed.stream().allMatch(attempt -> attempt.installed() == null));
		assertTrue(attempted.isEmpty());
		assertTrue(versions.boundary(DIMENSION, CHUNK).isEmpty());
	}

	@Test
	void anOfferedChunkAtItsOfferedGenerationIsInstalled() {
		offer(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));

		var installed = intake.drainAtTickTail(installer());

		assertEquals(1, installed.stream().filter(attempt -> attempt.installed() != null).count());
		assertEquals(List.of(CHUNK), attempted);
	}

	@Test
	void anOfferedChunkAtAnotherGenerationIsRefused() {
		offer(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION + 1));

		var installed = intake.drainAtTickTail(installer());

		assertTrue(installed.stream().allMatch(attempt -> attempt.installed() == null));
		assertTrue(attempted.isEmpty());
	}

	@Test
	void aRefusedInstallDoesNotStopTheSnapshotBehindIt() {
		own(CHUNK, OTHER_CHUNK);
		outcomes.put(CHUNK, SubServerSnapshotInstall.Outcome.REFUSED_NOT_ONE_SLOT);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		intake.accept(snapshot(OTHER_CHUNK));

		var installed = intake.drainAtTickTail(installer());

		assertEquals(List.of(CHUNK, OTHER_CHUNK), attempted);
		assertEquals(1, installed.stream().filter(attempt -> attempt.installed() != null).count());
		assertTrue(versions.boundary(DIMENSION, CHUNK).isEmpty());
		assertEquals(new SubServerChunkVersions.Boundary(TICK, VERSION), versions.boundary(DIMENSION, OTHER_CHUNK).orElseThrow());
	}

	@Test
	void anInstallThatAnswersNothingInstallsNothing() {
		own(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));

		var installed = intake.drainAtTickTail((snapshot, session) -> null);

		assertTrue(installed.stream().allMatch(attempt -> attempt.installed() == null));
		assertTrue(versions.boundary(DIMENSION, CHUNK).isEmpty());
	}

	@Test
	void theInstallPathIsAskedForTheAttemptItIsPreparing() {
		own(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		var attempts = new ArrayList<UUID>();

		intake.drainAtTickTail((snapshot, session) -> {
			attempts.add(session.attempt());
			assertEquals(ChunkCatchUpSession.State.AWAITING_SNAPSHOT, session.state());
			return new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.INSTALLED,
				new SubServerSnapshotInstall.Anchor(CHUNK, TICK, VERSION, GENERATION, new BlockPos(64, 0, 80)));
		});

		assertEquals(1, attempts.size());
		assertFalse(attempts.getFirst().equals(SESSION), "a baseline id is not the session id");
	}

	@Test
	void drainingNothingAsksForNothing() {
		own(CHUNK);

		assertTrue(intake(4).drainAtTickTail(installer()).isEmpty());
	}

	@Test
	void theIntakeRefusesToDrainWithoutAnInstallPath() {
		assertThrows(NullPointerException.class, () -> intake(4).drainAtTickTail(null));
	}

	@Test
	void theIntakeRefusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class,
			() -> new SubServerSnapshotInstall.Intake(null, offers, versions, 4));
		assertThrows(NullPointerException.class,
			() -> new SubServerSnapshotInstall.Intake(ownership, offers, null, 4));
		assertThrows(NullPointerException.class,
			() -> SubServerSnapshotInstall.ownedOrOffered(null, offers));
		assertThrows(NullPointerException.class,
			() -> SubServerSnapshotInstall.ownedOrOffered(ownership, null));
	}

	@Test
	void ownershipAuthorizesOnlyTheGenerationItHolds() {
		own(CHUNK);
		var authority = SubServerSnapshotInstall.ownership(ownership);

		assertTrue(authority.authorizes(DIMENSION, CHUNK, GENERATION));
		assertFalse(authority.authorizes(DIMENSION, CHUNK, GENERATION + 1));
		assertFalse(authority.authorizes(DIMENSION, OTHER_CHUNK, GENERATION));
		assertFalse(authority.authorizes(Identifier.fromNamespaceAndPath("minecraft", "the_nether"), CHUNK,
			GENERATION));
	}

	@Test
	void aCommitOrAnOfferAuthorizesPreparation() {
		var authority = SubServerSnapshotInstall.ownedOrOffered(ownership, offers);
		ownership.session(SESSION);

		assertFalse(authority.authorizes(DIMENSION, CHUNK, GENERATION));
		offer(CHUNK);
		assertTrue(authority.authorizes(DIMENSION, CHUNK, GENERATION));
		assertFalse(authority.authorizes(DIMENSION, CHUNK, GENERATION + 1));

		var owned = new SubServerOwnership(new SubServerOwnership.Tickets() {
			@Override
			public void retain(TransferUnit unit) {
			}

			@Override
			public void release(TransferUnit unit) {
			}
		});
		owned.session(SESSION);
		owned.stopped(ATTEMPT, new TransferUnit(DIMENSION, Set.of(OTHER_CHUNK)));
		owned.committed(ATTEMPT, new HandoverPackets.OwnerRef(SESSION), GENERATION);
		var committed = SubServerSnapshotInstall.ownedOrOffered(owned, new SubServerOffers());

		assertTrue(committed.authorizes(DIMENSION, OTHER_CHUNK, GENERATION));
		assertFalse(committed.authorizes(DIMENSION, CHUNK, GENERATION));
	}

	@Test
	void aPendingInstallIsVerifiedAtALaterTailAndThenAnchors() {
		own(CHUNK);
		pendingChunks.add(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));

		var written = intake.drainAtTickTail(installer());

		assertEquals(1, intake.pendingCount(), "the chunk is written and waiting for its light");
		assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION, written.getFirst().refusal());
		assertTrue(versions.boundary(DIMENSION, CHUNK).isEmpty(), "nothing is anchored before the verification");

		var verified = intake.verifyAtTickTail(verifier(SubServerSnapshotInstall.Outcome.INSTALLED));

		assertEquals(0, intake.pendingCount());
		assertEquals(1, verified.stream().filter(attempt -> attempt.installed() != null).count());
		assertEquals(new SubServerChunkVersions.Boundary(TICK, VERSION), versions.boundary(DIMENSION, CHUNK).orElseThrow());
	}

	@Test
	void aPendingInstallNamesTheBoundaryItWroteAndNothingElse() {
		own(CHUNK);
		pendingChunks.add(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		intake.drainAtTickTail(installer());

		assertEquals(java.util.Optional.of(
				new gladiatorsarius.coworld.common.hash.SnapshotEntityRestore.Boundary(TICK, VERSION)),
			intake.writtenBoundary(DIMENSION, CHUNK),
			"a chunk that is written and not yet verified has no anchor, so the boundary its install wrote is the answer");
		assertTrue(intake.writtenBoundary(DIMENSION, OTHER_CHUNK).isEmpty(), "nothing is waiting there");
	}

	@Test
	void theInstallAnchorsPreferTheAnchorThenAPendingInstallAndAnswerOwnership() {
		own(CHUNK);
		own(OTHER_CHUNK);
		pendingChunks.add(OTHER_CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(OTHER_CHUNK));
		intake.drainAtTickTail(installer());
		versions.anchor(DIMENSION, CHUNK, TICK, VERSION);

		var anchors = SubServerSnapshotInstall.anchors(versions, intake, ownership, DIMENSION);
		var boundary = new gladiatorsarius.coworld.common.hash.SnapshotEntityRestore.Boundary(TICK, VERSION);

		assertEquals(java.util.Optional.of(boundary), anchors.installedAt(CHUNK), "the anchor is the answer");
		assertEquals(java.util.Optional.of(boundary), anchors.installedAt(OTHER_CHUNK),
			"a chunk with no anchor falls back to the boundary a pending install wrote");
		assertTrue(anchors.installedAt(new ChunkPos(9, 9)).isEmpty(), "neither an anchor nor a pending install");
		assertTrue(anchors.owns(CHUNK), "the ledger answers ownership");
		assertFalse(anchors.owns(new ChunkPos(9, 9)));
	}

	@Test
	void aPendingInstallThatFailsItsVerificationIsDropped() {
		own(CHUNK);
		pendingChunks.add(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		intake.drainAtTickTail(installer());

		var verified = intake.verifyAtTickTail(verifier(SubServerSnapshotInstall.Outcome.REFUSED_UNVERIFIED));

		assertEquals(0, intake.pendingCount());
		assertEquals(1, verified.stream().filter(attempt -> attempt.untrustworthy()).count());
		assertTrue(versions.boundary(DIMENSION, CHUNK).isEmpty(), "a chunk that failed its verification is not anchored");
	}

	@Test
	void aPendingInstallIsDroppedWhenTheChildReleasesItsChunk() {
		own(CHUNK);
		pendingChunks.add(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		intake.drainAtTickTail(installer());

		assertTrue(intake.dropPending(DIMENSION.toString(), CHUNK));

		assertEquals(0, intake.pendingCount());
		assertTrue(intake.verifyAtTickTail(verifier(SubServerSnapshotInstall.Outcome.INSTALLED)).isEmpty(),
			"a released chunk is not verified");
		assertFalse(intake.dropPending(DIMENSION.toString(), CHUNK));
	}

	@Test
	void aNewerSnapshotForTheSameChunkSupersedesItsPendingInstall() {
		own(CHUNK);
		pendingChunks.add(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		intake.drainAtTickTail(installer());

		assertTrue(intake.accept(snapshot(SESSION, CHUNK, TICK + 1, VERSION + 1, GENERATION)));

		assertEquals(0, intake.pendingCount(), "the older attempt is no longer the chunk's state");
		assertTrue(intake.verifyAtTickTail(verifier(SubServerSnapshotInstall.Outcome.INSTALLED)).isEmpty());
	}

	@Test
	void aPendingInstallIsDroppedWhenTheSessionChanges() {
		own(CHUNK);
		pendingChunks.add(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		intake.drainAtTickTail(installer());

		ownership.session(OTHER_SESSION);

		assertTrue(intake.verifyAtTickTail(verifier(SubServerSnapshotInstall.Outcome.INSTALLED)).isEmpty(),
			"another session's chunk is not this child's to verify");
		assertEquals(0, intake.pendingCount());
	}

	@Test
	void everyPendingInstallIsDroppedWhenTheSessionStops() {
		own(CHUNK, OTHER_CHUNK);
		pendingChunks.add(CHUNK);
		pendingChunks.add(OTHER_CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		intake.accept(snapshot(OTHER_CHUNK));
		intake.drainAtTickTail(installer());

		assertEquals(2, intake.dropAllPending());

		assertEquals(0, intake.pendingCount());
	}

	@Test
	void aPendingInstallIsDroppedWhenTheLightNeverPublishes() {
		own(CHUNK);
		pendingChunks.add(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		intake.drainAtTickTail(installer());
		var pendingVerdict = verifier(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION);

		// The engine has as many tails as it needs, but not forever: the last one drops the chunk.
		for (int tail = 0; tail < SubServerSnapshotInstall.Intake.MAX_VERIFY_ATTEMPTS; tail++) {
			assertTrue(intake.verifyAtTickTail(pendingVerdict).isEmpty(), "still pending at tail " + tail);
			assertEquals(1, intake.pendingCount());
		}

		var settled = intake.verifyAtTickTail(pendingVerdict);

		assertEquals(1, settled.stream().filter(attempt -> attempt.untrustworthy()).count());
		assertEquals(0, intake.pendingCount());
	}

	@Test
	void aParkedSnapshotDoesNotHoldAnIntakeSlot() {
		own(CHUNK, OTHER_CHUNK);
		var intake = intake(1);
		deferringTicks.add(TICK);
		assertTrue(intake.accept(snapshot(CHUNK)));

		assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION,
			intake.drainAtTickTail(installer()).getFirst().refusal());
		assertEquals(0, intake.waiting(), "a parked snapshot is out of the queue");

		// The one slot is free while a chunk waits to be readable again, so the unit the client is still sending gets in.
		assertTrue(intake.accept(snapshot(OTHER_CHUNK)),
			"a parked snapshot must not hold the slot the next arrival needs");
	}

	/**
	 * A refusal the real server can still answer is reported with the snapshot and the reason, so it can send that chunk
	 * again on demand instead of waiting out its own twenty-tick window - a window that cannot tell a refusal from an
	 * install and moves the destination's boundary when it guesses wrong.
	 */
	@Test
	void aRefusedArrivalIsReportedWithTheChunkAndTheReason() {
		own(CHUNK, OTHER_CHUNK);
		var refused = new ArrayList<String>();
		var intake = new SubServerSnapshotInstall.Intake(ownership, offers, versions, 1, rooms -> { },
			(snapshot, reason) -> refused.add(snapshot.x() + "," + snapshot.z() + " " + reason));
		assertTrue(intake.accept(snapshot(CHUNK)));

		assertFalse(intake.accept(snapshot(OTHER_CHUNK)));

		assertEquals(List.of(OTHER_CHUNK.x() + "," + OTHER_CHUNK.z() + " the intake is full"), refused,
			"the server is told which chunk it dropped and why, and nothing else is reported for it");
	}

	/**
	 * A refusal a fresh snapshot cannot answer is not reported: the real server would capture a chunk it must not send
	 * again, which is the loop this report exists to end.
	 */
	@Test
	void aSnapshotForAnotherSessionIsNotReported() {
		own(CHUNK);
		var refused = new ArrayList<String>();
		var intake = new SubServerSnapshotInstall.Intake(ownership, offers, versions, 4, rooms -> { },
			(snapshot, reason) -> refused.add(reason));

		assertFalse(intake.accept(snapshot(OTHER_SESSION, CHUNK, TICK, VERSION, GENERATION)));

		assertTrue(refused.isEmpty(), "another session's snapshot is a re-send that cannot help: " + refused);
	}

	@Test
	void aFullIntakeTellsTheCallerItsRoom() {
		own(CHUNK, OTHER_CHUNK);
		var rooms = new ArrayList<Integer>();
		var intake = new SubServerSnapshotInstall.Intake(ownership, offers, versions, 1, rooms::add);
		assertTrue(intake.accept(snapshot(CHUNK)));

		assertFalse(intake.accept(snapshot(OTHER_CHUNK)));

		assertEquals(List.of(1), rooms, "a refused arrival says the queue is full, at the moment it becomes full");
	}

	@Test
	void aDeferredSnapshotIsOfferedAgainAtTheNextTail() {
		own(CHUNK);
		var intake = intake(4);
		deferringTicks.add(TICK);
		intake.accept(snapshot(CHUNK));

		var deferred = intake.drainAtTickTail(installer());

		assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION, deferred.getFirst().refusal());
		assertEquals(0, intake.waiting(), "a deferred snapshot is parked, not queued: it must not hold a slot");

		deferringTicks.remove(TICK);
		var installed = intake.drainAtTickTail(installer());

		assertEquals(1, installed.stream().filter(attempt -> attempt.installed() != null).count());
		assertEquals(List.of(CHUNK, CHUNK), attempted);
		assertEquals(0, intake.waiting());
	}

	@Test
	void aDeferredSnapshotIsAbandonedAtTheDeferralBound() {
		own(CHUNK);
		var intake = intake(4);
		deferringTicks.add(TICK);
		intake.accept(snapshot(CHUNK));

		for (int tail = 0; tail < SubServerSnapshotInstall.Intake.MAX_VERIFY_ATTEMPTS; tail++) {
			var deferred = intake.drainAtTickTail(installer());
			assertEquals(1, deferred.size(), "the snapshot left the intake before its bound");
			assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION, deferred.getFirst().refusal());
		}

		var abandoned = intake.drainAtTickTail(installer());

		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_UNVERIFIED, abandoned.getFirst().refusal());
		assertEquals(0, intake.waiting(), "an abandoned snapshot is not offered again");
		assertEquals(SubServerSnapshotInstall.Intake.MAX_VERIFY_ATTEMPTS + 1, attempted.size());
	}

	@Test
	void aDeferralCountDoesNotSurviveTheChunkBeingDropped() {
		own(CHUNK);
		var intake = intake(4);
		deferringTicks.add(TICK);
		intake.accept(snapshot(CHUNK));
		intake.drainAtTickTail(installer());

		assertFalse(intake.dropPending(DIMENSION.toString(), CHUNK), "a deferred snapshot is not a pending install");

		for (int tail = 0; tail < SubServerSnapshotInstall.Intake.MAX_VERIFY_ATTEMPTS; tail++) {
			var deferred = intake.drainAtTickTail(installer());
			assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION, deferred.getFirst().refusal(),
				"the snapshot inherited the deferral count of the attempt that was dropped");
		}

		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_UNVERIFIED,
			intake.drainAtTickTail(installer()).getFirst().refusal());
	}

	@Test
	void aDeferralCountDoesNotSurviveARefusal() {
		own(CHUNK);
		var intake = intake(4);
		deferringTicks.add(TICK);
		intake.accept(snapshot(CHUNK));
		intake.drainAtTickTail(installer());

		deferringTicks.remove(TICK);
		outcomes.put(CHUNK, SubServerSnapshotInstall.Outcome.REFUSED_NOT_ONE_SLOT);
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_NOT_ONE_SLOT,
			intake.drainAtTickTail(installer()).getFirst().refusal());

		deferringTicks.add(TICK + 1);
		outcomes.remove(CHUNK);
		var fresh = snapshot(SESSION, CHUNK, TICK + 1, VERSION + 1, GENERATION);
		assertTrue(intake.accept(fresh));

		for (int tail = 0; tail < SubServerSnapshotInstall.Intake.MAX_VERIFY_ATTEMPTS; tail++) {
			assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION,
				intake.drainAtTickTail(installer()).getFirst().refusal(),
				"the refused attempt's deferral count was inherited");
		}
	}

	@Test
	void aNewerSnapshotDropsTheDeferredOlderOne() {
		own(CHUNK);
		var intake = intake(4);
		deferringTicks.add(TICK);
		assertTrue(intake.accept(snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION)));
		intake.drainAtTickTail(installer());

		deferringTicks.remove(TICK);
		assertTrue(intake.accept(snapshot(SESSION, CHUNK, TICK + 5, VERSION + 1, GENERATION)),
			"the newer snapshot was refused");

		var drained = intake.drainAtTickTail(installer());

		assertEquals(1, drained.size(), "the older deferred snapshot was installed after the newer one");
		assertEquals(TICK + 5, drained.getFirst().installed().anchor().completedTick());
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 5, VERSION + 1), versions.boundary(DIMENSION, CHUNK).orElseThrow());
		assertEquals(0, intake.waiting());
	}

	@Test
	void aSnapshotAlreadyTakenByADrainIsNotInstalledOverANewerOne() {
		own(CHUNK);
		var intake = intake(4);
		var older = snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION);
		var newer = snapshot(SESSION, CHUNK, TICK + 5, VERSION + 1, GENERATION);
		deferringTicks.add(TICK);
		// The newer snapshot arrives while the drain is installing the older one, so accept() finds the queue empty
		// and has nothing to drop: the guard that matters is the one at the install.
		duringInstall.put(CHUNK, () -> assertTrue(intake.accept(newer)));
		assertTrue(intake.accept(older));

		var first = intake.drainAtTickTail(installer());

		assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION, first.getFirst().refusal());
		assertEquals(1, intake.waiting(), "the deferred older snapshot is parked and the newer one is queued");

		var second = intake.drainAtTickTail(installer());

		assertEquals(1, second.stream().filter(attempt -> attempt.installed() != null).count());
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 5, VERSION + 1), versions.boundary(DIMENSION, CHUNK).orElseThrow());

		deferringTicks.remove(TICK);
		var third = intake.drainAtTickTail(installer());

		assertEquals(1, third.size(), "the older snapshot was installed over the newer one");
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_SUPERSEDED, third.getFirst().refusal());
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 5, VERSION + 1), versions.boundary(DIMENSION, CHUNK).orElseThrow(),
			"the chunk's boundary moved backwards");
		assertEquals(0, intake.waiting());
	}

	@Test
	void anOfferedSnapshotIsGuardedTheSameWay() {
		offer(CHUNK);
		var intake = intake(4);
		var older = snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION);
		var newer = snapshot(SESSION, CHUNK, TICK + 5, VERSION + 1, GENERATION);
		deferringTicks.add(TICK);
		duringInstall.put(CHUNK, () -> assertTrue(intake.accept(newer)));
		assertTrue(intake.accept(older));

		assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION,
			intake.drainAtTickTail(installer()).getFirst().refusal());
		assertEquals(1, intake.drainAtTickTail(installer()).stream()
			.filter(attempt -> attempt.installed() != null).count());

		deferringTicks.remove(TICK);
		var third = intake.drainAtTickTail(installer());

		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_SUPERSEDED, third.getFirst().refusal(),
			"an install made under an offer was not guarded");
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 5, VERSION + 1), versions.boundary(DIMENSION, CHUNK).orElseThrow());
		assertEquals(0, intake.waiting());
	}

	@Test
	void aDeferredSnapshotIsNotInstalledOverAPendingNewerOne() {
		own(CHUNK);
		var intake = intake(4);
		var older = snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION);
		var newer = snapshot(SESSION, CHUNK, TICK + 5, VERSION + 1, GENERATION);
		deferringTicks.add(TICK);
		pendingChunks.add(CHUNK);
		// The newer snapshot arrives while the older one is being installed, so it is not in the queue for accept() to
		// drop, and it is written and left pending rather than anchored.
		duringInstall.put(CHUNK, () -> assertTrue(intake.accept(newer)));
		assertTrue(intake.accept(older));

		assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION,
			intake.drainAtTickTail(installer()).getFirst().refusal());
		var second = intake.drainAtTickTail(installer());

		assertEquals(2, second.size(), "the parked snapshot and the newer one are both drained");
		assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION, second.get(0).refusal(),
			"the newer snapshot did not go pending");
		assertEquals(1, intake.pendingCount(), "the newer snapshot is not waiting for its light");
		assertTrue(versions.boundary(DIMENSION, CHUNK).isEmpty(), "a pending install is not anchored");

		deferringTicks.remove(TICK);
		var third = intake.drainAtTickTail(installer());

		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_SUPERSEDED, third.getFirst().refusal(),
			"the older snapshot was installed over the pending newer one");
		assertEquals(1, intake.pendingCount(), "the pending install was dropped for an older snapshot");
	}

	@Test
	void aSnapshotBehindTheProducedFrontierIsRefused() {
		own(CHUNK);
		var intake = intake(4);
		assertTrue(intake.accept(snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION)));
		assertEquals(1, intake.drainAtTickTail(installer()).stream()
			.filter(attempt -> attempt.installed() != null).count(), "the snapshot at the install tick was installed");
		// A cycle then produces five ticks past the install, which moves the boundary a stale check measures a
		// snapshot against without touching where the install put the chunk.
		assertTrue(versions.produced(DIMENSION, CHUNK, TICK + 5, VERSION + 1));

		assertTrue(intake.accept(snapshot(SESSION, CHUNK, TICK + 2, VERSION + 1, GENERATION)));
		var refused = intake.drainAtTickTail(installer());

		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_SUPERSEDED, refused.getFirst().refusal(),
			"a snapshot behind the produced frontier was installed");
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 5, VERSION + 1),
			versions.boundary(DIMENSION, CHUNK).orElseThrow(), "the produced boundary moved backwards");
		assertEquals(new SubServerChunkVersions.Boundary(TICK, VERSION),
			versions.installedAnchor(DIMENSION, CHUNK).orElseThrow(), "production moved the install anchor");
	}
}
