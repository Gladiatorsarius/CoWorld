package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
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
	private static final String DIMENSION_KEY = DIMENSION.toString();
	private static final String NETHER_KEY = "minecraft:the_nether";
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

	private SubServerSnapshotInstall.Intake intake(int capacity) {
		return new SubServerSnapshotInstall.Intake(ownership, offers, versions, capacity);
	}

	private static Snapshot snapshot(UUID session, ChunkPos chunk, long tick, long version, long generation) {
		return new Snapshot(session, DIMENSION, chunk.x(), chunk.z(), tick, version, generation, new byte[] {1});
	}

	private static Snapshot snapshot(ChunkPos chunk) {
		return snapshot(SESSION, chunk, TICK, VERSION, GENERATION);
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
			null, new ChunkCatchUp.Scope(UUID.randomUUID(), DIMENSION, chunk, GENERATION),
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
		assertEquals(new SubServerChunkVersions.Boundary(TICK, VERSION, GENERATION), versions.boundary(DIMENSION_KEY, CHUNK).orElseThrow());
		assertEquals(VERSION, installed.getFirst().installed().anchor().version());
		assertEquals(GENERATION, installed.getFirst().installed().anchor().generation());
		assertTrue(installed.getFirst().refusal() == null);
	}

	@Test
	void aDeferredInstallKeepsTheSnapshotForTheNextTail() {
		own(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		// The first tail could not read the capture that decides how the chunk installs, so the install wrote nothing.
		var installs = installer();
		var first = intake.drainAtTickTail((snapshot, session) -> new SubServerSnapshotInstall.Result(
			SubServerSnapshotInstall.Outcome.DEFERRED_PUBLICATION, null));

		assertEquals(SubServerSnapshotInstall.Outcome.DEFERRED_PUBLICATION, first.getFirst().refusal());
		assertFalse(first.getFirst().untrustworthy(), "a deferred install wrote nothing, so the chunk is not dropped");
		assertTrue(versions.boundary(DIMENSION_KEY, CHUNK).isEmpty());
		assertEquals(1, intake.waiting(), "the snapshot keeps its place for the next tail");

		// The next tail reads the capture, so the snapshot installs and the queue drains.
		var second = intake.drainAtTickTail(installs);

		assertEquals(List.of(CHUNK), attempted, "the deferred tail never reached the install path");
		assertEquals(1, second.stream().filter(attempt -> attempt.installed() != null).count());
		assertEquals(0, intake.waiting());
		assertEquals(new SubServerChunkVersions.Boundary(TICK, VERSION, GENERATION), versions.boundary(DIMENSION_KEY, CHUNK).orElseThrow());
	}

	@Test
	void aNewerQueuedSnapshotSupersedesAnOlderOne() {
		own(CHUNK);
		var intake = intake(4);
		var older = snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION);
		var newer = snapshot(SESSION, CHUNK, TICK + 5, VERSION + 3, GENERATION);

		assertTrue(intake.accept(older));
		assertTrue(intake.accept(newer));
		assertEquals(1, intake.waiting(), "the older snapshot is superseded, not kept beside the newer one");

		var installed = intake.drainAtTickTail(installer());

		assertEquals(1, installed.stream().filter(attempt -> attempt.installed() != null).count());
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 5, VERSION + 3, GENERATION), versions.boundary(DIMENSION_KEY, CHUNK).orElseThrow());
		assertEquals(1, attempted.size(), "the older snapshot never reaches the install path");
	}

	@Test
	void anOlderSnapshotIsRefusedOnceANewerBoundaryIsInstalled() {
		own(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(SESSION, CHUNK, TICK + 5, VERSION + 3, GENERATION));
		intake.drainAtTickTail(installer());
		var attemptsAfterTheNewer = attempted.size();

		// A snapshot that arrives after a newer boundary anchored: installing it would write stale state over the newer
		// state, and the boundary would refuse to move back.
		assertTrue(intake.accept(snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION)));
		var settled = intake.drainAtTickTail(installer());

		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_STALE, settled.getFirst().refusal());
		assertFalse(settled.getFirst().untrustworthy(), "nothing was written, so the chunk is not dropped");
		assertEquals(attemptsAfterTheNewer, attempted.size(), "the stale snapshot never reaches the install path");
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 5, VERSION + 3, GENERATION), versions.boundary(DIMENSION_KEY, CHUNK).orElseThrow());
	}

	@Test
	void aDeferralThatNeverClearsDropsTheSnapshotRatherThanTheChunk() {
		own(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		for (var tail = 0; tail < SubServerSnapshotInstall.Intake.MAX_DEFERRALS - 1; tail++) {
			var deferred = intake.drainAtTickTail((snapshot, session) -> new SubServerSnapshotInstall.Result(
				SubServerSnapshotInstall.Outcome.DEFERRED_PUBLICATION, null));
			assertEquals(SubServerSnapshotInstall.Outcome.DEFERRED_PUBLICATION, deferred.getFirst().refusal());
			assertFalse(deferred.getFirst().untrustworthy(), "a deferral is a wait, so the chunk is not dropped");
			assertEquals(1, intake.waiting(), "the snapshot is still queued for the next tail");
		}

		var dropped = intake.drainAtTickTail((snapshot, session) -> new SubServerSnapshotInstall.Result(
			SubServerSnapshotInstall.Outcome.DEFERRED_PUBLICATION, null));

		assertEquals(SubServerSnapshotInstall.Outcome.DEFERRED_DROPPED, dropped.getFirst().refusal());
		assertFalse(dropped.getFirst().untrustworthy(),
			"no tail ever wrote the chunk, so it is still this child's: the snapshot is lost, not the chunk");
		assertEquals(0, intake.waiting());
		assertTrue(versions.boundary(DIMENSION_KEY, CHUNK).isEmpty());
	}

	@Test
	void aRepeatOfADeferredSnapshotIsRefusedSoItsCountStands() {
		own(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));

		for (var tail = 0; tail < SubServerSnapshotInstall.Intake.MAX_DEFERRALS - 1; tail++) {
			var deferred = intake.drainAtTickTail((snapshot, session) -> {
				// A client resends on every tick, and the queue is empty while this drain runs. A resend that was
				// accepted would queue a copy whose deferral count starts at zero and then supersede the deferred one,
				// so the bound would never end: it is refused, and the count the deferred copy reached stands.
				assertFalse(intake.accept(snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION)));
				return new SubServerSnapshotInstall.Result(
					SubServerSnapshotInstall.Outcome.DEFERRED_PUBLICATION, null);
			});
			assertEquals(SubServerSnapshotInstall.Outcome.DEFERRED_PUBLICATION, deferred.getFirst().refusal());
			assertEquals(1, intake.waiting(), "the deferred snapshot keeps its place and its count");
		}

		var dropped = intake.drainAtTickTail((snapshot, session) -> new SubServerSnapshotInstall.Result(
			SubServerSnapshotInstall.Outcome.DEFERRED_PUBLICATION, null));

		assertEquals(SubServerSnapshotInstall.Outcome.DEFERRED_DROPPED, dropped.getFirst().refusal(),
			"the resends never restarted the count, so the bound still ends it");
		assertEquals(0, intake.waiting());
	}

	@Test
	void aDeferredSnapshotGivesWayToANewerOneQueuedBehindIt() {
		own(CHUNK);
		var intake = intake(4);
		var older = snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION);
		var newer = snapshot(SESSION, CHUNK, TICK + 5, VERSION + 3, GENERATION);
		intake.accept(older);

		// The older one defers, and while it does the link accepts a newer snapshot for the same chunk.
		var deferred = intake.drainAtTickTail((snapshot, session) -> {
			assertTrue(intake.accept(newer));
			return new SubServerSnapshotInstall.Result(
				SubServerSnapshotInstall.Outcome.DEFERRED_PUBLICATION, null);
		});

		assertEquals(SubServerSnapshotInstall.Outcome.DEFERRED_DROPPED, deferred.getFirst().refusal(),
			"the older snapshot is not tried again, because the newer one is the state that installs");
		assertFalse(deferred.getFirst().untrustworthy(), "nothing was written, so the chunk is not dropped");
		assertEquals(1, intake.waiting(), "the older snapshot gives way to the newer one rather than queueing beside it");

		var installed = intake.drainAtTickTail(installer());

		assertEquals(1, installed.stream().filter(attempt -> attempt.installed() != null).count());
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 5, VERSION + 3, GENERATION),
			versions.boundary(DIMENSION_KEY, CHUNK).orElseThrow());
	}

	@Test
	void aBoundaryInAnotherDimensionDoesNotRefuseThisOnesSnapshot() {
		own(CHUNK);
		var intake = intake(4);
		// The same position in another dimension, at a version this child's overworld chunk has not reached. A boundary
		// keyed by position alone would refuse the overworld snapshot stale on every resend, for a version that belongs
		// to the nether.
		versions.anchor(NETHER_KEY, CHUNK, TICK + 50, VERSION + 50, GENERATION);

		assertTrue(intake.accept(snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION)));
		var settled = intake.drainAtTickTail(installer());

		assertEquals(1, settled.stream().filter(attempt -> attempt.installed() != null).count(),
			"the nether's boundary says nothing about the overworld's chunk");
		assertEquals(new SubServerChunkVersions.Boundary(TICK, VERSION, GENERATION),
			versions.boundary(DIMENSION_KEY, CHUNK).orElseThrow());
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 50, VERSION + 50, GENERATION),
			versions.boundary(NETHER_KEY, CHUNK).orElseThrow(), "the other dimension keeps its own boundary");
	}

	@Test
	void aDeferredSnapshotIsDroppedWhenTheIntakeFilledUpBehindIt() {
		own(CHUNK, OTHER_CHUNK);
		var intake = intake(1);
		intake.accept(snapshot(CHUNK));

		var dropped = intake.drainAtTickTail((snapshot, session) -> {
			// The link fills the intake while this drain runs, so there is no room left for the snapshot it deferred.
			assertTrue(intake.accept(snapshot(SESSION, OTHER_CHUNK, TICK, VERSION, GENERATION)));
			return new SubServerSnapshotInstall.Result(
				SubServerSnapshotInstall.Outcome.DEFERRED_PUBLICATION, null);
		});

		assertEquals(SubServerSnapshotInstall.Outcome.DEFERRED_DROPPED, dropped.getFirst().refusal());
		assertFalse(dropped.getFirst().untrustworthy(),
			"the deferred chunk was never written, so a full intake costs the snapshot and not the chunk");
		assertEquals(1, intake.waiting(), "the snapshot that filled the intake is the one that is kept");
	}

	@Test
	void aVerifiedInstallThatWouldAnchorBehindTheBoundaryIsDropped() {
		own(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));
		intake.drainAtTickTail((snapshot, session) -> new SubServerSnapshotInstall.Result(
			SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION, null, pendingState(snapshot, session)));
		// While the light publishes, the chunk is anchored further ahead by another path.
		versions.anchor(DIMENSION_KEY, CHUNK, TICK + 10, VERSION + 10, GENERATION);

		var settled = intake.verifyAtTickTail(verifier(SubServerSnapshotInstall.Outcome.INSTALLED));

		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_UNVERIFIED, settled.getFirst().refusal());
		assertTrue(settled.getFirst().untrustworthy(), "the chunk holds a newer state than the verified one");
		assertEquals(new SubServerChunkVersions.Boundary(TICK + 10, VERSION + 10, GENERATION),
			versions.boundary(DIMENSION_KEY, CHUNK).orElseThrow(), "the newer boundary is the one that stands");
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
		assertTrue(versions.boundary(DIMENSION_KEY, CHUNK).isEmpty());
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
		assertTrue(versions.boundary(DIMENSION_KEY, CHUNK).isEmpty());
		assertEquals(new SubServerChunkVersions.Boundary(TICK, VERSION, GENERATION), versions.boundary(DIMENSION_KEY, OTHER_CHUNK).orElseThrow());
	}

	@Test
	void anInstallThatAnswersNothingInstallsNothing() {
		own(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(CHUNK));

		var installed = intake.drainAtTickTail((snapshot, session) -> null);

		assertTrue(installed.stream().allMatch(attempt -> attempt.installed() == null));
		assertTrue(versions.boundary(DIMENSION_KEY, CHUNK).isEmpty());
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
		assertTrue(versions.boundary(DIMENSION_KEY, CHUNK).isEmpty(), "nothing is anchored before the verification");

		var verified = intake.verifyAtTickTail(verifier(SubServerSnapshotInstall.Outcome.INSTALLED));

		assertEquals(0, intake.pendingCount());
		assertEquals(1, verified.stream().filter(attempt -> attempt.installed() != null).count());
		assertEquals(new SubServerChunkVersions.Boundary(TICK, VERSION, GENERATION), versions.boundary(DIMENSION_KEY, CHUNK).orElseThrow());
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
		assertTrue(versions.boundary(DIMENSION_KEY, CHUNK).isEmpty(), "a chunk that failed its verification is not anchored");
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
	void aSnapshotOlderThanOneAlreadyQueuedIsRefused() {
		own(CHUNK);
		var intake = intake(4);
		var newer = snapshot(SESSION, CHUNK, TICK + 10, VERSION + 5, GENERATION);
		var older = snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION);

		assertTrue(intake.accept(newer));
		assertFalse(intake.accept(older), "an older snapshot arriving behind a newer queued one is refused");
		assertEquals(1, intake.waiting(), "the newer one keeps its place");
	}

	@Test
	void aSnapshotOlderThanOneBeingVerifiedIsRefusedBeforeItInstalls() {
		own(CHUNK);
		var intake = intake(4);
		var newer = snapshot(SESSION, CHUNK, TICK + 10, VERSION + 5, GENERATION);
		var older = snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION);
		pendingChunks.add(CHUNK);
		var lateArrival = new java.util.concurrent.atomic.AtomicBoolean();
		assertTrue(intake.accept(newer));
		// The older snapshot arrives while the newer one is being installed at this tail, so it is not in the queue when
		// the newer one's pending entry is written: the install path, not accept, is what has to refuse it.
		var installer = installer();
		SubServerSnapshotInstall.Intake.Installer racing = (snapshot, session) -> {
			if (lateArrival.compareAndSet(false, true)) intake.accept(older);
			return installer.install(snapshot, session);
		};
		var first = intake.drainAtTickTail(racing);
		assertEquals(1, first.size());

		var second = intake.drainAtTickTail(installer());

		assertEquals(1, second.size());
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_STALE, second.get(0).refusal(),
			"the older snapshot is refused rather than replacing the newer one under verification");
	}

	@Test
	void aSnapshotOlderThanAPendingVerificationIsRefusedAndThePendingOneStays() {
		own(CHUNK);
		pendingChunks.add(CHUNK);
		var intake = intake(4);
		intake.accept(snapshot(SESSION, CHUNK, TICK + 5, VERSION + 3, GENERATION));
		intake.drainAtTickTail(installer());
		assertEquals(1, intake.pendingCount());

		// The chunk is written with the newer state and waiting for its light. Installing the older snapshot would write
		// over it, and dropping the pending entry first would leave a written chunk with nothing left to vouch for it.
		assertFalse(intake.accept(snapshot(SESSION, CHUNK, TICK, VERSION, GENERATION)));

		assertEquals(1, intake.pendingCount(), "the verification the chunk is waiting on is kept");
		assertEquals(0, intake.waiting());
		assertEquals(1, intake.verifyAtTickTail(verifier(SubServerSnapshotInstall.Outcome.INSTALLED)).stream()
			.filter(attempt -> attempt.installed() != null).count());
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
}
