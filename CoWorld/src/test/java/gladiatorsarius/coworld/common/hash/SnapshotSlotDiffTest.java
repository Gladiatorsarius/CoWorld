package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotSlotDiffTest {
	/** The overworld: lowest section at -64, so a negative Y is ordinary here. */
	private static final LevelHeightAccessor LEVEL = LevelHeightAccessor.create(-64, 384);
	private static final ChunkPos CHUNK = new ChunkPos(-2, 3);
	private static final List<BlockSectionFormat.PaletteEntry> AIR_AND_STONE = List.of(
		new BlockSectionFormat.PaletteEntry("minecraft:air", new CompoundTag()),
		new BlockSectionFormat.PaletteEntry("minecraft:stone", new CompoundTag()));

	@Test
	void identicalListsDifferNowhere() {
		var result = SnapshotSlotDiff.between(LEVEL, CHUNK, section(5, 0), section(5, 0));

		assertTrue(result.none());
		assertFalse(result.tooMany());
		assertTrue(result.only().isEmpty());
	}

	@Test
	void oneDifferingSlotIsNamed() {
		var only = SnapshotSlotDiff.between(LEVEL, CHUNK, section(5, 0), section(5, 0, cell(15, 1, 15)))
			.only().orElseThrow();

		assertEquals(slot(15, 5 * 16 + 1, 15), only.slot());
	}

	@Test
	void twoDifferingSlotsAreTooMany() {
		var result = SnapshotSlotDiff.between(LEVEL, CHUNK, section(5, 0),
			section(5, cell(0, 0, 1), cell(0, 0, 2)));

		assertTrue(result.tooMany());
		assertTrue(result.only().isEmpty());
		assertEquals(SnapshotSlotDiff.REPORTED_LIMIT, result.differing().size());
	}

	@Test
	void aDifferenceInALaterSectionIsStillFound() {
		var only = SnapshotSlotDiff.between(LEVEL, CHUNK, section(6, 0), section(6, 0, cell(0, 1, 0)))
			.only().orElseThrow();

		assertEquals(slot(0, 6 * 16 + 1, 0), only.slot());
		assertEquals(-64 + 6 * 16 + 1, only.slot().getY());
	}

	@Test
	void aSectionOneSideDoesNotCarryIsADifference() {
		var only = SnapshotSlotDiff.between(LEVEL, CHUNK, new ListTag(), section(0, cell(3, 2, 1)))
			.only().orElseThrow();

		assertEquals(slot(3, 2, 1), only.slot());
	}

	@Test
	void aSectionAboveTheLevelsOwnSectionsIsRefused() {
		// The section count comes from the level's height and not from the rows: 384 blocks are 24 sections, so a row for
		// section 24 sits above the top of the level and cannot be a row of this chunk.
		var above = section(24, cell(0, 0, 0));

		assertEquals("snapshot block section outside the destination height",
			assertThrows(IllegalArgumentException.class,
				() -> SnapshotSlotDiff.between(LEVEL, CHUNK, above, above)).getMessage(),
			"the row is otherwise valid, so only the height rule can refuse it");
	}

	@Test
	void anInvalidListIsRefusedRatherThanCompared() {
		var invalid = section(0, cell(0, 0, 0));
		((CompoundTag) invalid.get(0)).remove(BlockSectionFormat.DATA);

		assertThrows(IllegalArgumentException.class,
			() -> SnapshotSlotDiff.between(LEVEL, CHUNK, invalid, section(0, cell(0, 0, 0))));
	}


	@Test
	void twoDifferingSectionsOnBothSidesAreWalkedInOrder() {
		var before = section(5, cell(0, 0, 0));
		before.add(section(6, cell(0, 0, 0)).get(0));
		var after = section(5, cell(0, 0, 0));
		after.add(section(6, cell(0, 0, 0), cell(1, 0, 0)).get(0));

		var result = SnapshotSlotDiff.between(LEVEL, CHUNK, before, after);

		assertEquals(1, result.differing().size(), "one cell differs, in the second section");
		assertEquals(slot(1, 6 * 16, 0), result.differing().getFirst().slot(),
			"the walk advances both sides past the section they agree on and names the one they do not");
	}


	@Test
	void theWalkStopsAtItsCapWithASectionStillToCompare() {
		var before = section(5, cell(0, 0, 0), cell(0, 0, 1));
		before.add(section(6, cell(0, 0, 0)).get(0));
		var after = section(5, cell(1, 0, 0), cell(1, 0, 1));
		after.add(section(6, cell(1, 0, 0)).get(0));

		var result = SnapshotSlotDiff.between(LEVEL, CHUNK, before, after);

		assertEquals(SnapshotSlotDiff.REPORTED_LIMIT, result.differing().size(),
			"the cap is reached in the first section and the second section's difference is never added");
		assertTrue(result.tooMany());
	}

	private static BlockPos slot(int x, int yOffset, int z) {
		return new BlockPos(CHUNK.getMinBlockX() + x, LEVEL.getMinY() + yOffset, CHUNK.getMinBlockZ() + z);
	}

	private static int cell(int x, int y, int z) {
		return BlockSectionFormat.cellIndex(x, y, z);
	}

	/** A list carrying one section of air with a stone cell at each named cell. */
	private static ListTag section(int sectionIndex, int... stoneCells) {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int stoneCell : stoneCells) cells[stoneCell] = 1;
		var list = new ListTag();
		list.add(BlockSectionFormat.encode(LEVEL.getMinY() + sectionIndex * 16, AIR_AND_STONE, cells));
		return list;
	}
}
