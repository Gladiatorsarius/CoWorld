package gladiatorsarius.coworld.common.hash;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.storage.TagValueOutput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkBlockEntityRestoreTest {
	private static final ChunkPos CHUNK = new ChunkPos(-1, 2);
	private static final BlockPos CHEST = new BlockPos(-11, -9, 44);
	private static final BlockPos SECOND_CHEST = new BlockPos(-7, -7, 38);
	private static final BlockPos PISTON = new BlockPos(-12, -8, 35);
	private static final LevelHeightAccessor HEIGHT = LevelHeightAccessor.create(-16, 16);
	private static RegistryAccess registries;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
	}

	@Test
	void stagesAChestWithItsInventoryAndExactDetachedPosition() {
		var data = chest();
		var staged = ChunkBlockEntityRestore.stage(rows(row(CHEST, data)), sections(), CHUNK, HEIGHT, registries);
		var result = assertInstanceOf(ChestBlockEntity.class, staged.getFirst());
		assertEquals(CHEST, result.getBlockPos());
		assertNull(result.getLevel());
		assertSame(Items.DIAMOND, result.getItem(4).getItem());
		assertEquals(3, result.getItem(4).getCount());
		assertTrue(result.getItem(0).isEmpty());
		assertEquals(data, BlockEntityCapture.savedCanonicalData(result, registries));
	}

	@Test
	void restoresBothPistonProgressValuesAndRuntimeCounters() {
		var piston = new PistonMovingBlockEntity(PISTON, Blocks.MOVING_PISTON.defaultBlockState(),
			Blocks.STONE.defaultBlockState(), Direction.EAST, true, false);
		var data = BlockEntityCapture.normalize(piston.saveWithFullMetadata(registries));
		var overlay = new BlockEntityCapture.PistonState(0.8f, 0.3f, 453, 2);
		BlockEntityCapture.writePistonOverlay(data, overlay);
		var staged = ChunkBlockEntityRestore.stage(rows(row(CHEST, chest()), row(PISTON, data)), sections(), CHUNK, HEIGHT, registries);
		var restored = assertInstanceOf(PistonMovingBlockEntity.class, staged.getLast());
		assertNull(restored.getLevel());
		assertEquals(overlay, BlockEntityCapture.readPistonOverlay(BlockEntityCapture.savedCanonicalData(restored, registries)));
		data.putInt("progress_o", 0);
		assertRefuses(rows(row(PISTON, data)));
	}

	@Test
	void rejectsCoordinatesOrStoragePlumbingInsideData() {
		var data = chest();
		data.putBoolean("keepPacked", true);
		assertRefuses(rows(row(CHEST, data)));
		data.remove("keepPacked");
		data.putInt("x", CHEST.getX());
		assertRefuses(rows(row(CHEST, data)));
	}

	@Test
	void rejectsOutsideScopeDuplicatesAndNativeBlockMismatch() {
		var data = chest();
		assertRefuses(rows(row(CHEST.offset(16, 0, 0), data)));
		assertRefuses(rows(row(CHEST.offset(0, 16, 0), data)));
		assertRefuses(rows(row(CHEST, data), row(CHEST, data)));
		assertRefuses(rows(row(PISTON, data)));
		assertRefuses(rows(row(CHEST.offset(1, 0, 0), data)));
	}

	@Test
	void rejectsUnknownIdAndDataVanillaWouldDiscard() {
		var data = chest();
		data.putString("ignored_fixture_key", "must not vanish silently");
		assertRefuses(rows(row(CHEST, data)));
		data.remove("ignored_fixture_key");
		data.putString("id", "minecraft:no_such_block_entity");
		assertRefuses(rows(row(CHEST, data)));
	}

	@Test
	void refusesDistinctOutOfOrderRows() {
		var first = row(CHEST, chest());
		var second = row(SECOND_CHEST, chest());
		assertEquals(2, ChunkBlockEntityRestore.stage(rows(first, second), sections(), CHUNK, HEIGHT, registries).size());
		var failure = assertThrows(IllegalArgumentException.class, () -> ChunkBlockEntityRestore.stage(
			rows(second, first), sections(), CHUNK, HEIGHT, registries));
		assertEquals("outside, duplicate or unordered snapshot block entity position", failure.getMessage());
	}

	@Test
	void refusesAProblemReportedByNativeLoadBeforeResaving() {
		var data = chest();
		data.putIntArray("CustomName", new int[] {1, 2});
		var failure = assertThrows(IllegalArgumentException.class, () -> ChunkBlockEntityRestore.stage(
			rows(row(CHEST, data)), sections(), CHUNK, HEIGHT, registries));
		assertEquals("could not read detached snapshot block entity data", failure.getMessage());
	}

	@Test
	void doesNotInventAnAbsentBlockEntity() {
		assertTrue(ChunkBlockEntityRestore.stage(new ListTag(), sections(), CHUNK, HEIGHT, registries).isEmpty());
	}

	private static void assertRefuses(ListTag rows) {
		assertThrows(IllegalArgumentException.class, () -> ChunkBlockEntityRestore.stage(rows, sections(), CHUNK, HEIGHT, registries));
	}

	private static CompoundTag chest() {
		var items = NonNullList.withSize(27, ItemStack.EMPTY);
		items.set(4, new ItemStack(Items.DIAMOND, 3));
		var problems = new ProblemReporter.Collector();
		var out = TagValueOutput.createWithContext(problems, registries);
		ContainerHelper.saveAllItems(out, items);
		assertTrue(problems.isEmpty());
		var data = out.buildResult();
		data.putString("id", "minecraft:chest");
		return data;
	}

	private static List<LevelChunkSection> sections() {
		var block = new PalettedContainer<>(Blocks.AIR.defaultBlockState(), Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY));
		var biome = new Biome.BiomeBuilder().temperature(0.5f).downfall(0.3f)
			.specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x123456).build())
			.mobSpawnSettings(MobSpawnSettings.EMPTY).generationSettings(BiomeGenerationSettings.EMPTY).build();
		var holder = Holder.direct(biome);
		var holders = new IdMapper<Holder<Biome>>();
		holders.add(holder);
		var section = new LevelChunkSection(block, new PalettedContainer<>(holder, Strategy.createForBiomes(holders)));
		section.setBlockState(CHEST.getX() & 15, CHEST.getY() & 15, CHEST.getZ() & 15, Blocks.CHEST.defaultBlockState());
		section.setBlockState(SECOND_CHEST.getX() & 15, SECOND_CHEST.getY() & 15, SECOND_CHEST.getZ() & 15, Blocks.CHEST.defaultBlockState());
		section.setBlockState(PISTON.getX() & 15, PISTON.getY() & 15, PISTON.getZ() & 15, Blocks.MOVING_PISTON.defaultBlockState());
		return List.of(section);
	}

	private static CompoundTag row(BlockPos pos, CompoundTag data) {
		var row = new CompoundTag();
		row.putInt("x", pos.getX());
		row.putInt("y", pos.getY());
		row.putInt("z", pos.getZ());
		row.put("data", data);
		return row;
	}

	private static ListTag rows(CompoundTag... values) {
		var rows = new ListTag();
		for (var row : values) rows.add(row);
		return rows;
	}
}
