package gladiatorsarius.coworld.validation;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.Function;

import gladiatorsarius.coworld.common.hash.BlockCapture;
import gladiatorsarius.coworld.common.hash.BlockSnapshotRestore;
import gladiatorsarius.coworld.common.hash.ChunkSectionRestore;
import gladiatorsarius.coworld.common.hash.CanonicalNbt;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.CanonicalWriter;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.ScheduledTickCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.ticks.LevelChunkTicks;

/**
 * Validation fixture only. It drives the production capture classes from real
 * {@code ServerLevel} tick tails in a disposable game-test world. Production code does not reference
 * this class. Its partition is fixture data, not an authoritative partition or live RNG routing.
 * The restored native sections and tick containers remain detached. Nothing here installs a chunk.
 */
public final class NativeChunkCaptureTest implements ModInitializer {
	private static final int PRIMARY_DELAY = 2;
	private static final int CONTROL_DELAY = 40;
	private static final int FLUID_DELAY = 60;
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 64, 1_500_000);
	private static volatile Run active;

	@Override
	public void onInitialize() {
		ServerTickEvents.START_LEVEL_TICK.register(NativeChunkCaptureTest::startLevelTick);
		ServerTickEvents.END_LEVEL_TICK.register(NativeChunkCaptureTest::endLevelTick);
	}

	@GameTest(maxTicks = 100, required = true)
	public void recordsNativeBlocksAndPendingTicks(GameTestHelper test) {
		require(active == null, "fixture already active");
		require(SnapshotAdapter.load().isPresent(), "production snapshot adapter unavailable");
		verifyPriorRoot("before", true, test.getLevel());
		verifyPriorRoot("after", false, test.getLevel());
		BlockPos primary = test.absolutePos(new BlockPos(3, 2, 3));
		int dx = Math.floorMod(primary.getX(), 16) <= 13 ? 2 : -2;
		active = new Run(test, primary, primary.offset(dx, 0, 0));
		System.out.println("COWORLD_NATIVE_CAPTURE fixture started at " + primary + " control " + active.control
			+ " level " + test.getLevel().dimension().identifier() + " gameTime " + test.getLevel().getGameTime());
	}

	private static void startLevelTick(ServerLevel level) {
		Run run = active;
		if (run == null || run.test.getLevel() != level) return;
		require(level.getServer().isSameThread() && level.isHandlingTick(), "not inside the expected level tick");
		if (run.armedAt < 0) {
			boolean ticking = ticking(level, run.primary) && ticking(level, run.control);
			boolean loaded = level.getChunkSource().getChunkNow(Math.floorDiv(run.primary.getX(), 16),
				Math.floorDiv(run.primary.getZ(), 16)) != null;
			if (run.waited++ % 10 == 0) {
				System.out.println("COWORLD_NATIVE_CAPTURE waiting tick " + run.waited + " gameTime " + level.getGameTime()
					+ " handling " + level.isHandlingTick() + " ticking " + ticking + " loaded " + loaded
					+ " dimension " + level.dimension().identifier());
			}
			if (!run.forced) {
				run.forced = true;
				System.out.println("COWORLD_NATIVE_CAPTURE forcing chunk " + level.setChunkForced(
					Math.floorDiv(run.primary.getX(), 16), Math.floorDiv(run.primary.getZ(), 16), true));
			}
			if (!ticking && !loaded) return;
			var lit = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true);
			require(level.setBlock(run.primary, lit, Block.UPDATE_CLIENTS), "could not set the primary fixture lamp");
			require(level.setBlock(run.control, lit, Block.UPDATE_CLIENTS), "could not set the control fixture lamp");
			require(!level.hasNeighborSignal(run.primary) && !level.hasNeighborSignal(run.control), "fixture lamps have power");
			run.armedAt = level.getGameTime();
			require(level.setBlock(run.axisMarker, Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS),
				"could not place asymmetric fixture block");
			require(level.setBlock(run.chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.WATERLOGGED, true), Block.UPDATE_CLIENTS),
				"could not place fixture chest");
			var chunk = level.getChunkAt(run.primary);
			var registry = level.registryAccess().lookupOrThrow(Registries.BIOME);
			var plains = registry.getOrThrow(Biomes.PLAINS);
			var desert = registry.getOrThrow(Biomes.DESERT);
			// The disposable source chunk gets its two real biome holders through the native resolver.
			var markerSection = chunk.getSection(level.getSectionIndex(run.axisMarker.getY()));
			markerSection.fillBiomesFromNoise((x, y, z) -> x == 1 && y == 2 && z == 3 ? desert : plains, 0, 0, 0);
			var above = chunk.getSection(level.getSectionIndex(run.axisMarker.getY()) + 1);
			above.fillBiomesFromNoise((x, y, z) -> x == 3 && y == 0 && z == 2 ? plains : desert, 0, 0, 0);
			var stand = Objects.requireNonNull(EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND));
			stand.setPos(run.control.getX() + 0.5, run.control.getY() + 2, run.control.getZ() + 0.5);
			stand.setNoGravity(true);
			require(level.addFreshEntity(stand), "could not add fixture armor stand");
			run.stand = stand;
			level.scheduleTick(run.fluid, Fluids.WATER, FLUID_DELAY);
			run.armedTicking = ticking;
			level.scheduleTick(run.primary, Blocks.REDSTONE_LAMP, PRIMARY_DELAY);
			level.scheduleTick(run.control, Blocks.REDSTONE_LAMP, CONTROL_DELAY);
			System.out.println("COWORLD_NATIVE_CAPTURE armed at gameTime " + run.armedAt + " entityTicking " + ticking
				+ " after " + run.waited + " ticks; primary due " + (run.armedAt + PRIMARY_DELAY)
				+ " control due " + (run.armedAt + CONTROL_DELAY));
		}
		run.startLevelTick = level.getGameTime();
		run.startServerTick = level.getServer().getTickCount();
		run.startPending = lit(level, run.primary) && scheduled(level, run.primary);
	}

	private static void endLevelTick(ServerLevel level) {
		Run run = active;
		if (run == null || run.test.getLevel() != level || run.armedAt < 0) return;
		require(level.getServer().isSameThread() && !level.isHandlingTick(), "not at the expected level tick tail");
		long now = level.getGameTime();
		long serverTick = level.getServer().getTickCount();
		long due = run.armedAt + PRIMARY_DELAY;
		require(lit(level, run.control) && scheduled(level, run.control), "not-yet-due control changed");
		if (now == due - 1) {
			require(run.beforeServerTick < 0, "duplicate before capture");
			require(lit(level, run.primary) && scheduled(level, run.primary), "missing pending primary lamp at tail");
			run.beforeServerTick = serverTick;
			writeCapture("before", level, run, -1, -1);
		} else if (now == due) {
			require(run.startServerTick == serverTick && run.startPending,
				"the consuming tick did not start inside the same server tick with the primary still queued");
			require(!lit(level, run.primary) && !scheduled(level, run.primary), "primary native tick was not consumed");
			writeCapture("after", level, run, run.startServerTick, run.startLevelTick);
			active = null;
			System.out.println("COWORLD_NATIVE_CAPTURE two consecutive real ServerLevel tails verified");
			run.test.succeed();
		} else if (now > due) {
			throw new AssertionError("fixture missed the exact native due tick");
		}
	}

	private static boolean ticking(ServerLevel level, BlockPos pos) {
		return level.isPositionTickingWithEntitiesLoaded(pos.asLong());
	}

	private static boolean lit(ServerLevel level, BlockPos pos) {
		var state = level.getBlockState(pos);
		require(state.is(Blocks.REDSTONE_LAMP), "fixture block replaced");
		return state.getValue(RedstoneLampBlock.LIT);
	}

	private static boolean scheduled(ServerLevel level, BlockPos pos) {
		return level.getBlockTicks().hasScheduledTick(pos, Blocks.REDSTONE_LAMP);
	}

	private static void writeCapture(String file, ServerLevel level, Run run, long dueStartServerTick, long dueStartLevelTick) {
		LevelChunk chunk = level.getChunkAt(run.primary);
		require(chunk.getPos().equals(level.getChunkAt(run.control).getPos()), "control is not in the captured chunk");
		long tick = level.getGameTime();
		var entities = new ArrayList<Entity>();
		for (Entity entity : level.getAllEntities()) {
			if (entity.chunkPosition().equals(chunk.getPos())) entities.add(entity);
		}
		require(entities.size() == 1 && entities.getFirst() == run.stand
			&& !run.stand.isPassenger() && !run.stand.isVehicle(), "unexpected fixture entity membership");
		if (run.partition == null) {
			run.partition = new RngCapture.Partitions();
			try {
				ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
				throw new AssertionError("capture accepted a missing fixture partition");
			} catch (IllegalStateException missing) {
				require("missing chunk random partition".equals(missing.getMessage()), "unexpected decline " + missing);
			}
			run.partition.install(chunk.getPos(), new RngCapture.PartitionState(
				new RngCapture.State(RngCapture.State.LEGACY, 41, false, -0.0), -17));
		}
		byte[] fullCapture = ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
		verifyRootAndDetachedTicks(fullCapture, level, chunk, run, tick);
		var writer = new CanonicalWriter().rootCompound()
			.putLong("level_tick", tick).putLong("server_tick", level.getServer().getTickCount())
			.putLong("due_start_server_tick", dueStartServerTick).putLong("due_start_level_tick", dueStartLevelTick)
			.putInt("primary_ticking", run.armedTicking ? 1 : 0)
			.putInt("chunk_x", chunk.getPos().x()).putInt("chunk_z", chunk.getPos().z())
			.putInt("min_y", chunk.getMinY()).putInt("sections", chunk.getSections().length)
			.putString("dimension", level.dimension().identifier().toString())
			.putString("stand_uuid", run.stand.getUUID().toString());
		writePos(writer, "chest", run.chest, 0);
		writePos(writer, "fluid", run.fluid, run.armedAt + FLUID_DELAY);
		writePos(writer, "primary", run.primary, run.armedAt + PRIMARY_DELAY);
		writePos(writer, "control", run.control, run.armedAt + CONTROL_DELAY);
		BlockCapture.capture(chunk, writer);
		ScheduledTickCapture.captureBlockTicks(chunk, tick, writer);
		byte[] capture = writer.end().toByteArray();
		Path directory = Path.of(Objects.requireNonNull(System.getenv("COWORLD_CAPTURE_DIR"), "missing fixture output directory"));
		try {
			Files.write(directory.resolve(file + ".canonical"), capture, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
			Files.write(directory.resolve(file + ".full.canonical"), fullCapture,
				StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
	}

	private static void verifyRootAndDetachedTicks(byte[] canonical, ServerLevel level, LevelChunk chunk,
			Run run, long tick) {
		var root = byteIdenticalRoot(canonical, level.dimension().identifier(), chunk.getPos());
		var rows = root.getList("blocks").orElseThrow();
		if (tick == run.armedAt + PRIMARY_DELAY - 1) {
			try {
				BlockSnapshotRestore.stage(rows, LevelHeightAccessor.create(level.getMinY() + 16, level.getHeight()));
				throw new AssertionError("restore accepted shifted-Y destination at identical height");
			} catch (IllegalArgumentException shifted) {
				require("invalid snapshot block row 0".equals(shifted.getMessage()), "unexpected shifted-Y decline " + shifted);
			}
			System.out.println("COWORLD_NATIVE_BLOCK_STAGE rejected shifted-Y destination");
		}
		var biomeRows = root.getCompound("extra").orElseThrow().getList("biomes").orElseThrow();
		var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
		var staged = ChunkSectionRestore.stage(rows, biomeRows, level, biomes);
		var live = chunk.getSections();
		var atMarkerSection = staged.get(level.getSectionIndex(run.axisMarker.getY()));
		require(atMarkerSection.getBlockState(5, 7, 12).is(Blocks.GOLD_BLOCK), "asymmetric gold marker moved");
		require(!atMarkerSection.getBlockState(12, 7, 5).is(Blocks.GOLD_BLOCK), "axes swapped on asymmetric gold marker");
		require(atMarkerSection.getNoiseBiome(1, 2, 3) == biomes.getOrThrow(Biomes.DESERT)
			&& atMarkerSection.getNoiseBiome(3, 2, 1) == biomes.getOrThrow(Biomes.PLAINS), "asymmetric holder moved");
		var above = staged.get(level.getSectionIndex(run.axisMarker.getY()) + 1);
		require(above.getNoiseBiome(3, 0, 2) == biomes.getOrThrow(Biomes.PLAINS)
			&& above.getNoiseBiome(2, 0, 3) == biomes.getOrThrow(Biomes.DESERT), "asymmetric upper holder moved");
		require(above.getNoiseBiome(0, 0, 0) != atMarkerSection.getNoiseBiome(0, 0, 0), "adjacent rows lost distinct backgrounds");
		var atChestSection = staged.get(level.getSectionIndex(run.chest.getY()));
		require(atChestSection.hasFluid() && atChestSection.getFluidState(run.chest.getX() & 15,
			run.chest.getY() & 15, run.chest.getZ() & 15).isSourceOfType(Fluids.WATER), "waterlogged chest lost its fluid");
		require(staged.size() == live.length, "restored section count mismatch");
		for (int section = 0; section < live.length; section++) {
			var restored = staged.get(section);
			var source = live[section];
			require(restored != source && restored.hasOnlyAir() == source.hasOnlyAir()
				&& restored.hasFluid() == source.hasFluid()
				&& restored.isRandomlyTickingBlocks() == source.isRandomlyTickingBlocks()
				&& restored.isRandomlyTickingFluids() == source.isRandomlyTickingFluids(), "native section counters diverge");
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						require(restored.getBlockState(x, y, z) == source.getBlockState(x, y, z),
							"restored block palette cell differs from native chunk");
					}
				}
			}
			for (int y = 0; y < 4; y++) {
				for (int z = 0; z < 4; z++) {
					for (int x = 0; x < 4; x++) {
						require(restored.getNoiseBiome(x, y, z) == source.getNoiseBiome(x, y, z),
							"restored quart holder differs from native chunk");
					}
				}
			}
		}
		System.out.println("COWORLD_NATIVE_SECTION_STAGE matched " + (live.length * 4096) + " blocks and "
			+ (live.length * 64) + " biome cells, flag parity and asymmetric live holders at gameTime " + tick);
		ListTag blocks = root.getList("block_ticks").orElseThrow();
		var restoredBlocks = ScheduledTickCapture.restoreBlockTicks(chunk.getPos(), blocks);
		require(restoredBlocks.hasScheduledTick(run.primary, Blocks.REDSTONE_LAMP) == scheduled(level, run.primary),
			"restored primary lamp queue membership diverged");
		require(restoredBlocks.hasScheduledTick(run.control, Blocks.REDSTONE_LAMP), "restored control tick missing");
		compareRestoredTicks(blocks, restoredBlocks, block -> BuiltInRegistries.BLOCK.getKey(block));

		ListTag fluids = root.getList("fluid_ticks").orElseThrow();
		var restoredFluids = ScheduledTickCapture.restoreFluidTicks(chunk.getPos(), fluids);
		require(restoredFluids.hasScheduledTick(run.fluid, Fluids.WATER), "restored future fluid tick missing");
		compareRestoredTicks(fluids, restoredFluids, fluid -> BuiltInRegistries.FLUID.getKey(fluid));
		System.out.println("COWORLD_NATIVE_DECODE_ROOT byte-identical at gameTime " + tick
			+ "; detached scheduled ticks restored and drained: block " + blocks.size() + ", fluid " + fluids.size());
	}

	private static void verifyPriorRoot(String phase, boolean primaryExpected, ServerLevel target) {
		Path prior = Path.of(Objects.requireNonNull(System.getenv("COWORLD_PRIOR_ROOT_DIR"), "missing prior root dir"));
		var position = new ChunkPos(12411, 421364);
		byte[] canonical;
		try {
			canonical = Files.readAllBytes(prior.resolve(phase + ".full.canonical"));
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
		var root = byteIdenticalRoot(canonical, Identifier.withDefaultNamespace("overworld"), position);
		var staged = ChunkSectionRestore.stage(root.getList("blocks").orElseThrow(),
			root.getCompound("extra").orElseThrow().getList("biomes").orElseThrow(),
			LevelHeightAccessor.create(-64, 384), target.registryAccess().lookupOrThrow(Registries.BIOME));
		require(staged.size() == 24, "prior restored section count mismatch");
		var lamp = Blocks.REDSTONE_LAMP.defaultBlockState();
		// Original fixture witnesses: x low bits 0/2, z low bits 11, world Y 8 is section 4 local Y 8.
		require(staged.get(4).getBlockState(0, 8, 11) == lamp.setValue(RedstoneLampBlock.LIT, primaryExpected),
			"prior restored primary lamp state mismatch");
		require(staged.get(4).getBlockState(2, 8, 11) == lamp.setValue(RedstoneLampBlock.LIT, true),
			"prior restored control lamp state mismatch");
		System.out.println("COWORLD_PRIOR_BLOCK_STAGE " + phase + " native palettes and lamp states verified");
		var blocks = root.getList("block_ticks").orElseThrow();
		var restoredBlocks = ScheduledTickCapture.restoreBlockTicks(position, blocks);
		require(restoredBlocks.hasScheduledTick(new BlockPos(198576, 8, 6741835), Blocks.REDSTONE_LAMP)
			== primaryExpected, "prior restored primary tick mismatch");
		require(restoredBlocks.hasScheduledTick(new BlockPos(198578, 8, 6741835), Blocks.REDSTONE_LAMP),
			"prior restored future control missing");
		compareRestoredTicks(blocks, restoredBlocks, block -> BuiltInRegistries.BLOCK.getKey(block));
		var fluids = root.getList("fluid_ticks").orElseThrow();
		var restoredFluids = ScheduledTickCapture.restoreFluidTicks(position, fluids);
		require(restoredFluids.hasScheduledTick(new BlockPos(198578, 11, 6741835), Fluids.WATER),
			"prior restored future fluid tick missing");
		compareRestoredTicks(fluids, restoredFluids, fluid -> BuiltInRegistries.FLUID.getKey(fluid));
		System.out.println("COWORLD_PRIOR_ROOT " + phase + " byte-identical; detached block " + blocks.size()
			+ ", fluid " + fluids.size());
	}

	private static CompoundTag byteIdenticalRoot(byte[] input, Identifier dimension, ChunkPos position) {
		var root = SnapshotAdapter.decodeRoot(input, LIMITS, dimension, position);
		var reencoded = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, reencoded);
		require(Arrays.equals(input, reencoded.end().toByteArray()), "native root bytes changed after decoding");
		return root;
	}

	private static <T> void compareRestoredTicks(ListTag expected, LevelChunkTicks<T> restored,
			Function<T, Identifier> registryKey) {
		require(restored.count() == expected.size(), "restored queue count mismatch");
		for (var node : expected) {
			var row = (CompoundTag) node;
			var actual = Objects.requireNonNull(restored.poll(), "restored tick missing");
			require(registryKey.apply(actual.type()).toString().equals(row.getString("target").orElseThrow())
				&& actual.pos().getX() == row.getInt("x").orElseThrow()
				&& actual.pos().getY() == row.getInt("y").orElseThrow()
				&& actual.pos().getZ() == row.getInt("z").orElseThrow()
				&& actual.triggerTick() == row.getLong("due_tick").orElseThrow()
				&& actual.priority().getValue() == row.getInt("priority").orElseThrow()
				&& actual.subTickOrder() == row.getLong("order").orElseThrow(), "restored queue state or order mismatch");
		}
		require(restored.poll() == null, "unexpected restored tick");
	}

	private static void writePos(CanonicalWriter writer, String key, BlockPos pos, long due) {
		writer.beginCompound(key).putInt("x", pos.getX()).putInt("y", pos.getY()).putInt("z", pos.getZ())
			.putLong("due_tick", due).end();
	}

	private static void require(boolean condition, String detail) {
		if (!condition) throw new AssertionError(detail);
	}

	private static final class Run {
		final GameTestHelper test;
		final BlockPos primary;
		final BlockPos control;
		final BlockPos chest;
		final BlockPos axisMarker;
		final BlockPos fluid;
		Entity stand;
		RngCapture.Partitions partition;
		boolean forced;
		boolean armedTicking;
		int waited;
		long armedAt = -1;
		long beforeServerTick = -1;
		long startLevelTick = -1;
		long startServerTick = -1;
		boolean startPending;

		Run(GameTestHelper test, BlockPos primary, BlockPos control) {
			this.test = test;
			this.primary = primary;
			this.control = control;
			this.chest = primary.above();
			this.axisMarker = new BlockPos(Math.floorDiv(primary.getX(), 16) * 16 + 5, 7,
				Math.floorDiv(primary.getZ(), 16) * 16 + 12);
			this.fluid = control.above(3);
		}
	}
}
