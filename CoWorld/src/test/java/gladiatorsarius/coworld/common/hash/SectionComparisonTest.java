package gladiatorsarius.coworld.common.hash;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The cell comparison {@link BlockSectionFormat#differingCells} makes for two sections of one chunk: which cells two
 * sections disagree about, compared by the canonical key of the state each cell holds rather than by palette index.
 */
class SectionComparisonTest {
	@BeforeAll
	static void bootstrapRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void twoSectionsThatAgreeOnEveryCellDifferNowhere() {
		var cells = new int[BlockSectionFormat.CELLS];
		cells[7] = 1;

		assertEquals(List.of(), visited(section(cells), section(cells.clone())));
	}

	@Test
	void everyDifferingCellIsVisitedInCanonicalOrder() {
		var before = new int[BlockSectionFormat.CELLS];
		var after = new int[BlockSectionFormat.CELLS];
		after[BlockSectionFormat.cellIndex(1, 2, 3)] = 1;
		after[BlockSectionFormat.CELLS - 1] = 1;

		assertEquals(List.of(BlockSectionFormat.cellIndex(1, 2, 3), BlockSectionFormat.CELLS - 1),
			visited(section(before), section(after)));
	}

	@Test
	void aPaletteInADifferentOrderHidesNoDifference() {
		// The same block in the same cell, named by a palette that lists its entries the other way round: the cells
		// compare equal by the state they hold, which is the whole reason the comparison is not an index comparison.
		var left = new BlockSectionFormat.Section(0, List.of(air(), stone()), new int[BlockSectionFormat.CELLS]);
		var right = new BlockSectionFormat.Section(0, List.of(stone(), air()), new int[BlockSectionFormat.CELLS]);
		// One stone at cell five on both sides: entry one of the left palette, entry zero of the right one.
		left.cells()[5] = 1;
		java.util.Arrays.fill(right.cells(), 1);
		right.cells()[5] = 0;

		assertEquals(List.of(), visited(left, right));
	}

	@Test
	void aPropertyDifferenceIsNotTheSameBlock() {
		var snowy = new CompoundTag();
		snowy.putString("snowy", "true");
		var grass = new BlockSectionFormat.PaletteEntry("minecraft:grass_block", new CompoundTag());
		var snowyGrass = new BlockSectionFormat.PaletteEntry("minecraft:grass_block", snowy);
		var before = new BlockSectionFormat.Section(0, List.of(grass), new int[BlockSectionFormat.CELLS]);
		var after = new BlockSectionFormat.Section(0, List.of(snowyGrass), new int[BlockSectionFormat.CELLS]);

		assertEquals(List.of(0, 1, 2), visited(before, after).subList(0, 3));
		assertEquals(BlockSectionFormat.CELLS, visited(before, after).size());
	}

	@Test
	void anAbsentSectionIsAirEverywhere() {
		var cells = new int[BlockSectionFormat.CELLS];
		cells[3] = 1;
		cells[4] = 1;

		assertEquals(List.of(3, 4), visited(null, section(cells)));
		assertEquals(List.of(3, 4), visited(section(cells), null));
		assertEquals(List.of(), visited(null, null));
	}

	@Test
	void aVisitorThatStopsEndsTheWalk() {
		var before = new int[BlockSectionFormat.CELLS];
		var after = new int[BlockSectionFormat.CELLS];
		after[1] = 1;
		after[2] = 1;
		var seen = new ArrayList<Integer>();

		BlockSectionFormat.differingCells(section(before), section(after), cell -> {
			seen.add(cell);
			return false;
		});

		assertEquals(List.of(1), seen);
	}

	private static List<Integer> visited(BlockSectionFormat.Section left, BlockSectionFormat.Section right) {
		var seen = new ArrayList<Integer>();
		BlockSectionFormat.differingCells(left, right, cell -> {
			seen.add(cell);
			return true;
		});
		return seen;
	}

	private static BlockSectionFormat.Section section(int[] cells) {
		return new BlockSectionFormat.Section(0, List.of(air(), stone()), cells);
	}

	private static BlockSectionFormat.PaletteEntry air() {
		return new BlockSectionFormat.PaletteEntry(BlockSectionFormat.AIR, new CompoundTag());
	}

	private static BlockSectionFormat.PaletteEntry stone() {
		return new BlockSectionFormat.PaletteEntry("minecraft:stone", new CompoundTag());
	}
}
