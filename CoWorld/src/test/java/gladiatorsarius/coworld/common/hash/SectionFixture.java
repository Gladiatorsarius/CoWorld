package gladiatorsarius.coworld.common.hash;

import com.mojang.serialization.Lifecycle;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

import java.util.Map;

/** Detached native sections for the block-format tests, with no level and no running game. */
final class SectionFixture {
	static final LevelHeightAccessor HEIGHT = LevelHeightAccessor.create(-16, 32);
	private static final Strategy<BlockState> BLOCKS = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
	private static final Strategy<Holder<Biome>> BIOMES;
	private static final Holder<Biome> DEFAULT_BIOME;

	static {
		var biomes = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
		Registry.register(biomes, "coworld:test_biome", new Biome.BiomeBuilder().temperature(0.5f).downfall(0.3f)
			.specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x123456).build())
			.mobSpawnSettings(MobSpawnSettings.EMPTY).generationSettings(BiomeGenerationSettings.EMPTY).build());
		var frozen = biomes.freeze();
		BIOMES = Strategy.createForBiomes(frozen.asHolderIdMap());
		DEFAULT_BIOME = frozen.get(net.minecraft.resources.Identifier.tryParse("coworld:test_biome")).orElseThrow();
	}

	private SectionFixture() {
	}

	/** A section of {@code filler} with the named cells replaced, keyed by {@link BlockSectionFormat#cellIndex}. */
	static LevelChunkSection of(BlockState filler, Map<Integer, BlockState> cells) {
		var blocks = new PalettedContainer<>(filler, BLOCKS);
		for (var cell : cells.entrySet()) {
			int index = cell.getKey();
			blocks.getAndSetUnchecked(index & 15, index >>> 8, (index >>> 4) & 15, cell.getValue());
		}
		return new LevelChunkSection(blocks, new PalettedContainer<>(DEFAULT_BIOME, BIOMES));
	}
}
