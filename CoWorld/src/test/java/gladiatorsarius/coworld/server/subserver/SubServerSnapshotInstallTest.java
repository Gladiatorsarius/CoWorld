package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
	void aSnapshotIsOnlyForTheChunkItNames() {
		assertEquals(4, SNAPSHOT.x());
		assertEquals(5, SNAPSHOT.z());
		assertEquals(Set.of(new ChunkPos(4, 5)), new TransferUnit(SNAPSHOT.dimension(),
			Set.of(new ChunkPos(SNAPSHOT.x(), SNAPSHOT.z()))).chunks());
	}
}
