package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.PublishedLightGate;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.gametest.support.HeldChunk;
import gladiatorsarius.coworld.gametest.support.SnapshotTails;
import gladiatorsarius.coworld.server.subserver.SubServerChunkRandoms;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import gladiatorsarius.coworld.server.subserver.SubServerSnapshotInstall;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * What a destination draws from after it installs a baseline.
 *
 * <p>adapter.md makes the installed baseline the state the chunk continues from, and the {@code random} root is part of
 * it: a destination that keeps the stream it had before the install continues a different sequence than the source
 * did. Only a live level has partitions to install into and a capture that reads them back, so the install runs at one
 * tail and the check at the next. One test proves the destination's live partition, another proves what a capture of
 * that partition reads, because those are two behaviours.
 *
 * <p>The chunk under test is taken from {@link HeldChunk}, which docs/testing.md asks of every fixture that installs
 * into a chunk: the gametest area's grid is not chunk aligned, so every chunk inside it holds parts of up to four
 * plots, and a neighbouring plot's writes land in the chunk an install owns. The hold also refuses a capture that still
 * carries the chunk's own scheduled work, so a tick pending there cannot fire after the install and be read as the
 * install's doing. Both cases open their step through {@link SnapshotTails}, because a capture also refuses at a tail
 * where the level's light engine is publishing or where a section of the column has rows it has not published yet.
 */
public final class SnapshotPartitionAdoptionGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final long GENERATION = 7;
	/**
	 * How long the test may take: the hold's load budget (120) and settle budget (60), then the tails the install and
	 * the check need, inside the hold's ticket timeout of 400 ticks.
	 */
	private static final int VERDICT_TICKS = 320;
	/**
	 * The source's stream, chosen here so a destination that kept its own stream cannot match it. It is only the value
	 * the source is built from: capture reports a stream by its internal 48-bit seed, which vanilla scrambles on the way
	 * in, so the assertions compare against the state captured from this stream and never against this constant.
	 */
	private static final long SOURCE_SEED = 4242L;
	private static final int SOURCE_POSITION_STATE = 12345;
	/** The stream the destination already had, which the install has to replace rather than keep. */
	private static final long DESTINATION_SEED = 7L;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theInstalledBaselineBecomesTheDestinationStream(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var randoms = new SubServerChunkRandoms();
		var chunkPos = new AtomicReference<ChunkPos>();
		var problem = new AtomicReference<String>();
		var result = new AtomicReference<String>("not run");
		var baseline = new AtomicReference<RngCapture.PartitionState>();
		var installed = new AtomicBoolean();
		var awaiting = new AtomicReference<SubServerSnapshotInstall.Pending>();
		// A destination that kept its own stream could only pass the comparison below if the two streams captured the
		// same state, so that has to be false before the comparison means anything.
		helper.assertTrue(!sourceState().draws().equals(destinationState()),
			"the source and destination streams capture the same state");
		var probe = SnapshotTails.open(helper.getLevel(), VERDICT_TICKS - 20, level -> {
			if (problem.get() != null || "ok".equals(result.get())) return true;
			try {
				// The hold's prologue, once per tail and before anything else this tail does.
				var ready = held.at(level);
				if (ready.problem() != null) {
					problem.set(ready.problem());
					return true;
				}
				if (ready.chunk() == null) return false;
				var chunk = ready.chunk().getPos();
				chunkPos.set(chunk);
				if (!resident(level, chunk)) {
					problem.set("the chunk is not resident at the tail: " + chunk);
					return true;
				}
				if (!installed.get()) {
					var source = sourceState();
					baseline.set(source);
					if (!installBaseline(level, chunk, randoms, source, held, awaiting)) {
						if (held.exhausted()) problem.set(held.lastProblem());
						return false;
					}
					installed.set(true);
					// The destination's live partition is read at the next tail, where the install left it.
					return false;
				}
				if (!randoms.holds(level.dimension().identifier(), chunk)) {
					result.set("the install kept no partition for the chunk");
					return true;
				}
				var expected = baseline.get();
				var adopted = randoms.capture(level.dimension().identifier(), List.of(chunk)).get(chunk);
				result.set(adopted.equals(expected) ? "ok"
					: "the destination draws from " + describe(adopted) + " instead of the baseline's "
						+ describe(expected));
				return true;
			} catch (RuntimeException failed) {
				problem.set("failed: " + failed);
				return true;
			}
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue(chunkPos.get() != null, "the hold never handed over a chunk");
			helper.assertTrue("ok".equals(result.get()), "random adoption: " + result.get());
		});
	}

	@GameTest(maxTicks = VERDICT_TICKS)
	public void theCaptureAfterAnInstallReadsTheInstalledBaseline(GameTestHelper helper) {
		var held = HeldChunk.of(helper);
		var randoms = new SubServerChunkRandoms();
		var problem = new AtomicReference<String>();
		var result = new AtomicReference<String>("not run");
		var baseline = new AtomicReference<RngCapture.PartitionState>();
		var installed = new AtomicBoolean();
		var awaiting = new AtomicReference<SubServerSnapshotInstall.Pending>();
		var probe = SnapshotTails.open(helper.getLevel(), VERDICT_TICKS - 20, level -> {
			if (problem.get() != null || "ok".equals(result.get())) return true;
			try {
				var ready = held.at(level);
				if (ready.problem() != null) {
					problem.set(ready.problem());
					return true;
				}
				if (ready.chunk() == null) return false;
				var chunk = ready.chunk().getPos();
				if (!resident(level, chunk)) {
					problem.set("the chunk is not resident at the tail: " + chunk);
					return true;
				}
				if (!installed.get()) {
					var source = sourceState();
					baseline.set(source);
					if (!installBaseline(level, chunk, randoms, source, held, awaiting)) {
						if (held.exhausted()) problem.set(held.lastProblem());
						return false;
					}
					installed.set(true);
					return false;
				}
				var expected = baseline.get();
				LevelChunk loaded = level.getChunk(chunk.x(), chunk.z());
				byte[] recapture = ChunkSnapshotCapture.captureAtTickTail(level, loaded, level.getGameTime(),
					List.of(), randoms.partitions(level.dimension().identifier()));
				CompoundTag root = SnapshotAdapter.decodeRoot(recapture, LIMITS, level.dimension().identifier(),
					chunk);
				var stream = RngCapture.PartitionState.read(root.getCompound("random").orElseThrow());
				result.set(stream.equals(expected) ? "ok"
					: "a capture after the install reads " + describe(stream) + " instead of the baseline's "
						+ describe(expected));
				return true;
			} catch (RuntimeException failed) {
				problem.set("failed: " + failed);
				return true;
			}
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue("ok".equals(result.get()), "random adoption in the capture: " + result.get());
		});
	}

	private static RngCapture.PartitionState sourceState() {
		return new RngCapture.PartitionState(
			RngCapture.capture(new LegacyRandomSource(SOURCE_SEED)).orElseThrow(), SOURCE_POSITION_STATE);
	}

	private static RngCapture.State destinationState() {
		return RngCapture.capture(new LegacyRandomSource(DESTINATION_SEED)).orElseThrow();
	}

	/**
	 * Installs the source's snapshot at the level, on a stream the destination did not have before, so that what the
	 * destination draws afterwards can only come from the install. Answers false when the tail could not be the
	 * install's: the capture met light the engine has not published, or it still carried the chunk's own scheduled
	 * work, in which case the next tail asks again.
	 */
	private static boolean installBaseline(ServerLevel level, ChunkPos chunk, SubServerChunkRandoms randoms,
			RngCapture.PartitionState baseline, HeldChunk held, AtomicReference<SubServerSnapshotInstall.Pending> awaiting) {
		// A general install writes the chunk and returns before it can recapture it: the engine publishes the light it
		// queued on its own worker thread, so the comparison is a later paused tail's work. The intake does the same,
		// keeping the pending state and verifying it at the next tail, and a test that called the deferral a refusal
		// would fail on a chunk that installed correctly.
		if (awaiting.get() != null) {
			var verified = SubServerSnapshotInstall.verify(level, awaiting.get());
			if (verified.awaitsVerification()) return false;
			awaiting.set(null);
			if (!verified.installed()) {
				throw new IllegalStateException("the install's verification refused: " + verified.outcome());
			}
			return true;
		}
		var partitions = new RngCapture.Partitions();
		partitions.install(chunk, baseline);
		LevelChunk loaded = level.getChunk(chunk.x(), chunk.z());
		byte[] bytes;
		try {
			bytes = ChunkSnapshotCapture.captureAtTickTail(level, loaded, level.getGameTime(), List.of(), partitions);
		} catch (PublishedLightGate.Busy busy) {
			return false;
		}
		if (held.settle(bytes, LIMITS) != HeldChunk.Settle.READY) {
			return false;
		}
		// The destination's own stream, adopted once: a tail that read nothing offers the snapshot again, and a second
		// adopt would be refused by the child's fail-closed partitions instead of the install being tried again.
		if (!randoms.holds(level.dimension().identifier(), chunk)) {
			randoms.adopt(level.dimension().identifier(), chunk,
				new RngCapture.PartitionState(destinationState(), 0));
		}
		var install = SubServerSnapshotInstall.install(level, SubServerSnapshotInstall.ownership(owning(chunk)),
			snapshot(level, chunk, bytes), new ChunkCatchUpSession(UUID.randomUUID()), LIMITS, List.of(), randoms);
		if (install.awaitsVerification()) {
			awaiting.set(install.pending());
			return false;
		}
		// A deferral with no pending state read nothing at all, so the same snapshot may be offered again at a later
		// tail rather than being called a refusal.
		if (install.deferredBeforeReading()) return false;
		if (!install.installed()) throw new IllegalStateException("the install refused: " + install.outcome());
		return true;
	}

	/** A partition state as capture reports it: the internal stream seed and the position state. */
	private static String describe(RngCapture.PartitionState state) {
		return state.draws().kind() + " seed " + state.draws().seed() + "/" + state.positionState();
	}

	private static boolean resident(ServerLevel level, ChunkPos position) {
		level.getChunk(position.x(), position.z());
		return level.getChunkSource().getChunkNow(position.x(), position.z()) != null;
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
