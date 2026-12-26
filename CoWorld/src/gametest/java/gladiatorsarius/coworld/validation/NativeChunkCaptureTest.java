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
import java.util.UUID;
import java.util.function.Function;

import gladiatorsarius.coworld.common.hash.BlockCapture;
import gladiatorsarius.coworld.common.hash.BlockEntityCapture;
import gladiatorsarius.coworld.common.hash.ChestInventoryRestore;
import gladiatorsarius.coworld.common.hash.BlockEventCapture;
import gladiatorsarius.coworld.common.hash.BlockSnapshotRestore;
import gladiatorsarius.coworld.common.hash.ChunkSectionRestore;
import gladiatorsarius.coworld.common.hash.ChunkLightRestore;
import gladiatorsarius.coworld.common.hash.ChunkHeightmapRestore;
import gladiatorsarius.coworld.common.hash.ChunkBlockEntityRestore;
import gladiatorsarius.coworld.common.hash.SnapshotArmorStandRestore;
import gladiatorsarius.coworld.common.hash.SnapshotEntityGraph;
import gladiatorsarius.coworld.common.hash.SnapshotEnvelopeBatch;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.common.hash.CanonicalNbt;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.CanonicalWriter;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.NativeScheduledQueueRestore;
import gladiatorsarius.coworld.common.hash.ExtraCapture;
import gladiatorsarius.coworld.common.hash.ScheduledTickCapture;
import gladiatorsarius.coworld.validation.mixin.BlockEventQueueAccess;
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
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.inventory.ChestMenu;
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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.ticks.LevelChunkTicks;

