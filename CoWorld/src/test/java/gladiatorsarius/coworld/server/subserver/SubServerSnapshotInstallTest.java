package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerSnapshotInstallTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final Snapshot SNAPSHOT = new Snapshot(new UUID(0L, 0xAA), WORLD, 4, 5, 100, 3, 1, new byte[] {1});
	private static final ChunkCatchUpSession SESSION = new ChunkCatchUpSession(new UUID(0L, 0xCC));

	private final SubServerOwnership ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
		@Override
		public void retain(TransferUnit unit) {
		}

		@Override
		public void release(TransferUnit unit) {
		}
	});

	@Test
	void everyMissingArgumentIsMalformedRatherThanAnInstall() {
		var limits = new gladiatorsarius.coworld.common.hash.CanonicalReader.Limits(1024, 8, 64);
		var result = SubServerSnapshotInstall.install(null, ownership, SNAPSHOT, SESSION, limits, List.of());

		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED, result.outcome());
		assertFalse(result.installed());
		assertTrue(result.anchor() == null);
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED,
			SubServerSnapshotInstall.install(null, null, SNAPSHOT, SESSION, limits, List.of()).outcome());
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED,
			SubServerSnapshotInstall.install(null, ownership, null, SESSION, limits, List.of()).outcome());
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED,
			SubServerSnapshotInstall.install(null, ownership, SNAPSHOT, null, limits, List.of()).outcome());
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED,
			SubServerSnapshotInstall.install(null, ownership, SNAPSHOT, SESSION, null, List.of()).outcome());
		assertEquals(SubServerSnapshotInstall.Outcome.REFUSED_MALFORMED,
			SubServerSnapshotInstall.install(null, ownership, SNAPSHOT, SESSION, limits, null).outcome());
	}

	@Test
	void anAnchorNeedsAPosition() {
		assertThrows(NullPointerException.class,
			() -> new SubServerSnapshotInstall.Anchor(null, 1, 1, 1));
	}

	@Test
	void onlyAnInstallReportsItselfInstalled() {
		assertTrue(new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.INSTALLED,
			new SubServerSnapshotInstall.Anchor(new ChunkPos(4, 5), 100, 3, 1)).installed());
		assertFalse(new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.INSTALLED, null).installed(),
			"an install with no anchor proves nothing");
		assertFalse(new SubServerSnapshotInstall.Result(SubServerSnapshotInstall.Outcome.FAILED,
			new SubServerSnapshotInstall.Anchor(new ChunkPos(4, 5), 100, 3, 1)).installed());
	}

	@Test
	void aSnapshotIsOnlyForTheChunkItNames() {
		assertEquals(4, SNAPSHOT.x());
		assertEquals(5, SNAPSHOT.z());
		assertEquals(Set.of(new ChunkPos(4, 5)), new TransferUnit(SNAPSHOT.dimension(),
			Set.of(new ChunkPos(SNAPSHOT.x(), SNAPSHOT.z()))).chunks());
	}
}
