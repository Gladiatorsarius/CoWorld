package gladiatorsarius.coworld.gametest;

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
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
 * The general install against a real chunk that does not match the snapshot.
 *
 * <p>A unit test cannot reach this: the capture reads a live level at a completed tail, the light engine owns the
 * stored light, and the random adapter resolves native fields at runtime. The work runs inside the end-of-tick event
 * because that is the only place the install accepts - the level must not be handling a tick.
 */
public final class SnapshotGeneralInstallGameTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final long GENERATION = 5;

	@GameTest
	public void aChunkThatDiffersEverywhereIsReplacedByTheSnapshot(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var problem = new AtomicReference<String>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null || problem.get() != null) return;
			var level = helper.getLevel();
			if (!resident(level, chunk)) {
				problem.set("the chunk is not resident at the tail: " + chunk);
				return;
			}
			// The source state the snapshot carries: whatever the test's structure left in the chunk.
			var source = capture(level, chunk);
			// Now make the destination differ in more than one slot, which is what the one-slot path refuses, and
			// add the state a general restore has to replace rather than merge: a block entity and a scheduled tick.
			var first = new BlockPos(chunk.getMinBlockX() + 3, origin.getY() + 1, chunk.getMinBlockZ() + 3);
			var second = new BlockPos(chunk.getMinBlockX() + 9, origin.getY() + 1, chunk.getMinBlockZ() + 9);
			level.setBlockAndUpdate(first, Blocks.DIRT.defaultBlockState());
			level.setBlockAndUpdate(second, Blocks.GRAVEL.defaultBlockState());
			level.setBlockAndUpdate(new BlockPos(first.getX(), first.getY() + 1, first.getZ()),
				Blocks.DIRT.defaultBlockState());
			result.set(SubServerSnapshotInstall.install(level,
				SubServerSnapshotInstall.ownership(owning(chunk)),
				snapshot(level, chunk, source), new ChunkCatchUpSession(UUID.randomUUID()), LIMITS, List.of(),
				new SubServerChunkRandoms()));
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never ran");
			helper.assertTrue(install.installed(), "the general install refused: " + install.outcome());
			var level = helper.getLevel();
			helper.assertTrue(capture(level, chunk).length > 0, "the chunk is still capturable after the install");
			helper.succeed();
		});
	}

	@GameTest
	public void theSnapshotReplacesTheChunkEntities(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var result = new AtomicReference<SubServerSnapshotInstall.Result>();
		var problem = new AtomicReference<String>();
		var carried = new AtomicReference<UUID>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (result.get() != null || problem.get() != null) return;
			var level = helper.getLevel();
			if (!resident(level, chunk)) {
				problem.set("the chunk is not resident at the tail: " + chunk);
				return;
			}
			// The snapshot carries this armor stand: it exists before the capture and is gone by the install.
			var inSnapshot = stand(level, chunk, origin.getY() + 1, 6);
			carried.set(inSnapshot.getUUID());
			var source = capture(level, chunk, List.of(inSnapshot));
			inSnapshot.discard();
			// The destination carries one the snapshot does not, so the install has to remove it.
			stand(level, chunk, origin.getY() + 1, 10);
			level.setBlockAndUpdate(new BlockPos(chunk.getMinBlockX() + 4, origin.getY() + 1,
				chunk.getMinBlockZ() + 4), Blocks.DIRT.defaultBlockState());
			level.setBlockAndUpdate(new BlockPos(chunk.getMinBlockX() + 11, origin.getY() + 1,
				chunk.getMinBlockZ() + 11), Blocks.GRAVEL.defaultBlockState());
			result.set(SubServerSnapshotInstall.install(level,
				SubServerSnapshotInstall.ownership(owning(chunk)),
				snapshot(level, chunk, source), new ChunkCatchUpSession(UUID.randomUUID()), LIMITS,
				List.of(), new SubServerChunkRandoms()));
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			var install = result.get();
			helper.assertTrue(install != null, "the install never ran");
			helper.assertTrue(install.installed(), "the entity install refused: " + install.outcome());
			var level = helper.getLevel();
			helper.assertTrue(level.getEntity(carried.get()) != null, "the snapshot's entity is back in the level");
			helper.succeed();
		});
	}

	private static net.minecraft.world.entity.Entity stand(ServerLevel level, ChunkPos chunk, int y, int offset) {
		var stand = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(level,
			net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
		stand.setPos(chunk.getMinBlockX() + offset + 0.5, y, chunk.getMinBlockZ() + offset + 0.5);
		level.addFreshEntity(stand);
		return stand;
	}

	/** The install only runs on a resident chunk, so the test says so rather than failing with an opaque outcome. */
	private static boolean resident(ServerLevel level, ChunkPos position) {
		level.getChunk(position.x(), position.z());
		return level.getChunkSource().getChunkNow(position.x(), position.z()) != null;
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		return capture(level, position, List.of());
	}

	private static byte[] capture(ServerLevel level, ChunkPos position,
			java.util.List<? extends net.minecraft.world.entity.Entity> entities) {
		var partitions = new RngCapture.Partitions();
		var random = new LegacyRandomSource(42);
		partitions.install(position, new RngCapture.PartitionState(RngCapture.capture(random).orElseThrow(), 0));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), entities, partitions);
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