/**
 * Validation fixture only. It drives the production capture classes from real
 * {@code ServerLevel} tick tails in a disposable game-test world. Production code does not reference
 * this class. Its partition is fixture data, not an authoritative partition or live RNG routing.
 * The restored native sections, light layers, packed heightmaps, block entities and tick containers remain detached. Nothing here installs a chunk.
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
		verifyPriorLight("before", test.getLevel());
		verifyPriorLight("after", test.getLevel());
		verifyLightEngineBoundaries(test.getLevel());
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
			ArmorStand stand = Objects.requireNonNull(EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND));
			stand.setPos(run.control.getX() + 0.5, run.control.getY() + 2, run.control.getZ() + 0.5);
			stand.setNoGravity(true);
			stand.setShowArms(true);
			stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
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
			level.blockEvent(run.chest, Blocks.CHEST, 1, 2);
			level.blockEvent(run.chest, Blocks.CHEST, 1, 0);
			writeCapture("before", level, run, -1, -1);
		} else if (now == due) {
			require(run.startServerTick == serverTick && run.startPending,
				"the consuming tick did not start inside the same server tick with the primary still queued");
			require(!lit(level, run.primary) && !scheduled(level, run.primary), "primary native tick was not consumed");
			require(run.installedChest != null && level.getBlockEntity(run.chest) == run.installedChest
				&& run.installedChest.getItem(4).is(Items.DIAMOND) && run.installedChest.getItem(4).getCount() == 3,
				"native chest inventory did not persist through the next actual tail");
			require(run.nativeChestEventParams.equals(List.of(2, 0)) && run.nativeChestEventTick == now,
				"restored chest events did not execute exactly once in original native order at the next tick");
			require(eventRows(level, level.getChunkAt(run.chest).getPos()).isEmpty(), "native chest events remained queued after consumption");
			writeCapture("after", level, run, run.startServerTick, run.startLevelTick);
			System.out.println("COWORLD_NATIVE_BLOCK_EVENT_RESTORE consumed [2, 0] in native order at " + now);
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
		run.stand.setYRot(360.0F);
		byte[] fullCapture = ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
		// This isolated fixture owns the disposable native source queues and restores their registration in finally.
		chunk.unregisterTickContainerFromLevel(level);
		try {
			ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition);
			throw new AssertionError("capture accepted unregistered native queues");
		} catch (IllegalStateException expected) {
			require("native scheduler container does not match loaded chunk".equals(expected.getMessage()), "unexpected decline " + expected);
		} finally {
			chunk.registerTickContainerInLevel(level);
		}
		require(Arrays.equals(fullCapture, ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities, run.partition)),
			"re-registering the original queues changed the captured root");
		System.out.println("COWORLD_NATIVE_SCHEDULER_BOUNDARY fresh " + tick
			+ " accepted scheduled native queues, declined missing registration, and recaptured the same root after cleanup");
		verifyRootAndDetachedTicks(fullCapture, level, chunk, run, tick);
		if (run.beforeServerTick == level.getServer().getTickCount()) {
			verifyRegisteredRestore(fullCapture, level, chunk, run, entities, tick);
			verifyNativeBlockEvents(fullCapture, level, chunk, run, tick);
			verifyLiveInventory(fullCapture, level, chunk, run, tick);
		}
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
		verifyLight(root, level, "fresh " + tick);
		verifyHeightmaps(root, chunk, tick);
		verifyArmorStand(root, level, chunk.getPos(), (ArmorStand) run.stand, tick);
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

	private static void verifyArmorStand(CompoundTag root, ServerLevel level, ChunkPos position, ArmorStand live, long tick) {
		var uuid = live.getUUID();
		var unit = new TransferUnit(level.dimension().identifier(), Set.of(position));
		var graph = SnapshotEntityGraph.stage(SnapshotEnvelopeBatch.stage(unit,
			List.of(new SnapshotEnvelopeBatch.Envelope(position, tick, 0, 0, root))));
		require(level.getEntity(uuid) == live, "original armor stand not found in the live level");
		var stand = SnapshotArmorStandRestore.stage(graph, position, uuid, level);
		require(stand != live && stand.level() == level && stand.getUUID().equals(uuid)
			&& stand.position().equals(live.position()) && stand.getYRot() == 360.0F
			&& stand.getXRot() == live.getXRot() && stand.tickCount == live.tickCount
			&& stand.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET)
			&& stand.showArms() && !stand.isPassenger() && !stand.isVehicle(), "stand native state did not round trip");
		require(level.getEntity(uuid) == live, "staging replaced the registered armor stand");
		for (var indexed : level.getAllEntities()) require(indexed != stand, "staging registered armor stand");
		var altered = root.copy();
		altered.getList("entities").orElseThrow().getCompound(0).orElseThrow().getCompound("data").orElseThrow()
			.putInt("unused_coworld_fixture_field", 1);
		var bad = SnapshotEntityGraph.stage(SnapshotEnvelopeBatch.stage(unit,
			List.of(new SnapshotEnvelopeBatch.Envelope(position, tick, 0, 0, altered))));
		try {
			SnapshotArmorStandRestore.stage(bad, position, uuid, level);
			throw new AssertionError("armor stand staging accepted data dropped by native load");
		} catch (IllegalArgumentException expected) {
			require("snapshot armor stand data changed on native round trip".equals(expected.getMessage()), "unexpected decline " + expected);
		}
		require(level.getEntity(uuid) == live, "declined staging changed live armor stand");
		System.out.println("COWORLD_NATIVE_ARMOR_STAND_STAGE fresh " + tick
			+ " restored exact live state, raw yaw and diamond helmet without registration, and declined a dropped field");
	}

	private static void verifyLiveInventory(byte[] source, ServerLevel level, LevelChunk chunk, Run run, long tick) {
		var pos = chunk.getPos();
		var dimension = level.dimension().identifier();
		var unit = new TransferUnit(dimension, Set.of(pos));
		var root = SnapshotAdapter.decodeRoot(source, LIMITS, dimension, pos);
		var originalRows = root.getList("block_entities").orElseThrow();
		var chest = (ChestBlockEntity) level.getBlockEntity(run.chest);
		var second = level.getBlockEntity(run.secondChest);
		require(chest != null && second != null && ChestBlockEntity.getOpenCount(level, run.chest) == 0,
			"fixture does not own a resident closed chest and a second independent chest");
		chest.setItem(4, ItemStack.EMPTY);
		chest.setItem(19, new ItemStack(Items.DIAMOND, 1));
		chest.setItem(23, new ItemStack(Items.COPPER_INGOT, 1));
		var disturbed = savedChestRows(chunk);
		require(originalRows.getCompound(0).orElseThrow().getCompound("data").orElseThrow()
			.getCompound("components").orElseThrow().isEmpty(), "vanilla source chest lacks its required empty components compound");
		var schedules = captureQueues(chunk, tick);
		var events = eventRows(level, pos);
		require(!disturbed.equals(originalRows), "fixture did not disturb saved inventory rows");
		var wrong = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick - 1, 0, 0, root)));
		try {
			ChestInventoryRestore.replaceAtPausedTickTail(level, chunk, run.chest, wrong);
			throw new AssertionError("native inventory accepted an unaligned tick");
		} catch (IllegalArgumentException expected) {
			require("native chest inventory restore tick mismatch".equals(expected.getMessage()), "unexpected tick refusal " + expected);
		}
		var different = root.copy();
		for (var node : different.getList("block_entities").orElseThrow()) {
			var row = (CompoundTag) node;
			if (row.getInt("y").orElseThrow() == run.chest.getY()) {
				row.getCompound("data").orElseThrow().putString("CustomName", "changed fixture name");
			}
		}
		var changed = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, different)));
		try {
			ChestInventoryRestore.replaceAtPausedTickTail(level, chunk, run.chest, changed);
			throw new AssertionError("native inventory accepted unrelated chest metadata");
		} catch (IllegalArgumentException expected) {
			require("snapshot changes non-inventory chest metadata".equals(expected.getMessage()), "unexpected metadata refusal " + expected);
		}
		require(savedChestRows(chunk).equals(disturbed) && level.getBlockEntity(run.chest) == chest,
			"native inventory refusal changed the resident chest");
		var withComponents = root.copy();
		for (var node : withComponents.getList("block_entities").orElseThrow()) {
			var row = (CompoundTag) node;
			if (row.getInt("y").orElseThrow() == run.chest.getY()) {
				row.getCompound("data").orElseThrow().getCompound("components").orElseThrow().putInt("unexpected", 1);
			}
		}
		var nonempty = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, withComponents)));
		try {
			ChestInventoryRestore.replaceAtPausedTickTail(level, chunk, run.chest, nonempty);
			throw new AssertionError("native inventory accepted nonempty components");
		} catch (IllegalArgumentException expected) {
			require("not a plain vanilla chest inventory snapshot".equals(expected.getMessage()), "unexpected component refusal " + expected);
		}
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, root)));
		var viewer = registerFixturePlayer(level);
		try {
			require(viewer.setGameMode(GameType.SPECTATOR) && viewer.isSpectator(), "fixture could not set spectator mode");
			require(viewer.openMenu(chest).isPresent() && viewer.containerMenu instanceof ChestMenu menu && menu.getContainer() == chest
				&& ChestBlockEntity.getOpenCount(level, run.chest) == 0, "expected actual spectator menu with zero counted openers");
			try {
				ChestInventoryRestore.replaceAtPausedTickTail(level, chunk, run.chest, batch);
				throw new AssertionError("native inventory accepted a real spectator viewer");
			} catch (IllegalStateException expected) {
				require("destination chest still has a menu viewer".equals(expected.getMessage()), "unexpected spectator refusal " + expected);
			}
			require(savedChestRows(chunk).equals(disturbed) && level.getBlockEntity(run.chest) == chest,
				"spectator refusal changed the live chest");
		} finally {
			viewer.closeContainer();
			level.getServer().getPlayerList().remove(viewer);
		}
		ChestInventoryRestore.replaceAtPausedTickTail(level, chunk, run.chest, batch);
		require(savedChestRows(chunk).equals(originalRows) && level.getBlockEntity(run.chest) == chest
			&& level.getBlockEntity(run.secondChest) == second && chunk.isUnsaved()
			&& chest.getItem(4).is(Items.DIAMOND) && chest.getItem(4).getCount() == 3
			&& chest.getItem(19).is(Items.COPPER_INGOT) && chest.getItem(19).getCount() == 2 && chest.getItem(23).isEmpty()
			&& captureQueues(chunk, tick).equals(schedules) && eventRows(level, pos).equals(events),
			"resident chest readback changed membership, other state or exact native inventory data");
		run.installedChest = chest;
		System.out.println("COWORLD_NATIVE_CHEST_INVENTORY fresh " + tick
			+ " aligned exact inventory and retained both resident entities; wrong tick, name, components and zero-opener spectator refused; schedules and events unchanged");
	}

	private static ServerPlayer registerFixturePlayer(ServerLevel level) {
		// GameTest's in-level helper pins gameMode() to CREATIVE. Use the same embedded connection
		// with a normal player so vanilla actually sees the transition to spectator mode.
		var profile = new GameProfile(UUID.randomUUID(), "coworld-spectator");
		var cookie = CommonListenerCookie.createInitial(profile, false);
		var viewer = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
		var connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, viewer, cookie);
		return viewer;
	}

	private static ListTag savedChestRows(LevelChunk chunk) {
		var writer = new CanonicalWriter().rootCompound();
		BlockEntityCapture.capture(chunk, writer);
		return CanonicalReader.decodeRoot(writer.end().toByteArray(), LIMITS).getList("block_entities").orElseThrow();
	}

	public static void afterBlockEvent(ServerLevel level, BlockEventData event, boolean accepted) {
		Run run = active;
		if (run == null || run.test.getLevel() != level || !event.pos().equals(run.chest) || event.block() != Blocks.CHEST) return;
		require(level.isHandlingTick() && accepted && event.paramA() == 1, "native chest event was not accepted in a real level tick");
		run.nativeChestEventParams.add(event.paramB());
		run.nativeChestEventTick = level.getGameTime();
	}

	private static void verifyNativeBlockEvents(byte[] source, ServerLevel level, LevelChunk chunk, Run run, long tick) {
		var pos = chunk.getPos();
		var dimension = level.dimension().identifier();
		var unit = new TransferUnit(dimension, Set.of(pos));
		var root = SnapshotAdapter.decodeRoot(source, LIMITS, dimension, pos);
		var captured = root.getCompound("extra").orElseThrow().getList("block_events").orElseThrow();
		require(captured.size() == 2 && captured.getCompound(0).orElseThrow().getInt("param_b").orElseThrow() == 2
			&& captured.getCompound(1).orElseThrow().getInt("param_b").orElseThrow() == 0, "fixture did not capture ordered native chest events");
		var outsideA = new BlockPos(pos.getMaxBlockX() + 1, run.chest.getY(), run.chest.getZ());
		var outsideB = new BlockPos(pos.getMaxBlockX() + 2, run.chest.getY(), run.chest.getZ());
		var foreignA = new BlockEventData(outsideA, Blocks.CHEST, 1, 3);
		var foreignB = new BlockEventData(outsideB, Blocks.CHEST, 1, 4);
		var stale = new BlockEventData(run.chest, Blocks.CHEST, 1, 99);
		var live = ((BlockEventQueueAccess) (Object) level).coworldFixtureEvents();
		level.blockEvent(outsideA, Blocks.CHEST, 1, 3);
		live.removeIf(event -> event.pos().equals(run.chest));
		level.blockEvent(run.chest, Blocks.CHEST, 1, 99);
		level.blockEvent(outsideB, Blocks.CHEST, 1, 4);
		var disturbed = List.copyOf(live);
		require(disturbed.contains(foreignA) && disturbed.indexOf(foreignA) < disturbed.indexOf(stale)
			&& disturbed.indexOf(stale) < disturbed.indexOf(foreignB),
			"fixture did not create interleaved native event rows");
		try {
			rejectBlockEvents(level, chunk, unit, tick - 1, root, "native block event restore tick mismatch", disturbed);
			var duplicate = root.copy();
			duplicate.getCompound("extra").orElseThrow().getList("block_events").orElseThrow()
				.add(captured.getCompound(0).orElseThrow().copy());
			rejectBlockEvents(level, chunk, unit, tick, duplicate, "duplicate captured block event", disturbed);
			var outside = root.copy();
			outside.getCompound("extra").orElseThrow().getList("block_events").orElseThrow().getCompound(0).orElseThrow()
				.putInt("x", outsideA.getX());
			rejectBlockEvents(level, chunk, unit, tick, outside, "block event outside destination chunk", disturbed);
			var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, root)));
			BlockEventCapture.replaceAtPausedTickTail(level, chunk, batch);
			var after = List.copyOf(live);
			var expected = new ArrayList<>(disturbed);
			expected.remove(stale);
			expected.add(new BlockEventData(run.chest, Blocks.CHEST, 1, 2));
			expected.add(new BlockEventData(run.chest, Blocks.CHEST, 1, 0));
			require(after.equals(expected) && eventRows(level, pos).equals(captured), "replacement changed foreign order or target native rows");
		} finally {
			// Keep these loaded-state-independent foreign sentinels out of the next native dispatch.
			require(live.remove(foreignA) && live.remove(foreignB), "foreign fixture sentinels disappeared");
		}
		System.out.println("COWORLD_NATIVE_BLOCK_EVENT_RESTORE exact [2, 0] rows at " + tick
			+ "; wrong tick, duplicate and outside refused; foreign order unchanged");
	}

	private static ListTag eventRows(ServerLevel level, ChunkPos pos) {
		var writer = new CanonicalWriter().rootCompound();
		BlockEventCapture.capture(level, pos, writer);
		return CanonicalReader.decodeRoot(writer.end().toByteArray(), LIMITS).getList("block_events").orElseThrow();
	}

	private static void rejectBlockEvents(ServerLevel level, LevelChunk chunk, TransferUnit unit, long tick, CompoundTag root,
			String reason, List<BlockEventData> untouched) {
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(chunk.getPos(), tick, 0, 0, root)));
		try {
			BlockEventCapture.replaceAtPausedTickTail(level, chunk, batch);
			throw new AssertionError("invalid native block events were accepted: " + reason);
		} catch (IllegalArgumentException expected) {
			require(reason.equals(expected.getMessage()), "unexpected block event refusal " + expected);
		}
		require(List.copyOf(((BlockEventQueueAccess) (Object) level).coworldFixtureEvents()).equals(untouched),
			"block event refusal modified the native queue");
	}

	private static void verifyRegisteredRestore(byte[] source, ServerLevel level, LevelChunk chunk, Run run,
			List<Entity> entities, long tick) {
		var pos = chunk.getPos();
		var dimension = level.dimension().identifier();
		var root = SnapshotAdapter.decodeRoot(source, LIMITS, dimension, pos);
		var unit = new TransferUnit(dimension, Set.of(pos));
		long capturedOrder = root.getCompound("extra").orElseThrow().getLong("sub_tick_count").orElseThrow();
		var outside = new BlockPos(pos.getMaxBlockX() + 1, run.control.getY(), run.control.getZ());
		var neighbor = level.getChunkAt(outside);
		level.scheduleTick(outside, Blocks.REDSTONE_LAMP, 80);
		var beforeNeighbor = captureQueues(neighbor, tick);
		require(level.getBlockTicks().hasScheduledTick(outside, Blocks.REDSTONE_LAMP), "neighbor lacks its scheduled witness");
		level.getBlockTicks().clearArea(new BoundingBox(run.primary));
		level.getFluidTicks().clearArea(new BoundingBox(run.fluid));
		level.scheduleTick(run.fluid, Fluids.WATER, 88);
		var disturbed = captureQueues(chunk, tick);
		var orderWriter = new CanonicalWriter().rootCompound();
		ExtraCapture.capture(chunk, orderWriter);
		long disturbedOrder = CanonicalReader.decodeRoot(orderWriter.end().toByteArray(), LIMITS)
			.getCompound("extra").orElseThrow().getLong("sub_tick_count").orElseThrow();
		require(!disturbed.get("block_ticks").equals(root.get("block_ticks"))
			&& !disturbed.get("fluid_ticks").equals(root.get("fluid_ticks")), "fixture did not disturb both native queues");
		var wrongTick = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick - 1, 0, 0, root)));
		try {
			NativeScheduledQueueRestore.replaceAtPausedTickTail(level, chunk, wrongTick);
			throw new AssertionError("native scheduled queue restore accepted a wrong tick");
		} catch (IllegalArgumentException expected) {
			require("native scheduled restore tick mismatch".equals(expected.getMessage()), "unexpected refusal " + expected);
		}
		require(captureQueues(chunk, tick).equals(disturbed), "wrong-tick refusal changed native queues");
		var batch = SnapshotEnvelopeBatch.stage(unit, List.of(new SnapshotEnvelopeBatch.Envelope(pos, tick, 0, 0, root)));
		NativeScheduledQueueRestore.replaceAtPausedTickTail(level, chunk, batch);
		var recaptured = SnapshotAdapter.decodeRoot(ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, entities,
			run.partition), LIMITS, dimension, pos);
		require(root.get("block_ticks").equals(recaptured.get("block_ticks")) && root.get("fluid_ticks").equals(recaptured.get("fluid_ticks")),
			"registered native queues differ from their captured rows");
		long keptOrder = recaptured.getCompound("extra").orElseThrow().getLong("sub_tick_count").orElseThrow();
		require(disturbedOrder > capturedOrder && keptOrder == disturbedOrder
			&& captureQueues(neighbor, tick).equals(beforeNeighbor), "replacement rewound the shared counter or changed neighbor");
		System.out.println("COWORLD_NATIVE_REGISTERED_QUEUE_RESTORE fresh " + tick
			+ " replaced both real registered queues exactly; wrong tick refused, counter kept, neighbor unchanged");
	}

	private static CompoundTag captureQueues(LevelChunk chunk, long tick) {
		var writer = new CanonicalWriter().rootCompound();
		ScheduledTickCapture.captureBlockTicks(chunk, tick, writer);
		ScheduledTickCapture.captureFluidTicks(chunk, tick, writer);
		return CanonicalReader.decodeRoot(writer.end().toByteArray(), LIMITS);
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
		ChestBlockEntity installedChest;
		RngCapture.Partitions partition;
		boolean forced;
		boolean armedTicking;
		int waited;
		long armedAt = -1;
		long beforeServerTick = -1;
		long startLevelTick = -1;
		long startServerTick = -1;
		boolean startPending;
		final List<Integer> nativeChestEventParams = new ArrayList<>();
		long nativeChestEventTick = -1;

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
