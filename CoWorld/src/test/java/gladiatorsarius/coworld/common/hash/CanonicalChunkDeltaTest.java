package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CanonicalChunkDeltaTest {
	/** The overworld: lowest section at -64, so a negative Y is ordinary here. */
	private static final LevelHeightAccessor LEVEL = LevelHeightAccessor.create(-64, 384);
	private static final ChunkPos CHUNK = new ChunkPos(-2, 3);
	private static final List<BlockSectionFormat.PaletteEntry> AIR_STONE_ANDESITE = List.of(
		new BlockSectionFormat.PaletteEntry("minecraft:air", new CompoundTag()),
		new BlockSectionFormat.PaletteEntry("minecraft:stone", new CompoundTag()),
		new BlockSectionFormat.PaletteEntry("minecraft:andesite", new CompoundTag()));

	@Test
	void identicalRootsDifferNowhere() {
		assertEquals(List.of(), CanonicalChunkDelta.between(LEVEL, CHUNK, root(section(5, 1)), root(section(5, 1))));
	}

	@Test
	void everyDifferingSlotIsNamedWithBothStates() {
		var slots = CanonicalChunkDelta.between(LEVEL, CHUNK, root(section(5, 1, 1)), root(section(5, 1, 2)));

		// No cap: the install's own diff stops at two, this one describes the whole chunk.
		assertEquals(1, slots.size());
		var slot = slots.getFirst();
		assertEquals(slot(1, 5 * 16, 0), slot.position());
		assertEquals("minecraft:stone", slot.before().id());
		assertEquals("minecraft:andesite", slot.after().id());
	}

	@Test
	void theWalkIsSectionBySectionThenCanonicalCellOrder() {
		// The first root is air everywhere; the second carries two sections, so the answer can only be in the format's
		// own order: sections ascending by Y, then cells in (y, z, x) order.
		var slots = CanonicalChunkDelta.between(LEVEL, CHUNK, root(), root(section(6, 1), section(7, 1, 2)));

		assertEquals(List.of(slot(0, 6 * 16, 0), slot(0, 7 * 16, 0), slot(1, 7 * 16, 0)),
			slots.stream().map(CanonicalChunkDelta.Slot::position).toList());
	}

	@Test
	void aSectionOnlyOneSideCarriesIsAirOnTheOther() {
		var slots = CanonicalChunkDelta.between(LEVEL, CHUNK, root(), root(section(0, 1)));

		assertEquals(1, slots.size());
		assertEquals("minecraft:air", slots.getFirst().before().id());
		assertEquals("minecraft:stone", slots.getFirst().after().id());
	}

	@Test
	void aPropertyDifferenceIsNotTheSameBlock() {
		var snowyFalse = new CompoundTag();
		snowyFalse.putString("snowy", "false");
		var snowyTrue = new CompoundTag();
		snowyTrue.putString("snowy", "true");
		var beforePalette = List.of(new BlockSectionFormat.PaletteEntry("minecraft:grass_block", snowyFalse));
		var afterPalette = List.of(new BlockSectionFormat.PaletteEntry("minecraft:grass_block", snowyFalse),
			new BlockSectionFormat.PaletteEntry("minecraft:grass_block", snowyTrue));

		int[] beforeCells = new int[BlockSectionFormat.CELLS];
		int[] afterCells = new int[BlockSectionFormat.CELLS];
		afterCells[BlockSectionFormat.cellIndex(2, 3, 4)] = 1;
		var slots = CanonicalChunkDelta.between(LEVEL, CHUNK,
			root(sectionAt(0, beforePalette, beforeCells)), root(sectionAt(0, afterPalette, afterCells)));

		assertEquals(1, slots.size());
		assertEquals(slot(2, 3, 4), slots.getFirst().position());
		assertEquals("minecraft:grass_block[snowy=false]", slots.getFirst().before().id());
		assertEquals("minecraft:grass_block[snowy=true]", slots.getFirst().after().id());
	}

	@Test
	void aRootWithoutABlockListIsRefusedRatherThanCompared() {
		assertThrows(IllegalArgumentException.class,
			() -> CanonicalChunkDelta.between(LEVEL, CHUNK, new CompoundTag(), root(section(0, 1))));
	}

	private static BlockPos slot(int x, int yOffset, int z) {
		return new BlockPos(CHUNK.getMinBlockX() + x, LEVEL.getMinY() + yOffset, CHUNK.getMinBlockZ() + z);
	}

	private static CompoundTag root(CompoundTag... sections) {
		var list = new ListTag();
		for (var section : sections) {
			list.add(section);
		}
		var root = new CompoundTag();
		root.put("blocks", list);
		return root;
	}

	/** One section whose cells hold the palette entry their index names, and air elsewhere. */
	private static CompoundTag section(int sectionIndex, int... paletteIndexes) {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < paletteIndexes.length; cell++) {
			cells[cell] = paletteIndexes[cell];
		}
		return sectionAt(sectionIndex, AIR_STONE_ANDESITE, cells);
	}

	private static CompoundTag sectionAt(int sectionIndex, List<BlockSectionFormat.PaletteEntry> palette, int[] cells) {
		return BlockSectionFormat.encode(LEVEL.getMinY() + sectionIndex * 16, palette, cells);
	}
}
