package gladiatorsarius.coworld.validation;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

import gladiatorsarius.coworld.common.hash.BlockCapture;
import gladiatorsarius.coworld.common.hash.BlockSnapshotRestore;
import gladiatorsarius.coworld.common.hash.ChunkSectionRestore;
import gladiatorsarius.coworld.common.hash.ChunkLightRestore;
import gladiatorsarius.coworld.common.hash.ChunkHeightmapRestore;
import gladiatorsarius.coworld.common.hash.ChunkBlockEntityRestore;
import gladiatorsarius.coworld.common.hash.ChunkTerrainRestore;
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
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.ticks.LevelChunkTicks;

/**
 * Validation fixture only. It drives the production capture classes from real
 * {@code ServerLevel} tick tails in a disposable game-test world. Production code does not reference
 * this class. Its partition is fixture data, not an authoritative partition or live RNG routing.
 * The restored native sections, light layers, packed heightmaps, block entities and tick containers remain detached. Nothing here installs a chunk.
 */
public final class NativeChunkCaptureTest implements ModInitializer {
	private static final int PRIMARY_DELAY = 30;
	private static final int CONTROL_DELAY = 40;
	private static final int FLUID_DELAY = 60;
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 64, 1_500_000);
	private static volatile Run active;

	@Override
	public void onInitialize() {
		ServerTickEvents.START_LEVEL_TICK.register(NativeChunkCaptureTest::startLevelTick);
		ServerTickEvents.END_LEVEL_TICK.register(NativeChunkCaptureTest::endLevelTick);
	}

	@GameTest(maxTicks = 400, required = true)
	public void recordsNativeBlocksAndPendingTicks(GameTestHelper test) {
		require(active == null, "fixture already active");
		require(SnapshotAdapter.load().isPresent(), "production snapshot adapter unavailable");
		verifyPriorRoot("before", true, test.getLevel());
		verifyPriorRoot("after", false, test.getLevel());
		verifyPriorLight("before", test.getLevel());
		verifyPriorLight("after", test.getLevel());
		verifyLightEngineBoundaries(test.getLevel());
		// Capture a separate native chunk, outside the GameTest structure and its metadata block entities.
		BlockPos primary = test.absolutePos(new BlockPos(3, 2, 3)).offset(48, 0, 0);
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
			if (!loaded) return;
			require(level.getChunkAt(run.primary).getBlockEntitiesPos().isEmpty(), "fixture source has unrelated block entities");
			var lit = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true);
			require(level.setBlock(run.primary, lit, Block.UPDATE_CLIENTS), "could not set the primary fixture lamp");
			require(level.setBlock(run.control, lit, Block.UPDATE_CLIENTS), "could not set the control fixture lamp");
			require(!level.hasNeighborSignal(run.primary) && !level.hasNeighborSignal(run.control), "fixture lamps have power");
			run.armedAt = level.getGameTime();
			require(level.setBlock(run.axisMarker, Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS),
				"could not place asymmetric fixture block");
			require(level.setBlock(run.chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.WATERLOGGED, true), Block.UPDATE_CLIENTS),
				"could not place fixture chest");
			var chest = (ChestBlockEntity) level.getBlockEntity(run.chest);
			require(chest != null, "fixture did not create a live chest");
			var namedChest = new ItemStack(Items.CHEST);
			namedChest.set(DataComponents.CUSTOM_NAME, Component.literal("CoWorld fixture chest"));
			chest.applyComponentsFromItemStack(namedChest);
			chest.setItem(4, new ItemStack(Items.DIAMOND, 3));
			chest.setItem(19, new ItemStack(Items.COPPER_INGOT, 2));
			var chunk = level.getChunkAt(run.primary);
			run.secondChest = new BlockPos(chunk.getPos().getMinBlockX() + 8, run.chest.getY() + 12, chunk.getPos().getMinBlockZ() + 6);
			require(level.setBlock(run.secondChest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS),
				"could not create a second independent fixture chest");
			require(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 4, 13) < 63
				&& chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 13, 4) < 63, "fixture height marker would not be asymmetric");
			var heightMarker = new BlockPos(chunk.getPos().getMinBlockX() + 4, 63, chunk.getPos().getMinBlockZ() + 13);
			require(level.setBlock(heightMarker, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS),
				"could not place asymmetric height marker");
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
		if (run.beforeServerTick >= 0) {
			require(lit(level, run.primary) && scheduled(level, run.primary), "fixture primary not ready at second head");
			var unlit = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, false);
			require(level.setBlock(run.primary, unlit, Block.UPDATE_CLIENTS), "could not set the second tail lamp witness");
		}
	}

	private static void endLevelTick(ServerLevel level) {
		Run run = active;
		if (run == null || run.test.getLevel() != level || run.armedAt < 0) return;
		require(level.getServer().isSameThread() && !level.isHandlingTick(), "not at the expected level tick tail");
		long now = level.getGameTime();
		long serverTick = level.getServer().getTickCount();
		long secondTail = run.armedAt + 2;
		require(lit(level, run.control) && scheduled(level, run.control), "not-yet-due control changed");
		if (now == secondTail - 1) {
			require(run.beforeServerTick < 0, "duplicate before capture");
			require(lit(level, run.primary) && scheduled(level, run.primary), "missing pending primary lamp at tail");
			run.beforeServerTick = serverTick;
			writeCapture("before", level, run, -1, -1);
		} else if (now == secondTail) {
			require(run.startServerTick == serverTick && run.beforeServerTick + 1 == serverTick, "not the consecutive fixture tail");
			require(!lit(level, run.primary) && scheduled(level, run.primary), "second tail lost its lamp or future block tick witness");
			writeCapture("after", level, run, run.startServerTick, run.startLevelTick);
			active = null;
			System.out.println("COWORLD_NATIVE_CAPTURE two consecutive real ServerLevel tails verified");
			run.test.succeed();
		} else if (now > secondTail) {
			throw new AssertionError("fixture missed the consecutive native tail");
		}
	}

	private static boolean ticking(ServerLevel level, BlockPos pos) {
		return level.isPositionTickingWithEntitiesLoaded(ChunkPos.pack(pos));
	}

	private static boolean lit(ServerLevel level, BlockPos pos) {
		var state = level.getBlockState(pos);
		require(state.is(Blocks.REDSTONE_LAMP), "fixture block replaced");
		return state.getValue(RedstoneLampBlock.LIT);
	}

	private static boolean scheduled(ServerLevel level, BlockPos pos) {
		return level.getBlockTicks().hasScheduledTick(pos, Blocks.REDSTONE_LAMP);
	}

	private static void writeCapture(String file, ServerLevel level, Run run, long secondStartServerTick, long secondStartLevelTick) {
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
			.putLong("second_start_server_tick", secondStartServerTick).putLong("second_start_level_tick", secondStartLevelTick)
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
		verifyLight(root, level, "fresh " + tick);
		verifyHeightmaps(root, chunk, tick);
		verifyTerrainShell(root, level, chunk, tick);
		var rows = root.getList("blocks").orElseThrow();
		if (tick == run.armedAt + 1) {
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
		verifyDetachedChest(root, staged, level, chunk, run, tick);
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

	private static void verifyPriorLight(String phase, ServerLevel target) {
		var prior = Path.of(Objects.requireNonNull(System.getenv("COWORLD_PRIOR_SECTION_ROOT_DIR")));
		try {
			byte[] source = Files.readAllBytes(prior.resolve(phase + ".full.canonical"));
			// Fixed envelope from the digest-verified hosted #32 fixture.
			var root = byteIdenticalRoot(source, Identifier.withDefaultNamespace("overworld"), new ChunkPos(60467, -480983));
			verifyLight(root, target, "recorded " + phase);
			var recorded = ChunkHeightmapRestore.stage(root.getCompound("extra").orElseThrow()
				.getList("heightmaps").orElseThrow(), LevelHeightAccessor.create(-64, 384));
			require(recorded.size() == 4 && recorded.stream().allMatch(layer -> layer.cells().getRaw().length == 37
				&& layer.cells().getSize() == 256), "recorded heightmap shape changed");
			System.out.println("COWORLD_NATIVE_HEIGHTMAP_STAGE recorded " + phase + " four native types and 37 words each");
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
	}

	private static void verifyLight(CompoundTag root, ServerLevel target, String label) {
		var engine = target.getLightEngine();
		var rows = root.getCompound("extra").orElseThrow().getList("light").orElseThrow();
		var staged = ChunkLightRestore.stage(rows, engine);
		require(staged.size() == rows.size() && !staged.isEmpty()
			&& staged.size() < engine.getLightSectionCount() * 2, "missing light turned into zero layers");
		boolean block = false;
		boolean sky = false;
		boolean padding = false;
		boolean nonUniform = false;
		boolean includedZero = false;
		for (int i = 0; i < rows.size(); i++) {
			var row = rows.getCompound(i).orElseThrow();
			var light = staged.get(i);
			var expected = row.getByteArray("data").orElseThrow();
			int nativeY = row.getInt("y").orElseThrow();
			var nativeLayer = "block".equals(row.getString("layer").orElseThrow()) ? LightLayer.BLOCK : LightLayer.SKY;
			require(light.sectionY() * 16 == nativeY && light.light() == nativeLayer
				&& Arrays.equals(expected, light.data().getData()), "staged light identity differs from capture");
			block |= nativeLayer == LightLayer.BLOCK;
			sky |= nativeLayer == LightLayer.SKY;
			padding |= nativeY < target.getMinY() || nativeY > target.getMaxY();
			boolean allZero = true;
			for (int cell = 0; cell < 4096; cell++) {
				int raw = expected[cell >>> 1] & 0xff;
				int nibble = (raw >>> ((cell & 1) * 4)) & 15;
				require(light.data().get(cell & 15, cell >>> 8, (cell >>> 4) & 15) == nibble,
					"staged light nibble moved");
				nonUniform |= nibble != (expected[0] & 15);
				allZero &= nibble == 0;
			}
			includedZero |= allZero;
		}
		require(block && sky && padding && includedZero, "fixture must include block, sky, padding and a present zero layer");
		if (label.startsWith("recorded ")) require(nonUniform, "recorded light must include non-uniform data");
		System.out.println("COWORLD_NATIVE_LIGHT_STAGE " + label + " present " + staged.size()
			+ " layers; block, sky, padding, omitted layers and all " + (4096 * staged.size()) + " nibbles verified");
	}

	private static void verifyLightEngineBoundaries(ServerLevel target) {
		var engine = new LevelLightEngine(new LightChunkGetter() {
			@Override
			public LightChunk getChunkForLighting(int x, int z) {
				throw new AssertionError("light staging looked up a live chunk");
			}

			@Override
			public ServerLevel getLevel() {
				return target;
			}
		}, true, false) {
			@Override
			public void queueSectionData(LightLayer layer, SectionPos section, DataLayer data) {
				throw new AssertionError("light staging queued destination data");
			}
		};
		int min = target.getLightEngine().getMinLightSection();
		int maxExclusive = target.getLightEngine().getMaxLightSection();
		require(engine.getMinLightSection() == min && engine.getMaxLightSection() == maxExclusive
			&& min == target.getMinSectionY() - 1 && maxExclusive == target.getMaxSectionY() + 2,
			"unexpected native light padding");
		var edges = lightRow(min, "block");
		edges.add(lightRow(maxExclusive - 1, "block").getFirst());
		var staged = ChunkLightRestore.stage(edges, engine);
		require(staged.size() == 2 && staged.getFirst().sectionY() == min
			&& staged.getLast().sectionY() == maxExclusive - 1
			&& staged.stream().allMatch(layer -> layer.light() == LightLayer.BLOCK && layer.data().get(5, 7, 12) == 0),
			"padding endpoint lost or absent layers replaced with zero data");
		for (ListTag refused : List.of(lightRow(min - 1, "block"), lightRow(maxExclusive, "block"), lightRow(min, "sky"))) {
			try {
				ChunkLightRestore.stage(refused, engine);
				throw new AssertionError("staging accepted unsupported layer or outside padding");
			} catch (IllegalArgumentException expected) {
				require("snapshot light row outside destination support".equals(expected.getMessage()), "wrong decline " + expected);
			}
		}
		require(!engine.hasLightWork(), "light staging created pending work");
		System.out.println("COWORLD_NATIVE_LIGHT_STAGE actual padded endpoints and permitted kinds verified; no queued work");
	}

	private static ListTag lightRow(int section, String kind) {
		var row = new CompoundTag();
		row.putInt("y", section * 16);
		row.putString("layer", kind);
		row.putByteArray("data", new byte[DataLayer.SIZE]);
		var result = new ListTag();
		result.add(row);
		return result;
	}

	private static void verifyHeightmaps(CompoundTag root, LevelChunk chunk, long tick) {
		var rows = root.getCompound("extra").orElseThrow().getList("heightmaps").orElseThrow();
		var staged = ChunkHeightmapRestore.stage(rows, chunk);
		var nativeMaps = chunk.getHeightmaps();
		require(staged.size() == nativeMaps.size() && !staged.isEmpty(), "stage added or dropped native types");
		require(!chunk.hasPrimedHeightmap(Heightmap.Types.WORLD_SURFACE_WG)
			&& staged.stream().noneMatch(layer -> layer.type() == Heightmap.Types.WORLD_SURFACE_WG), "omitted generation map was primed");
		boolean sawAsymmetric = false;
		for (var layer : staged) {
			var actual = nativeMaps.stream().filter(entry -> entry.getKey() == layer.type()).findFirst().orElseThrow().getValue();
			require(Arrays.equals(layer.cells().getRaw(), actual.getRawData()), "staged words differ from native heightmap");
			for (int z = 0; z < 16; z++) {
				for (int x = 0; x < 16; x++) {
					require(layer.cells().get(z * 16 + x) + chunk.getMinY() == actual.getFirstAvailable(x, z),
						"staged column differs from native height");
				}
			}
			if (layer.type() == Heightmap.Types.WORLD_SURFACE) {
				require(layer.cells().get(13 * 16 + 4) + chunk.getMinY() == 64
					&& layer.cells().get(4 * 16 + 13) + chunk.getMinY() < 64, "height marker moved or was clamped");
				sawAsymmetric = true;
			}
		}
		require(sawAsymmetric, "missing world surface heightmap");
		System.out.println("COWORLD_NATIVE_HEIGHTMAP_STAGE fresh " + tick + " matched exact words and "
			+ (256 * staged.size()) + " columns against native maps; asymmetric marker and omitted map verified");
	}

	private static void verifyDetachedChest(CompoundTag root, List<LevelChunkSection> terrain, ServerLevel level,
			LevelChunk chunk, Run run, long tick) {
		// The captured root includes GameTest scaffolding. This witness covers only the two real chest rows.
		var blockEntities = new ListTag();
		for (var node : root.getList("block_entities").orElseThrow()) {
			var row = (CompoundTag) node;
			var position = new BlockPos(row.getInt("x").orElseThrow(), row.getInt("y").orElseThrow(), row.getInt("z").orElseThrow());
			if (position.equals(run.chest) || position.equals(run.secondChest)) blockEntities.add(row);
		}
		var staged = ChunkBlockEntityRestore.stage(blockEntities, terrain, chunk.getPos(), level, level.registryAccess());
		require(staged.size() == 2 && staged.getFirst() instanceof ChestBlockEntity
			&& staged.getLast() instanceof ChestBlockEntity && staged.getLast().getBlockPos().equals(run.secondChest)
			&& staged.getLast().getLevel() == null, "wrong staged block entity set");
		var restored = (ChestBlockEntity) staged.getFirst();
		var source = (ChestBlockEntity) chunk.getBlockEntity(run.chest);
		require(source != null && restored != source && restored.getLevel() == null && !restored.isRemoved()
			&& restored.getBlockPos().equals(run.chest) && restored.getBlockState() == source.getBlockState(),
			"restored chest was not detached at the exact native state and position");
		require(restored.getCustomName() != null && "CoWorld fixture chest".equals(restored.getCustomName().getString())
			&& restored.getItem(4).getItem() == Items.DIAMOND && restored.getItem(4).getCount() == 3
			&& restored.getItem(19).getItem() == Items.COPPER_INGOT && restored.getItem(19).getCount() == 2,
			"saved fixture chest content changed");
		for (int slot = 0; slot < restored.getContainerSize(); slot++) {
			require(ItemStack.matches(restored.getItem(slot), source.getItem(slot)), "restored chest inventory differs from live source");
		}
		var malformed = blockEntities.copy();
		malformed.getCompound(0).orElseThrow().getCompound("data").orElseThrow().putString("unexpected_fixture_key", "no default");
		try {
			ChunkBlockEntityRestore.stage(malformed, terrain, chunk.getPos(), level, level.registryAccess());
			throw new AssertionError("block entity staging allowed dropped data");
		} catch (IllegalArgumentException expected) {
			require("snapshot block entity data changed on native round trip".equals(expected.getMessage()), "wrong decline " + expected);
		}
		var invalidName = blockEntities.copy();
		invalidName.getCompound(0).orElseThrow().getCompound("data").orElseThrow().putIntArray("CustomName", new int[] {1, 2});
		try {
			ChunkBlockEntityRestore.stage(invalidName, terrain, chunk.getPos(), level, level.registryAccess());
			throw new AssertionError("block entity staging ignored a native load problem");
		} catch (IllegalArgumentException expected) {
			require("could not read detached snapshot block entity data".equals(expected.getMessage()), "wrong decline " + expected);
		}
		var reversed = new ListTag();
		reversed.add(blockEntities.getLast());
		reversed.add(blockEntities.getFirst());
		try {
			ChunkBlockEntityRestore.stage(reversed, terrain, chunk.getPos(), level, level.registryAccess());
			throw new AssertionError("block entity staging accepted distinct out-of-order positions");
		} catch (IllegalArgumentException expected) {
			require("outside, duplicate or unordered snapshot block entity position".equals(expected.getMessage()), "wrong decline " + expected);
		}
		System.out.println("COWORLD_NATIVE_BLOCK_ENTITY_STAGE fresh " + tick
			+ " verified detached named chest, all inventory slots, native load problem and distinct out-of-order refusal");
	}

	private static void verifyTerrainShell(CompoundTag root, ServerLevel level, LevelChunk source, long tick) {
		var position = source.getPos();
		var extra = root.getCompound("extra").orElseThrow();
		var entityPositions = Set.copyOf(source.getBlockEntitiesPos());
		var originalBlockTicks = level.getBlockTicks().count();
		var originalFluidTicks = level.getFluidTicks().count();
		var staged = ChunkTerrainRestore.stage(root, level, position);
		var shell = staged.chunk();
		require(shell != source && shell.getLevel() == level && shell.getPos().equals(position)
			&& shell.getInhabitedTime() == extra.getLong("inhabited_time").orElseThrow()
			&& staged.capturedLightCorrect() == (extra.getByte("light_correct").orElseThrow() == 1)
			&& !shell.isLightCorrect(), "terrain shell identity, metadata or light correctness boundary changed");
		require(shell.getBlockEntitiesPos().isEmpty() && staged.blockEntities().size() == 2
			&& staged.blockEntities().stream().allMatch(entity -> entity.getLevel() == null), "block entities bound inside terrain shell");
		require(staged.light().size() == extra.getList("light").orElseThrow().size(), "terrain shell dropped detached light layers");
		var writer = new CanonicalWriter().rootCompound();
		BlockCapture.capture(shell, writer);
		ScheduledTickCapture.captureBlockTicks(shell, tick, writer);
		ScheduledTickCapture.captureFluidTicks(shell, tick, writer);
		var encoded = CanonicalReader.decodeRoot(writer.end().toByteArray(), LIMITS);
		for (String key : List.of("blocks", "block_ticks", "fluid_ticks")) {
			require(root.get(key).equals(encoded.get(key)), "native terrain shell recapture differs: " + key);
		}
		var original = source.getSections();
		var copy = shell.getSections();
		require(original.length == copy.length && original != copy, "terrain shell lost or shares its section array");
		for (int section = 0; section < original.length; section++) {
			require(original[section] != copy[section], "terrain shell shares a native section");
			for (int y = 0; y < 4; y++) for (int z = 0; z < 4; z++) for (int x = 0; x < 4; x++) {
				require(original[section].getNoiseBiome(x, y, z) == copy[section].getNoiseBiome(x, y, z),
					"terrain shell biome differs from native source");
			}
		}
		var maps = shell.getHeightmaps();
		require(maps.size() == source.getHeightmaps().size(), "shell added or lost map types");
		for (var entry : source.getHeightmaps()) {
			var actual = maps.stream().filter(row -> row.getKey() == entry.getKey()).findFirst().orElseThrow().getValue();
			require(Arrays.equals(actual.getRawData(), entry.getValue().getRawData()), "map words differ in terrain shell");
		}
		require(level.getChunkSource().getChunkNow(position.x(), position.z()) == source
			&& shell.getBlockTicks() != source.getBlockTicks() && shell.getFluidTicks() != source.getFluidTicks()
			&& level.getBlockTicks().count() == originalBlockTicks && level.getFluidTicks().count() == originalFluidTicks
			&& source.getBlockEntitiesPos().equals(entityPositions),
			"terrain shell replaced the live chunk or shares live queues");
		try {
			ChunkTerrainRestore.stage(root, level, new ChunkPos(position.x() + 1, position.z()));
			throw new AssertionError("terrain shell accepted a different expected chunk");
		} catch (IllegalArgumentException expected) {
			require("snapshot envelope mismatch".equals(expected.getMessage()), "wrong decline " + expected);
		}
		System.out.println("COWORLD_NATIVE_TERRAIN_SHELL fresh " + tick + " recaptured exact blocks and native queues, "
			+ "matched sections and packed maps, kept detached layers and chests, original chunk still loaded");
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
		BlockPos secondChest;
		Entity stand;
		RngCapture.Partitions partition;
		boolean forced;
		boolean armedTicking;
		int waited;
		long armedAt = -1;
		long beforeServerTick = -1;
		long startLevelTick = -1;
		long startServerTick = -1;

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
