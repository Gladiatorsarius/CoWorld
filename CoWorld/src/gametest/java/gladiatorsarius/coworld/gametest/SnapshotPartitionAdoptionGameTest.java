package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.subserver.SubServerChunkRandoms;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import gladiatorsarius.coworld.server.subserver.SubServerSnapshotInstall;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The random stream a destination draws from after it installs a baseline.
 *
 * <p>adapter.md makes the installed baseline the state the chunk continues from, and the {@code random} root is part of
 * it: a destination that keeps the stream it had before the install continues a different sequence than the source
 * did. Only a live level has partitions to install into and a capture that reads them back, so the install runs at one
 * tail and the read-back at the next.
 */
public final class SnapshotPartitionAdoptionGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final long GENERATION = 7;
	/**
	 * The source's stream, chosen here so a destination that kept its own stream cannot match it. It is only the value
	 * the source is built from: capture reports a stream by its internal 48-bit seed, which vanilla scrambles on the way
	 * in, so the assertions compare against the state captured from this stream and never against this constant.
	 */
	private static final long SOURCE_SEED = 4242L;
	private static final int SOURCE_POSITION_STATE = 12345;
	/** The stream the destination already had, which the install has to replace rather than keep. */
	private static final long DESTINATION_SEED = 7L;

	@GameTest
	public void theInstalledBaselineBecomesTheDestinationStream(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunk = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
		var randoms = new SubServerChunkRandoms();
		var phase = new AtomicInteger();
		var problem = new AtomicReference<String>();
		var result = new AtomicReference<String>("not run");
		var baseline = new AtomicReference<RngCapture.PartitionState>();
		// A destination that kept its own stream could only pass the comparison below if the two streams captured the
		// same state, so that has to be false before the comparison means anything.
		helper.assertTrue(!RngCapture.capture(new LegacyRandomSource(SOURCE_SEED)).orElseThrow()
			.equals(RngCapture.capture(new LegacyRandomSource(DESTINATION_SEED)).orElseThrow()),
			"the source and destination streams capture the same state");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get()) || problem.get() != null) return;
			try {
				var level = helper.getLevel();
				if (!resident(level, chunk)) {
					problem.set("the chunk is not resident at the tail: " + chunk);
					return;
				}
				if (phase.getAndIncrement() == 0) {
					var source = new RngCapture.PartitionState(
						RngCapture.capture(new LegacyRandomSource(SOURCE_SEED)).orElseThrow(), SOURCE_POSITION_STATE);
					baseline.set(source);
					var partitions = new RngCapture.Partitions();
					partitions.install(chunk, source);
					LevelChunk loaded = level.getChunk(chunk.x(), chunk.z());
					byte[] bytes = ChunkSnapshotCapture.captureAtTickTail(level, loaded, level.getGameTime(),
						List.of(), partitions);
					// The destination starts on a different stream, so adoption is what makes the next capture agree.
					randoms.adopt(chunk, new RngCapture.PartitionState(
						RngCapture.capture(new LegacyRandomSource(DESTINATION_SEED)).orElseThrow(), 0));
					var install = SubServerSnapshotInstall.install(level,
						SubServerSnapshotInstall.ownership(owning(chunk)), snapshot(level, chunk, bytes),
						new ChunkCatchUpSession(UUID.randomUUID()), LIMITS, List.of(), randoms);
					if (!install.installed()) {
						problem.set("the install refused: " + install.outcome());
						return;
					}
					return;
				}
				if (!randoms.holds(chunk)) {
					result.set("the install kept no partition for the chunk");
					return;
				}
				var expected = baseline.get();
				if (expected == null) {
					problem.set("the first tail installed no baseline");
					return;
				}
				var adopted = randoms.capture(List.of(chunk)).get(chunk);
				if (!adopted.equals(expected)) {
					result.set("the destination draws from " + describe(adopted) + " instead of the baseline's "
						+ describe(expected));
					return;
				}
				LevelChunk loaded = level.getChunk(chunk.x(), chunk.z());
				byte[] recapture = ChunkSnapshotCapture.captureAtTickTail(level, loaded, level.getGameTime(),
					List.of(), randoms.partitions());
				CompoundTag root = SnapshotAdapter.decodeRoot(recapture, LIMITS, level.dimension().identifier(),
					chunk);
				var stream = RngCapture.PartitionState.read(root.getCompound("random").orElseThrow());
				result.set(stream.equals(expected) ? "ok"
					: "a capture after the install reads " + describe(stream) + " instead of the baseline's "
						+ describe(expected));
			} catch (RuntimeException failed) {
				problem.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(6, () -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			helper.assertTrue("ok".equals(result.get()), "random adoption: " + result.get());
			helper.succeed();
		});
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
