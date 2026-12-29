package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.gametest.support.TickProbe;
import gladiatorsarius.coworld.server.subserver.SubServerChunkRandoms;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import gladiatorsarius.coworld.server.subserver.SubServerSnapshotInstall;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The ordering of {@code docs/syncing-order.md}: a chunk's deltas are read against the snapshot installed before them,
 * and a delta that arrives before its predecessor is held instead of applied.
 *
 * <p>Only the running game has the installed boundary this is about: the snapshot is captured from a live chunk and
 * installed at a completed tail, and the receiver the install publishes is the production one. A unit test can offer
 * deltas to a described boundary; it cannot show that the boundary came from an install.
 */
public final class SnapshotCatchUpOrderGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	private static final long GENERATION = 3;

	@GameTest
	public void theDeltasArriveAgainstTheSnapshotInstalledBeforeThem(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(4, 1, 4));
		var chunk = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var outcome = new AtomicReference<Outcome>();
		var problem = new AtomicReference<String>();
		var probe = TickProbe.open(server -> {
			var level = helper.getLevel();
			if (!resident(level, chunk)) {
				problem.set("the chunk is not resident at the tail: " + chunk);
				return true;
			}
			var session = new ChunkCatchUpSession(UUID.randomUUID());
			boolean receiverBeforeInstall = session.receiver().isPresent();
			var bytes = capture(level, chunk);
			var snapshot = snapshot(level, chunk, bytes);
			var install = SubServerSnapshotInstall.install(level, SubServerSnapshotInstall.ownership(owning(chunk)),
				snapshot, session, LIMITS, List.of(), new SubServerChunkRandoms());
			if (!install.installed()) {
				problem.set("the install refused: " + install.outcome());
				return true;
			}
			var boundary = session.installed().orElseThrow();
			var receiver = session.receiver().orElseThrow();
			var scope = new ChunkCatchUp.Scope(session.attempt(), snapshot.dimension(), chunk, snapshot.generation());
			var later = new ChunkCatchUp.Delta(scope, boundary.version() + 1,
				new ChunkCatchUp.Boundary(boundary.completedTick() + 2, boundary.version() + 2));
			var laterDecision = receiver.offer(later, 64);
			var appliedAfterLater = receiver.applied();
			var earlier = new ChunkCatchUp.Delta(scope, boundary.version(),
				new ChunkCatchUp.Boundary(boundary.completedTick() + 1, boundary.version() + 1));
			var earlierDecision = receiver.offer(earlier, 64);
			boolean earlierApplied = receiver.noteApplied(earlierDecision.receipt());
			var appliedAfterEarlier = receiver.applied();
			var pendingAfterEarlier = receiver.pending().map(ChunkDeltaReceiver.Pending::delta).orElse(null);
			boolean laterApplied = receiver.noteApplied(laterDecision.receipt());
			var appliedAfterLaterApply = receiver.applied();
			outcome.set(new Outcome(receiverBeforeInstall, boundary, laterDecision.kind(), appliedAfterLater,
				earlierDecision.kind(), earlierApplied, appliedAfterEarlier, pendingAfterEarlier, laterApplied,
				appliedAfterLaterApply));
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var result = outcome.get();
			helper.assertTrue(result != null, "the install never ran");
			helper.assertTrue(!result.receiverBeforeInstall(),
				"the session published a delta receiver before any snapshot was installed");
			helper.assertTrue(result.laterKind() == ChunkDeltaReceiver.Kind.BUFFERED,
				"a delta two versions ahead of the installed snapshot was " + result.laterKind()
					+ " instead of buffered");
			helper.assertTrue(result.appliedAfterLater().equals(result.boundary()),
				"a buffered delta moved the applied boundary to " + result.appliedAfterLater());
			helper.assertTrue(result.earlierKind() == ChunkDeltaReceiver.Kind.READY,
				"the delta that continues the installed snapshot was " + result.earlierKind() + " instead of ready");
			helper.assertTrue(result.earlierApplied(), "the delta that continues the installed snapshot was not applied");
			helper.assertTrue(result.appliedAfterEarlier().version() == result.boundary().version() + 1,
				"the applied boundary is not the snapshot's next version: " + result.appliedAfterEarlier());
			helper.assertTrue(result.pendingAfterEarlier() != null
					&& result.pendingAfterEarlier().result().version() == result.boundary().version() + 2,
				"the retained delta did not become the pending one once its predecessor was applied: "
					+ result.pendingAfterEarlier());
			helper.assertTrue(result.laterApplied(),
				"the retained delta could not be applied after its predecessor was");
			helper.assertTrue(result.appliedAfterLaterApply().version() == result.boundary().version() + 2,
				"the applied boundary is not the retained delta's version: " + result.appliedAfterLaterApply());
		});
	}

	private record Outcome(boolean receiverBeforeInstall, ChunkCatchUp.Boundary boundary,
						   ChunkDeltaReceiver.Kind laterKind, ChunkCatchUp.Boundary appliedAfterLater,
						   ChunkDeltaReceiver.Kind earlierKind, boolean earlierApplied,
						   ChunkCatchUp.Boundary appliedAfterEarlier, ChunkCatchUp.Delta pendingAfterEarlier,
						   boolean laterApplied, ChunkCatchUp.Boundary appliedAfterLaterApply) {
	}

	/** The install only runs on a resident chunk, so the test says so rather than failing with an opaque outcome. */
	private static boolean resident(ServerLevel level, ChunkPos position) {
		level.getChunk(position.x(), position.z());
		return level.getChunkSource().getChunkNow(position.x(), position.z()) != null;
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		var random = new LegacyRandomSource(42);
		partitions.install(position, new RngCapture.PartitionState(
			RngCapture.capture(random).orElseThrow(), 0));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
	}

	private static Snapshot snapshot(ServerLevel level, ChunkPos position, byte[] bytes) {
		return new Snapshot(new UUID(0L, 0xAA), level.dimension().identifier(), position.x(), position.z(),
			level.getGameTime(), 1, GENERATION, bytes);
	}

	private static SubServerOwnership owning(ChunkPos position) {
		var session = new UUID(0L, 0xAA);
		var ownership = new SubServerOwnership(new SubServerOwnership.Tickets() {
			@Override
			public void retain(TransferUnit unit) {
			}

			@Override
			public void release(TransferUnit unit) {
			}
		});
		ownership.session(session);
		var unit = new TransferUnit(net.minecraft.resources.Identifier.withDefaultNamespace("overworld"),
			Set.of(position));
		ownership.stopped(1, unit);
		ownership.committed(1, new OwnerRef(session), GENERATION);
		return ownership;
	}
}
