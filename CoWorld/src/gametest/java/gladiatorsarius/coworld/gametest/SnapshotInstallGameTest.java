package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.TickProbe;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets.Snapshot;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.subserver.SubServerChunkRandoms;
import gladiatorsarius.coworld.server.subserver.SubServerOwnership;
import gladiatorsarius.coworld.server.subserver.SubServerSnapshotInstall;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The child's snapshot install against a real chunk.
 *
 * <p>A unit test cannot reach this: the capture reads a live level at a completed tail, and the random adapter
 * resolves native fields at runtime. Both cases run their work inside the end-of-tick event, because that is the
 * only place the install accepts - the level must not be handling a tick.
 */
public final class SnapshotInstallGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final long GENERATION = 3;

	@GameTest
	public void anExactSnapshotInstallsAtTheTickEnd(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunk = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var captured = new AtomicReference<Snapshot>();
		var problem = new AtomicReference<String>();
		var probe = TickProbe.open(server -> {
			var level = helper.getLevel();
			if (!resident(level, chunk)) {
				problem.set("the chunk is not resident at the tail: " + chunk);
				return true;
			}
			var bytes = capture(level, chunk);
			var snapshot = snapshot(level, chunk, bytes);
			captured.set(snapshot);
			result.set(SubServerSnapshotInstall.install(level, SubServerSnapshotInstall.ownership(owning(chunk)), snapshot,
				new ChunkCatchUpSession(UUID.randomUUID()), LIMITS, List.of(), new SubServerChunkRandoms()));
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never ran");
			helper.assertTrue(install.installed(), "the install refused: " + install.outcome());
			helper.assertTrue(chunk.equals(install.anchor().position()), "the anchor names the chunk it installed into");
			helper.assertTrue(install.anchor().completedTick() == captured.get().completedTick(),
				"the install continues from the completed tick the snapshot identifies");
			helper.assertTrue(install.anchor().version() == captured.get().version(),
				"the install continues from the version the snapshot identifies");
		});
	}

	@GameTest
	public void oneDifferingSlotIsRestoredFromTheSnapshot(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(1, 1, 1));
		var chunk = new ChunkPos(position.getX() >> 4, position.getZ() >> 4);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var problem = new AtomicReference<String>();
		var placed = new AtomicReference<BlockPos>();
		var restored = new AtomicReference<Boolean>();
		var probe = TickProbe.open(server -> {
			var level = helper.getLevel();
			if (!resident(level, chunk)) {
				problem.set("the chunk is not resident at the tail: " + chunk);
				return true;
			}
			// The restore only moves a slot interior to the chunk, so the test picks one by construction rather than
			// inheriting whatever offset the structure block landed on.
			var slot = new BlockPos(chunk.getMinBlockX() + 8, position.getY() + 1, chunk.getMinBlockZ() + 8);
			int localX = slot.getX() - chunk.getMinBlockX();
			int localZ = slot.getZ() - chunk.getMinBlockZ();
			if (localX < 1 || localX > 14 || localZ < 1 || localZ > 14) {
				problem.set("the slot is not interior to its chunk: " + slot + " in " + chunk);
				return true;
			}
			// The one-slot restore handles exactly stone and andesite, so the pair the test moves between is that one.
			level.setBlockAndUpdate(slot, Blocks.STONE.defaultBlockState());
			var bytes = capture(level, chunk);
			level.setBlockAndUpdate(slot, Blocks.ANDESITE.defaultBlockState());
			placed.set(slot);
			result.set(SubServerSnapshotInstall.install(level, SubServerSnapshotInstall.ownership(owning(chunk)), snapshot(level, chunk, bytes),
				new ChunkCatchUpSession(UUID.randomUUID()), LIMITS, List.of(), new SubServerChunkRandoms()));
			// Read at the install's own tail: a later tick says what the level did next, not what the install wrote.
			restored.set(level.getBlockState(slot).is(Blocks.STONE));
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never ran");
			helper.assertTrue(install.installed(), "the install refused: " + install.outcome());
			helper.assertTrue(placed.get() != null, "the test never placed the differing slot");
			helper.assertTrue(Boolean.TRUE.equals(restored.get()),
				"the one differing slot did not go back to the snapshot's state at the install tail");
		});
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
