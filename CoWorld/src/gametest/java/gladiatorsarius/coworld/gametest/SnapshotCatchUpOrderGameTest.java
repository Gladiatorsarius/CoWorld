package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.gametest.support.HeldChunk;
import gladiatorsarius.coworld.gametest.support.TickProbe;
import gladiatorsarius.coworld.server.subserver.SubServerChunkRandoms;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import gladiatorsarius.coworld.server.subserver.SubServerSnapshotInstall;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The ordering of {@code docs/syncing-order.md}: a chunk's deltas are read against the snapshot installed before them,
 * and a delta that arrives before its predecessor is held instead of applied.
 *
 * <p>Only the running game has the installed boundary this is about: the snapshot is captured from a live chunk and
 * installed at a completed tail, and the receiver the install publishes is the production one. The chunk is the hold of
 * {@link HeldChunk}, so no other plot's writes can land in it while the install runs.
 */
public final class SnapshotCatchUpOrderGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	private static final long GENERATION = 3;
	/**
	 * The prologue's own budgets (the hold's 120 load and 60 settle tails), then the production verdict bound
	 * ({@code SubServerSnapshotInstall.MAX_VERIFY_ATTEMPTS}, 100 tails), with margin for the deadline that reports a
	 * fixture which never got there. It stays inside the hold's own 400-tick timeout.
	 */
	private static final int VERDICT_TICKS = 320;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theDeltasArriveAgainstTheSnapshotInstalledBeforeThem(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var session = new ChunkCatchUpSession(UUID.randomUUID());
		var snapshotBytes = new AtomicReference<byte[]>();
		var snapshot = new AtomicReference<Snapshot>();
		var install = new AtomicReference<SubServerSnapshotInstall.Result>();
		var pendingInstall = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var receiverBeforeInstall = new AtomicReference<Boolean>();
		var outcome = new AtomicReference<Outcome>();
		var problem = new AtomicReference<String>();
		var tick = new AtomicInteger();

		var probe = TickProbe.open(VERDICT_TICKS, server -> {
			if (problem.get() != null || outcome.get() != null) return true;
			if (tick.incrementAndGet() > VERDICT_TICKS - 10) {
				problem.set("the install never reached a verdict: snapshot=" + (snapshotBytes.get() != null)
					+ " pending=" + (pendingInstall.get() != null));
				return true;
			}
			try {
				var level = helper.getLevel();
				var ready = held.at(level);
				if (ready.problem() != null) {
					problem.set(ready.problem());
					return true;
				}
				if (ready.chunk() == null) return false;
				var chunk = ready.chunk().getPos();
				if (snapshotBytes.get() == null) {
					var staged = captureOrNull(level, ready.chunk(), entitiesOf(level, chunk));
					if (staged == null) return false;
					var settle = held.settle(staged, LIMITS);
					if (settle != HeldChunk.Settle.READY) {
						if (settle == HeldChunk.Settle.MOVED && held.exhausted()) problem.set(held.lastProblem());
						return false;
					}
					// The session publishes no receiver until a snapshot has been installed into it.
					receiverBeforeInstall.set(session.receiver().isPresent());
					snapshotBytes.set(staged);
					snapshot.set(snapshot(level, chunk, staged));
				}
				installThenVerify(level, chunk, snapshot.get(), entitiesOf(level, chunk), session, install,
					pendingInstall);
				var result = install.get();
				if (result == null) return false;
				if (!result.installed()) {
					problem.set("the install refused: " + result.outcome());
					return true;
				}
				outcome.set(offer(chunk, session, snapshot.get(), receiverBeforeInstall.get()));
				return true;
			} catch (RuntimeException failure) {
				problem.set("the fixture failed: " + failure);
				return true;
			}
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var result = outcome.get();
			helper.assertTrue(result != null, "the install never ran");
			helper.assertTrue(!result.receiverBeforeInstall(),
				"the session published a delta receiver before any snapshot was installed");
			helper.assertTrue(result.boundary().completedTick() == result.snapshotTick(),
				"the installed boundary names tick " + result.boundary().completedTick()
					+ ", the snapshot names " + result.snapshotTick());
			helper.assertTrue(result.boundary().version() == result.snapshotVersion(),
				"the installed boundary names version " + result.boundary().version()
					+ ", the snapshot names " + result.snapshotVersion());
			helper.assertTrue(result.laterKind() == ChunkDeltaReceiver.Kind.BUFFERED,
				"a delta two versions ahead of the installed snapshot was " + result.laterKind()
					+ " instead of buffered");
			helper.assertTrue(result.appliedAfterLater().equals(result.boundary()),
				"a buffered delta moved the applied boundary to " + result.appliedAfterLater());
			helper.assertTrue(result.earlierKind() == ChunkDeltaReceiver.Kind.READY,
				"the delta that continues the installed snapshot was " + result.earlierKind()
					+ " instead of ready");
			helper.assertTrue(result.earlierApplied(),
				"the delta that continues the installed snapshot was not applied");
			helper.assertTrue(result.appliedAfterEarlier().version() == result.boundary().version() + 1,
				"the applied boundary is not the snapshot's next version: " + result.appliedAfterEarlier());
			helper.assertTrue(result.pendingAfterEarlier() != null
					&& result.pendingAfterEarlier().result().version() == result.boundary().version() + 2,
				"the held delta did not become the pending one once its predecessor was applied: "
					+ result.pendingAfterEarlier());
			helper.assertTrue(result.laterApplied(),
				"the held delta could not be applied after its predecessor was");
			helper.assertTrue(result.appliedAfterLaterApply().version() == result.boundary().version() + 2,
				"the applied boundary is not the held delta's version: " + result.appliedAfterLaterApply());
		});
	}

	/** The delta offers, once the snapshot is installed and the session publishes its receiver. */
	private static Outcome offer(ChunkPos chunk, ChunkCatchUpSession session, Snapshot snapshot,
			boolean receiverBeforeInstall) {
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
		return new Outcome(receiverBeforeInstall, boundary, snapshot.completedTick(), snapshot.version(), laterDecision.kind(),
			appliedAfterLater, earlierDecision.kind(), earlierApplied, appliedAfterEarlier, pendingAfterEarlier,
			laterApplied, appliedAfterLaterApply);
	}

	private record Outcome(boolean receiverBeforeInstall, ChunkCatchUp.Boundary boundary, long snapshotTick,
						   long snapshotVersion, ChunkDeltaReceiver.Kind laterKind,
						   ChunkCatchUp.Boundary appliedAfterLater, ChunkDeltaReceiver.Kind earlierKind,
						   boolean earlierApplied, ChunkCatchUp.Boundary appliedAfterEarlier,
						   ChunkCatchUp.Delta pendingAfterEarlier, boolean laterApplied,
						   ChunkCatchUp.Boundary appliedAfterLaterApply) {
	}

	private static void installThenVerify(ServerLevel level, ChunkPos chunk, Snapshot snapshot,
			List<? extends Entity> entities, ChunkCatchUpSession session,
			AtomicReference<SubServerSnapshotInstall.Result> result,
			AtomicReference<SubServerSnapshotInstall.Pending> pending) {
		if (result.get() != null) return;
		if (pending.get() == null) {
			var install = SubServerSnapshotInstall.install(level, SubServerSnapshotInstall.ownership(owning(chunk)),
				snapshot, session, LIMITS, entities, new SubServerChunkRandoms());
			if (install.awaitsVerification()) {
				pending.set(install.pending());
				return;
			}
			if (install.deferredBeforeReading()) {
				// The install's own first capture met a section the engine has not published, so nothing was written:
				// the next tail offers the same snapshot again.
				return;
			}
			result.set(install);
			return;
		}
		var verified = SubServerSnapshotInstall.verify(level, pending.get());
		if (!verified.awaitsVerification()) result.set(verified);
	}

	private static byte[] captureOrNull(ServerLevel level, LevelChunk chunk, List<? extends Entity> entities) {
		try {
			return capture(level, chunk, entities);
		} catch (PublishedLightGate.Busy busy) {
			return null;
		}
	}

	private static byte[] capture(ServerLevel level, LevelChunk chunk, List<? extends Entity> entities) {
		var partitions = new RngCapture.Partitions();
		var random = new LegacyRandomSource(42);
		partitions.install(chunk.getPos(), new RngCapture.PartitionState(
			RngCapture.capture(random).orElseThrow(), 0));
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), entities, partitions);
	}

	private static List<? extends Entity> entitiesOf(ServerLevel level, ChunkPos position) {
		return level.getEntities(EntityTypeTest.forClass(Entity.class),
			entity -> entity.chunkPosition().equals(position));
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
