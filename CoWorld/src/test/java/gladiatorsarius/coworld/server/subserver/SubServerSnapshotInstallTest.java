package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerSnapshotInstallTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final Snapshot SNAPSHOT = new Snapshot(new UUID(0L, 0xAA), WORLD, 4, 5, 100, 3, 1, new byte[] {1});
	private static final ChunkCatchUpSession SESSION = new ChunkCatchUpSession(new UUID(0L, 0xCC));

	private final SubServerChunkRandoms randoms = new SubServerChunkRandoms();
	private final SubServerOwnership ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
		@Override
		public void retain(TransferUnit unit) {
		}

		@Override
		public void release(TransferUnit unit) {
		}
	});

	@Test
	void aUnitBeingPreparedIsNeverRefusedForIntakeRoom() {
		// The claim chain's child refused the offered unit's own snapshot with "the intake is full" because a burst of
		// view chunks filled it first: the unit is what the whole attempt waits on, so it takes the place of the oldest
		// queued snapshot no offer covers.
		var offered = new ChunkPos(4, 5);
		var session = new UUID(0L, 0xAA);
		var intake = intake(session, Set.of(offered), 1);
		assertTrue(intake.accept(new Snapshot(session, WORLD, 30, 30, 100, 3, 1, new byte[] {1})),
			"a view chunk fills the single slot");

		assertTrue(intake.accept(new Snapshot(session, WORLD, offered.x(), offered.z(), 100, 3, 1, new byte[] {2})),
			"the unit's snapshot is never refused for room, whatever the view chunks queued ahead of it");
	}

	@Test
	void anIntakeFullOfTheUnitItselfStillRefuses() {
		// The room is for the unit, not a licence to grow without bound: when every queued snapshot belongs to an
		// offer, a further one is refused like any other.
		var session = new UUID(0L, 0xAA);
		var intake = intake(session, Set.of(new ChunkPos(4, 5), new ChunkPos(4, 6)), 1);
		assertTrue(intake.accept(new Snapshot(session, WORLD, 4, 5, 100, 3, 1, new byte[] {1})));

		assertFalse(intake.accept(new Snapshot(session, WORLD, 4, 6, 100, 3, 1, new byte[] {2})),
			"an intake full of offered chunks refuses another one");
	}

	private SubServerSnapshotInstall.Intake intake(UUID session, Set<ChunkPos> offered, int capacity) {
		var unit = new TransferUnit(WORLD, offered);
		var offers = new SubServerOffers();
		// An offer names a source generation for every member it carries; a unit with one chunk missing one is not an
		// offer this child can accept.
		var generations = offered.stream().collect(java.util.stream.Collectors.toMap(chunk -> chunk, chunk -> 1L));
		assertTrue(offers.offer(new HandoverPackets.Offer(7L, unit, HandoverPackets.OwnerRef.REAL_SERVER,
			new HandoverPackets.OwnerRef(session), generations), session), "the offer is this session's");
		assertTrue(ownership.session(session), "the child knows the session its link was accepted for");
		return new SubServerSnapshotInstall.Intake(ownership, offers, new SubServerChunkVersions(), capacity);
	}

	/**
	 * The entity wait rides the intake's own deferral: an install that was not attempted leaves the snapshot queued for
	 * the next tail, and a chunk whose entities never load is abandoned with a warning rather than retried for ever.
	 * That is the whole retry contract of the wait, and it is the part that regresses silently.
	 */
	@Test
	void anInstallThatWaitsForItsEntitiesIsTriedAgainThenAbandoned() {
		var offered = new ChunkPos(4, 5);
		var session = new UUID(0L, 0xAA);
		var intake = intake(session, Set.of(offered), 4);
		assertTrue(intake.accept(new Snapshot(session, WORLD, offered.x(), offered.z(), 100, 3, 1, new byte[] {1})),
			"the snapshot is queued");
		SubServerSnapshotInstall.Intake.Installer waiting = (snapshot, catchUp) ->
			new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION, null, null);

		var first = intake.drainAtTickTail(waiting);
		assertEquals(1, first.size(), "the tail attempted the snapshot");
		assertEquals(SubServerSnapshotInstall.Outcome.PENDING_VERIFICATION, first.getFirst().refusal(),
			"a wait is not a refusal");
		assertNull(first.getFirst().installed(), "nothing was installed");

		assertEquals(1, intake.drainAtTickTail(waiting).size(), "the snapshot is tried again at the next tail");

		// The bound ends it: a chunk whose entities never load is abandoned, not retried for ever.
		SubServerSnapshotInstall.Outcome last = null;
		for (int tail = 0; tail <= SubServerSnapshotInstall.Intake.MAX_VERIFY_ATTEMPTS; tail++) {
			var attempts = intake.drainAtTickTail(waiting);
			if (attempts.isEmpty()) break;
			last = attempts.getFirst().refusal();
		}
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_UNVERIFIED, last,
			"a chunk whose entities never load is abandoned with the intake's own bound");
		assertTrue(intake.drainAtTickTail(waiting).isEmpty(), "and the snapshot is not queued again");
	}

	@Test
	void aChunkWithNothingToWriteIsAnchoredInsideIt() {
		// The source track refuses a slot on the chunk's edge, and the chunk's minimum corner is on two edges at once:
		// that is what refused the tracking of every unit chunk that installed with nothing to write.
		for (ChunkPos position : List.of(new ChunkPos(4, 5), new ChunkPos(-1, -1), new ChunkPos(-37, 22))) {
			BlockPos slot = SubServerSnapshotInstall.interiorSlot(position, -64);
			assertEquals(position.x(), slot.getX() >> 4, "the anchor belongs to the chunk it anchors");
			assertEquals(position.z(), slot.getZ() >> 4, "the anchor belongs to the chunk it anchors");
			int x = slot.getX() & 15;
			int z = slot.getZ() & 15;
			assertTrue(x > 0 && x < 15 && z > 0 && z < 15,
				"an edge slot is not interior to the chunk, and the source track refuses it: " + slot);
		}
	}

	@Test
	void anInstallerThatThrowsIsAFailedAttemptRatherThanTheEndOfTheTail() {
		var result = SubServerSnapshotInstall.Intake.installWith((snapshot, session) -> {
			throw new IllegalStateException("install exploded");
		}, SNAPSHOT, SESSION);

		assertEquals(SubServerSnapshotInstall.Outcome.FAILED, result.outcome());
	}

	@Test
	void anInstallerThatAnswersIsPassedThroughUntouched() {
		var answered = new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.INSTALLED, null);

		assertSame(answered, SubServerSnapshotInstall.Intake.installWith((snapshot, session) -> answered, SNAPSHOT,
			SESSION));
	}

	@Test
	void everyMissingArgumentIsMalformedRatherThanAnInstall() {
		var limits = new gladiatorsarius.coworld.common.hash.CanonicalReader.Limits(1024, 8, 64);
		var authority = SubServerSnapshotInstall.ownership(ownership);
		var result = SubServerSnapshotInstall.install(null, authority, SNAPSHOT, SESSION, limits, List.of(), randoms);

		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED, result.outcome());
		assertFalse(result.installed());
		assertTrue(result.anchor() == null);
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED,
			SubServerSnapshotInstall.install(null, null, SNAPSHOT, SESSION, limits, List.of(), randoms).outcome());
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED,
			SubServerSnapshotInstall.install(null, authority, null, SESSION, limits, List.of(), randoms).outcome());
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED,
			SubServerSnapshotInstall.install(null, authority, SNAPSHOT, null, limits, List.of(), randoms).outcome());
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED,
			SubServerSnapshotInstall.install(null, authority, SNAPSHOT, SESSION, null, List.of(), randoms).outcome());
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED,
			SubServerSnapshotInstall.install(null, authority, SNAPSHOT, SESSION, limits, null, randoms).outcome());
	}

	@Test
	void anAnchorNeedsAPosition() {
		assertThrows(NullPointerException.class,
			() -> new SubServerSnapshotInstall.Anchor(null, 1, 1, 1, new BlockPos(0, 0, 0)));
	}

	@Test
	void onlyAnInstallReportsItselfInstalled() {
		assertTrue(new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.INSTALLED,
			new SubServerSnapshotInstall.Anchor(new ChunkPos(4, 5), 100, 3, 1, new BlockPos(4 * 16, 0, 5 * 16)))
			.installed());
		assertFalse(new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.INSTALLED, null).installed(),
			"an install with no anchor proves nothing");
		assertFalse(new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.FAILED,
			new SubServerSnapshotInstall.Anchor(new ChunkPos(4, 5), 100, 3, 1, new BlockPos(4 * 16, 0, 5 * 16)))
			.installed());
	}

	@Test
	void aDestinationThatDiffersOutsideItsOneBlockSlotTakesTheGeneralInstall() {
		// The one-slot step writes one block and compares the whole chunk afterwards. A destination whose entities or
		// extra metadata are its own is refused only after that write, which costs the chunk, so it must not be routed
		// there: one block slot apart and nothing else is the whole condition.
		var blocks = new CompoundTag();
		blocks.putString("row", "the snapshot's");
		var before = new CompoundTag();
		before.put("blocks", blocks);
		before.putString("entities", "the destination's");
		before.putString("extra", "the destination's");
		var wanted = new CompoundTag();
		wanted.put("blocks", blocks);
		wanted.putString("entities", "the snapshot's");
		wanted.putString("extra", "the destination's");
		assertFalse(SubServerSnapshotInstall.differsOnlyInBlocks(before, wanted));
		var sameEntities = new CompoundTag();
		sameEntities.put("blocks", blocks);
		sameEntities.putString("entities", "the snapshot's");
		sameEntities.putString("extra", "the destination's");
		assertTrue(SubServerSnapshotInstall.differsOnlyInBlocks(sameEntities, wanted));
		sameEntities.putString("only_here", "the destination's");
		assertFalse(SubServerSnapshotInstall.differsOnlyInBlocks(sameEntities, wanted));
	}

	@Test
	void aSnapshotIsOnlyForTheChunkItNames() {
		assertEquals(4, SNAPSHOT.x());
		assertEquals(5, SNAPSHOT.z());
		assertEquals(Set.of(new ChunkPos(4, 5)), new TransferUnit(SNAPSHOT.dimension(),
			Set.of(new ChunkPos(SNAPSHOT.x(), SNAPSHOT.z()))).chunks());
	}
}
