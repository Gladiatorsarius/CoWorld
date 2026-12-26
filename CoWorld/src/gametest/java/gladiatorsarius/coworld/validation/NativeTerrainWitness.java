package gladiatorsarius.coworld.validation;

import gladiatorsarius.coworld.common.hash.AdapterAccessor;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.ResidentChunkTerrainInstall;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.common.hash.SnapshotEnvelopeBatch;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.types.TransferUnit;
import io.netty.buffer.Unpooled;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.util.thread.ConsecutiveExecutor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Test-only fixture. No production caller or injected hook is shipped on the feature branch. */
public final class NativeTerrainWitness implements ModInitializer {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 64, 1_500_000);
	private static final String FAULT = "injected native terrain readback failure";
	private static GameTestHelper active;
	private static long readyAt = Long.MAX_VALUE;
	private static BlockPos first;
	private static BlockPos second;
	private static BlockPos resizeMarker;
	private static LevelChunk faultTarget;
	private static Runnable faultCheck;
	private static int reads;
	private static int failThroughRead;

	@Override
	public void onInitialize() {
		ServerTickEvents.START_LEVEL_TICK.register(NativeTerrainWitness::start);
		ServerTickEvents.END_LEVEL_TICK.register(NativeTerrainWitness::finish);
	}

	@GameTest(maxTicks = 120, required = true)
	public void installsOrRollsBackWholeTerrainAtRealTickTail(GameTestHelper test) {
		require(active == null, "fixture already active");
		var center = test.absolutePos(new BlockPos(2, 2, 2));
		int x = Math.floorDiv(center.getX(), 16) * 16;
		int z = Math.floorDiv(center.getZ(), 16) * 16;
		first = new BlockPos(x + 6, 200, z + 7);
		second = new BlockPos(x + 8, 200, z + 9);
		resizeMarker = new BlockPos(x + 6, 224, z + 7);
		test.getLevel().setChunkForced(Math.floorDiv(x, 16), Math.floorDiv(z, 16), true);
		active = test;
	}

	private static void start(ServerLevel level) {
		if (active == null || level != active.getLevel() || readyAt != Long.MAX_VALUE) return;
		if (level.getChunkSource().getChunkNow(Math.floorDiv(first.getX(), 16), Math.floorDiv(first.getZ(), 16)) == null) return;
		level.setBlock(first, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
		level.setBlock(second, Blocks.ANDESITE.defaultBlockState(), Block.UPDATE_CLIENTS);
		level.setBlock(resizeMarker, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
		readyAt = level.getGameTime() + 16; // Let the fixture's two placements settle before the held tail.
	}

	private static void finish(ServerLevel level) {
		if (active == null || level != active.getLevel() || level.getGameTime() < readyAt) return;
		require(level.getServer().isSameThread() && !level.isHandlingTick(), "fixture missed the native level tail");
		var test = active;
		active = null;
		var resume = new CountDownLatch(1);
		var parked = new CountDownLatch(1);
		var timedOut = new java.util.concurrent.atomic.AtomicBoolean();
		try {
			var worker = (ConsecutiveExecutor) AdapterAccessor.field(2, ThreadedLevelLightEngine.class,
				"consecutiveExecutor", ConsecutiveExecutor.class).get(level.getLightEngine());
			worker.schedule(() -> {
				parked.countDown();
				timedOut.set(!await(resume, 45));
			});
			require(await(parked, 5), "light worker not held");
			verify(level, level.getChunkAt(first));
			require(!timedOut.get(), "light worker resumed early");
			System.out.println("COWORLD_TERRAIN_WITNESS all assertions passed");
			test.succeed();
		} catch (AdapterAccessor.Mismatch failure) {
			throw new AssertionError(failure);
		} finally {
			resume.countDown();
		}
	}

	public static void beforeReadback(LevelChunk target) {
		if (target != faultTarget || ++reads < 2 || reads > failThroughRead) return;
		if (reads == 2) faultCheck.run();
		throw new IllegalStateException(FAULT);
	}

	private static void verify(ServerLevel level, LevelChunk chunk) {
		long tick = level.getGameTime();
		var dimension = level.dimension().identifier();
		var pos = chunk.getPos();
		var unit = new TransferUnit(dimension, Set.of(pos));
		var scope = new ChunkCatchUp.Scope(new UUID(1, 2), dimension, pos, 7);
		var boundary = new ChunkCatchUp.Boundary(tick, 13);
		var entities = new ArrayList<Entity>();
		for (var entity : level.getAllEntities()) if (entity.chunkPosition().equals(pos)) entities.add(entity);
		var partitions = new RngCapture.Partitions();
		partitions.install(pos, new RngCapture.PartitionState(new RngCapture.State(RngCapture.State.LEGACY, 41, false, -0.0), -17));
		var sections = chunk.getSections().clone();
		var biomeSection = sections[0];
		var nativeMap = chunk.getHeightmaps().stream().filter(e -> e.getKey() == Heightmap.Types.WORLD_SURFACE)
			.findFirst().orElseThrow().getValue();
		var mapWords = nativeMap.getRawData().clone();
		var originalBiome = biomeSection.getNoiseBiome(1, 2, 3);
		var registry = level.registryAccess().lookupOrThrow(Registries.BIOME);
		var desert = registry.getOrThrow(Biomes.DESERT);
		var otherBiome = originalBiome == desert ? registry.getOrThrow(Biomes.PLAINS) : desert;
		var stone = Blocks.STONE.defaultBlockState();
		var andesite = Blocks.ANDESITE.defaultBlockState();
		require(level.getBlockState(first) == stone && level.getBlockState(second) == andesite, "fixture marker state differs");
		byte[] source = capture(level, chunk, tick, entities, partitions);
		var wanted = SnapshotAdapter.decodeRoot(source, LIMITS, dimension, pos);
		var light = wanted.getCompound("extra").orElseThrow().getList("light").orElseThrow();
		require(!light.isEmpty(), "fixture does not have published light to verify");

		setBlock(chunk, first, andesite);
		setBlock(chunk, second, stone);
		var oldBiomes = biomeSection.getBiomes();
		int qx = QuartPos.fromBlock(pos.getMinBlockX()), qy = QuartPos.fromBlock(chunk.getMinY()), qz = QuartPos.fromBlock(pos.getMinBlockZ());
		biomeSection.fillBiomesFromNoise((x, y, z) -> x == qx + 1 && y == qy + 2 && z == qz + 3
			? otherBiome : oldBiomes.get(x - qx, y - qy, z - qz), qx, qy, qz);
		var wrongMap = new SimpleBitStorage(Mth.ceillog2(chunk.getHeight() + 1), 256, mapWords.clone());
		int mapCell = (first.getZ() & 15) * 16 + (first.getX() & 15);
		wrongMap.set(mapCell, wrongMap.get(mapCell) == 0 ? 1 : wrongMap.get(mapCell) - 1);
		chunk.setHeightmap(Heightmap.Types.WORLD_SURFACE, wrongMap.getRaw());
		chunk.tryMarkSaved();
		var changedBlockSection = chunk.getSection(chunk.getSectionIndex(first.getY()));
		var disturbedPalette = changedBlockSection.getStates();
		byte[] disturbedBlockWire = installDuplicateStoneAlias(changedBlockSection);
		require(Arrays.equals(disturbedBlockWire, nativeBytes(disturbedPalette::write)), "vanilla did not retain duplicate local palette IDs");
		// A cell-wise undo picks the first stone ID, so this native negative control must change wire bytes.
		setBlock(chunk, second, andesite);
		setBlock(chunk, second, stone);
		var inverseSetters = nativeBytes(disturbedPalette::write);
		require(inverseSetters.length == disturbedBlockWire.length && !Arrays.equals(inverseSetters, disturbedBlockWire),
			"duplicate-palette negative control did not reproduce alternate stone alias");
		installDuplicateStoneAlias(changedBlockSection);
		byte[] disturbedBiomeWire = nativeBytes(biomeSection.getBiomes()::write);
		byte[] disturbed = capture(level, chunk, tick, entities, partitions);
		require(!Arrays.equals(source, disturbed) && !chunk.isUnsaved(), "fixture failed to disturb clean terrain");

		var badLight = wanted.copy();
		var lightRow = badLight.getCompound("extra").orElseThrow().getList("light").orElseThrow().getCompound(0).orElseThrow();
		var lightBytes = ((net.minecraft.nbt.ByteArrayTag) lightRow.get("data")).getAsByteArray();
		lightBytes[0] ^= 1;
		lightRow.putByteArray("data", lightBytes);
		reject(() -> install(level, chunk, unit, scope, boundary, 7, badLight, entities, partitions), "outside supported fields");
		var palette = chunk.getSection(chunk.getSectionIndex(resizeMarker.getY())).getStates();
		require(!palette.maybeHas(state -> state == andesite), "resize fixture unexpectedly contains andesite");
		var resizeSource = wanted.copy();
		int resizeIndex = (resizeMarker.getY() - chunk.getMinY()) * 256 + (resizeMarker.getZ() & 15) * 16 + (resizeMarker.getX() & 15);
		resizeSource.getList("blocks").orElseThrow().getCompound(resizeIndex).orElseThrow().putString("state", "minecraft:andesite");
		reject(() -> install(level, chunk, unit, scope, boundary, 7, resizeSource, entities, partitions), "would grow the palette");
		require(!palette.maybeHas(state -> state == andesite) && level.getBlockState(resizeMarker) == stone,
			"refusing palette growth changed the native palette");
		var wrongScope = new ChunkCatchUp.Scope(scope.baselineId(), dimension, new net.minecraft.world.level.ChunkPos(pos.x() + 1, pos.z()), 7);
		reject(() -> install(level, chunk, unit, wrongScope, boundary, 7, wanted, entities, partitions), "exact singleton unit");
		var badBiome = wanted.copy();
		badBiome.getCompound("extra").orElseThrow().getList("biomes").orElseThrow().getCompound(0).orElseThrow()
			.putIntArray("data", new int[63]);
		reject(() -> install(level, chunk, unit, scope, boundary, 7, badBiome, entities, partitions), "invalid snapshot biome section");
		reject(() -> install(level, chunk, unit, scope, boundary, 6, wanted, entities, partitions), "source boundary mismatch");
		byte[] refused = capture(level, chunk, tick, entities, partitions);
		require(Arrays.equals(disturbed, refused) && !chunk.isUnsaved(), "a preflight refusal wrote state");

		Runnable sawAllWrites = () -> {
			require(level.getBlockState(first) == stone && level.getBlockState(second) == andesite, "fault did not follow both block writes");
			require(biomeSection.getNoiseBiome(1, 2, 3) == originalBiome, "fault did not follow the biome write");
			require(Arrays.equals(mapWords, nativeMap.getRawData()) && !chunk.isUnsaved(), "fault did not follow clean heightmap write");
		};
		armFault(chunk, sawAllWrites, 2);
		try {
			install(level, chunk, unit, scope, boundary, 7, wanted, entities, partitions);
			throw new AssertionError("late native failure did not fire");
		} catch (ResidentChunkTerrainInstall.RolledBack rollback) {
			require(FAULT.equals(rollback.getCause().getMessage()), "unexpected rollback error " + rollback.getCause());
		} finally {
			faultTarget = null;
			faultCheck = null;
		}
		byte[] rolledBack = capture(level, chunk, tick, entities, partitions);
		require(Arrays.equals(disturbed, rolledBack) && !chunk.isUnsaved(), "rollback did not recover the whole clean root");
		require(changedBlockSection.getStates() == disturbedPalette && Arrays.equals(disturbedBlockWire, nativeBytes(disturbedPalette::write))
			&& Arrays.equals(disturbedBiomeWire, nativeBytes(biomeSection.getBiomes()::write)), "rollback changed a native palette encoding");
		require(level.getBlockState(first) == andesite && level.getBlockState(second) == stone
			&& biomeSection.getNoiseBiome(1, 2, 3) == otherBiome && Arrays.equals(nativeMap.getRawData(), wrongMap.getRaw()),
			"independent native rollback reads differ");
		armFault(chunk, sawAllWrites, 3);
		try {
			install(level, chunk, unit, scope, boundary, 7, wanted, entities, partitions);
			throw new AssertionError("rollback readback failure was ignored");
		} catch (ResidentChunkTerrainInstall.RecoveryRequired recovery) {
			require(reads == 3 && recovery.getCause().getSuppressed().length == 1, "rollback readback failure not recorded");
		} finally {
			faultTarget = null;
			faultCheck = null;
		}
		require(Arrays.equals(disturbed, capture(level, chunk, tick, entities, partitions)) && !chunk.isUnsaved(),
			"fixture could not independently confirm restoration after an unverified rollback");
		require(install(level, chunk, unit, scope, boundary, 7, wanted, entities, partitions), "retry did not install");
		byte[] committed = capture(level, chunk, tick, entities, partitions);
		require(Arrays.equals(source, committed) && !chunk.isUnsaved(), "retry did not reproduce the original clean root");
		require(level.getBlockState(first) == stone && level.getBlockState(second) == andesite
			&& biomeSection.getNoiseBiome(1, 2, 3) == originalBiome && Arrays.equals(nativeMap.getRawData(), mapWords),
			"independent native success reads differ");
		require(Arrays.equals(sections, chunk.getSections()) && !install(level, chunk, unit, scope, boundary, 7, wanted,
			entities, partitions), "section identity or exact no-op mismatch");
		write("source", source);
		write("disturbed", disturbed);
		write("refused", refused);
		write("rolled-back", rolledBack);
		write("committed", committed);
	}

	private static void armFault(LevelChunk chunk, Runnable check, int throughRead) {
		faultTarget = chunk;
		reads = 0;
		failThroughRead = throughRead;
		faultCheck = check;
	}

	private static byte[] capture(ServerLevel level, LevelChunk chunk, long tick, List<? extends Entity> entities,
			RngCapture.Partitions partitions) {
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, partitions);
	}

	private static boolean install(ServerLevel level, LevelChunk chunk, TransferUnit unit, ChunkCatchUp.Scope scope,
			ChunkCatchUp.Boundary boundary, long generation, CompoundTag root, List<? extends Entity> entities,
			RngCapture.Partitions partitions) {
		return ResidentChunkTerrainInstall.installAtPausedTickTail(level, chunk, SnapshotEnvelopeBatch.stage(unit,
			List.of(new SnapshotEnvelopeBatch.Envelope(chunk.getPos(), boundary.completedTick(), boundary.version(), generation, root))),
			scope, boundary, LIMITS, entities, partitions);
	}

	private static void setBlock(LevelChunk chunk, BlockPos pos, net.minecraft.world.level.block.state.BlockState block) {
		chunk.getSection(chunk.getSectionIndex(pos.getY())).setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, block);
	}

	private static void reject(Runnable action, String reason) {
		try {
			action.run();
			throw new AssertionError("invalid terrain accepted: " + reason);
		} catch (IllegalArgumentException expected) {
			require(expected.getMessage().contains(reason), "unexpected refusal " + expected);
		}
	}

	private static boolean await(CountDownLatch latch, int seconds) {
		try {
			return latch.await(seconds, TimeUnit.SECONDS);
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(interrupted);
		}
	}

	private static byte[] installDuplicateStoneAlias(net.minecraft.world.level.chunk.LevelChunkSection section) {
		int firstCell = cellIndex(first), secondCell = cellIndex(second);
		var air = Blocks.AIR.defaultBlockState();
		var stone = Blocks.STONE.defaultBlockState();
		var andesite = Blocks.ANDESITE.defaultBlockState();
		var words = new SimpleBitStorage(4, 4096);
		for (int cell = 0; cell < 4096; cell++) {
			var expected = cell == firstCell ? andesite : cell == secondCell ? stone : air;
			require(section.getBlockState(cell & 15, cell >>> 8, (cell >>> 4) & 15) == expected,
				"duplicate-palette fixture must preserve every native cell");
		}
		words.set(firstCell, 3);
		words.set(secondCell, 2); // Alias ID 2, not the first stone ID (1).
		byte[] encoded = nativeBytes(buffer -> {
			buffer.writeByte(4);
			buffer.writeVarInt(4);
			for (var state : List.of(air, stone, stone, andesite)) buffer.writeVarInt(Block.BLOCK_STATE_REGISTRY.getId(state));
			for (long word : words.getRaw()) buffer.writeLong(word);
		});
		var buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(encoded));
		try {
			section.getStates().read(buffer);
			require(!buffer.isReadable(), "vanilla did not consume duplicate alias encoding");
		} finally {
			buffer.release();
		}
		return encoded;
	}

	private static int cellIndex(BlockPos pos) {
		return ((pos.getY() & 15) << 8) | ((pos.getZ() & 15) << 4) | (pos.getX() & 15);
	}

	private static byte[] nativeBytes(Consumer<FriendlyByteBuf> writer) {
		var buffer = new FriendlyByteBuf(Unpooled.buffer());
		try {
			writer.accept(buffer);
			var bytes = new byte[buffer.readableBytes()];
			buffer.readBytes(bytes);
			return bytes;
		} finally {
			buffer.release();
		}
	}

	private static void write(String name, byte[] bytes) {
		String directory = System.getenv("COWORLD_TERRAIN_EVIDENCE");
		if (directory == null) return; // The repository's generic build also runs assertions on this fixture branch.
		try {
			Files.write(Path.of(directory).resolve(name + ".canon"), bytes);
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
	}

	private static void require(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
