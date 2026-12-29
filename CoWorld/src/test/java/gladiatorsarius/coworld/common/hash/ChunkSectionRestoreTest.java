package gladiatorsarius.coworld.common.hash;

import com.mojang.serialization.Lifecycle;
import net.minecraft.SharedConstants;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChunkSectionRestoreTest {
	private static final LevelHeightAccessor HEIGHT = LevelHeightAccessor.create(-16, 16);
	private static Registry<Biome> registry;

	@BeforeAll
	static void bootstrapRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		var biomes = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
		Registry.register(biomes, "test:a", fakeBiome(0.2f));
		Registry.register(biomes, "test:b", fakeBiome(0.8f));
		registry = biomes.freeze();
	}

	@Test
	void combinesDetachedNativeBlocksAndDestinationBiomeHolders() {
		var restored = ChunkSectionRestore.stage(blocks(), biomeRows(-16, "test:a", "test:b", cells()), HEIGHT, registry);
		assertEquals(1, restored.size());
		var section = restored.getFirst();
		assertSame(Blocks.STONE.defaultBlockState(), section.getBlockState(0, 0, 0));
		assertFalse(section.hasOnlyAir());
		assertSame(registry.get(Identifier.tryParse("test:b")).orElseThrow(), section.getNoiseBiome(1, 2, 3));
		assertSame(registry.get(Identifier.tryParse("test:a")).orElseThrow(), section.getNoiseBiome(3, 2, 1));
	}

	@Test
	void stagesBiomeOnlyPalettesInAbsoluteSectionOrder() {
		var rows = biomeRows(-32, "test:a", "test:b", cells());
		int[] second = new int[64];
		second[7] = 1;
		rows.add(biomeRows(-16, "test:a", "test:b", second).getFirst());
		var staged = ChunkSectionRestore.stageBiomePalettes(rows, LevelHeightAccessor.create(-32, 32), registry);
		var a = registry.get(Identifier.tryParse("test:a")).orElseThrow();
		var b = registry.get(Identifier.tryParse("test:b")).orElseThrow();
		assertEquals(2, staged.size());
		assertSame(b, staged.get(0).get(1, 2, 3));
		assertSame(a, staged.get(0).get(3, 0, 1));
		assertSame(a, staged.get(1).get(1, 2, 3));
		assertSame(b, staged.get(1).get(3, 0, 1));
	}

	@Test
	void biomeOnlyPathRefusesAnUnalignedDestinationEvenWithMatchingRowCount() {
		var rows = biomeRows(-31, "test:a", "test:b", cells());
		assertThrows(IllegalArgumentException.class, () -> ChunkSectionRestore.stageBiomePalettes(
			rows, LevelHeightAccessor.create(-31, 16), registry));
	}

	@Test
	void rejectsMissingBiomeSections() {
		assertThrows(IllegalArgumentException.class,
			() -> ChunkSectionRestore.stage(blocks(), new ListTag(), HEIGHT, registry));
	}

	@Test
	void rejectsBiomeSectionWithShiftedAbsoluteY() {
		assertThrows(IllegalArgumentException.class,
			() -> ChunkSectionRestore.stage(blocks(), biomeRows(0, "test:a", "test:b", cells()), HEIGHT, registry));
	}

	@Test
	void rejectsOutOfOrderBiomePalette() {
		assertThrows(IllegalArgumentException.class,
			() -> ChunkSectionRestore.stage(blocks(), biomeRows(-16, "test:b", "test:a", cells()), HEIGHT, registry));
	}

	@Test
	void rejectsDuplicateBiomeKeys() {
		assertThrows(IllegalArgumentException.class,
			() -> ChunkSectionRestore.stage(blocks(), biomeRows(-16, "test:a", "test:a", cells()), HEIGHT, registry));
	}

	@Test
	void rejectsBiomeAbsentFromTheDestinationRegistry() {
		assertThrows(IllegalArgumentException.class,
			() -> ChunkSectionRestore.stage(blocks(), biomeRows(-16, "test:a", "test:missing", cells()), HEIGHT, registry));
	}

	@Test
	void refusesUnusedPaletteEntries() {
		assertThrows(IllegalArgumentException.class,
			() -> ChunkSectionRestore.stage(blocks(), biomeRows(-16, "test:a", "test:b", new int[64]), HEIGHT, registry));
	}

	@Test
	void refusesOutOfRangeBiomeCell() {
		int[] data = cells();
		data[63] = 2;
		assertThrows(IllegalArgumentException.class,
			() -> ChunkSectionRestore.stage(blocks(), biomeRows(-16, "test:a", "test:b", data), HEIGHT, registry));
	}

	private static Biome fakeBiome(float temperature) {
		return new Biome.BiomeBuilder().temperature(temperature).downfall(0.3f)
			.specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x123456).build())
			.mobSpawnSettings(MobSpawnSettings.EMPTY).generationSettings(BiomeGenerationSettings.EMPTY).build();
	}

	private static int[] cells() {
		int[] data = new int[64];
		data[45] = 1;
		return data;
	}

	private static ListTag biomeRows(int y, String first, String second, int[] data) {
		var palette = new ListTag();
		palette.add(StringTag.valueOf(first));
		palette.add(StringTag.valueOf(second));
		var row = new CompoundTag();
		row.putInt("y", y);
		row.putIntArray("data", data);
		row.put("palette", palette);
		var rows = new ListTag();
		rows.add(row);
		return rows;
	}

	private static ListTag blocks() {
		var palette = List.of(new BlockSectionFormat.PaletteEntry("minecraft:air", new CompoundTag()),
			new BlockSectionFormat.PaletteEntry("minecraft:stone", new CompoundTag()));
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[0] = 1;
		var rows = new ListTag();
		rows.add(BlockSectionFormat.encode(-16, palette, cells));
		return rows;
	}
}
