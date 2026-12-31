package gladiatorsarius.coworld.common.hash;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockSectionFormatTest {
	@BeforeAll
	static void bootstrapRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void aPaletteOfOneEntryNeedsNoData() {
		var row = BlockSectionFormat.encode(-16, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]);

		assertFalse(row.contains(BlockSectionFormat.DATA), "one entry means every cell holds it");
		assertEquals(BlockSectionFormat.CELLS, BlockSectionFormat.decodeSection(row).cells().length);
	}

	@Test
	void everyCellIndexSurvivesTheRoundTrip() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell += 97) cells[cell] = 1;
		cells[0] = 1;
		cells[BlockSectionFormat.CELLS - 1] = 1;

		var decoded = BlockSectionFormat.decodeSection(
			BlockSectionFormat.encode(32, palette("minecraft:air", "minecraft:stone"), cells));

		assertEquals(32, decoded.y());
		assertEquals("minecraft:stone", decoded.entry(0).state());
		assertEquals("minecraft:stone", decoded.entry(BlockSectionFormat.CELLS - 1).state());
		assertEquals("minecraft:air", decoded.entry(1).state());
	}

	/**
	 * The builder is called directly, not through the memoized {@code pairTable}: PIT reuses one JVM across
	 * mutants, so a test that goes through the memo only executes the build path for the first mutant and every
	 * later mutant survives on the table the previous run left behind.
	 */
	@Test
	void thePairTableBuilderMarksEveryPairAgainstThePalette() {
		for (int size : new int[] {2, 3, 5, 9, 17, 33}) {
			int bits = BlockSectionFormat.bits(size);
			int mask = (1 << bits) - 1;
			long[] table = BlockSectionFormat.buildPairTable(size);
			assertEquals(1 << (bits + bits), table.length, "palette of " + size);
			for (int pair = 0; pair < table.length; pair++) {
				int first = pair & mask;
				int second = pair >>> bits;
				long expected = first >= size || second >= size ? -1L : (1L << first) | (1L << second);
				assertEquals(expected, table[pair], "palette of " + size + ", pair (" + first + "," + second + ")");
			}
		}
	}

	@Test
	void packedDataRoundTripsAtEveryPaletteWidth() {
		for (int size : new int[] {2, 3, 4, 5, 15, 16, 17, 255, 256, 257, 4095, 4096}) {
			int[] cells = new int[BlockSectionFormat.CELLS];
			for (int cell = 0; cell < cells.length; cell++) cells[cell] = cell % size;
			long[] data = BlockSectionFormat.pack(cells, size);

			assertEquals(BlockSectionFormat.dataLength(size), data.length, "width " + size);
			assertEquals(size, used(data, cells, size));
			assertTrue(java.util.Arrays.equals(cells, BlockSectionFormat.unpack(data, size)), "width " + size);
		}
	}

	private static int used(long[] data, int[] cells, int size) {
		boolean[] seen = new boolean[size];
		for (int cell : BlockSectionFormat.unpack(data, size)) seen[cell] = true;
		int count = 0;
		for (boolean one : seen) if (one) count++;
		return count;
	}

	@Test
	void thePaletteIsOrderedByStateAndThenProperties() {
		var oak = new CompoundTag();
		oak.putString("axis", "x");
		var birch = new CompoundTag();
		birch.putString("axis", "y");
		var first = BlockSectionFormat.key("minecraft:oak_log", oak);
		var second = BlockSectionFormat.key("minecraft:oak_log", birch);

		assertTrue(first.compareTo(second) < 0);
		assertTrue(BlockSectionFormat.key("minecraft:andesite", new CompoundTag())
			.compareTo(BlockSectionFormat.key("minecraft:oak_log", new CompoundTag())) < 0);
	}

	@Test
	void anAbsentSectionIsAir() {
		var blocks = new ListTag();

		assertEquals(BlockSectionFormat.AIR, BlockSectionFormat.entryAt(blocks, 0, 0).state());
	}

	@Test
	void setStateAddsAnEntryAndKeepsThePaletteOrdered() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), stoneAt(0)));

		BlockSectionFormat.setState(blocks, 0, 1, "minecraft:dirt", new CompoundTag());

		var section = BlockSectionFormat.decodeSection((CompoundTag) blocks.get(0));
		assertEquals(List.of("minecraft:air", "minecraft:dirt", "minecraft:stone"), states(section));
		assertEquals("minecraft:dirt", section.entry(1).state());
		assertEquals("minecraft:stone", section.entry(0).state());
	}

	@Test
	void setStateCreatesASectionTheListDidNotCarry() {
		var blocks = new ListTag();

		BlockSectionFormat.setState(blocks, -16, 5, "minecraft:stone", new CompoundTag());

		var section = BlockSectionFormat.decodeSection((CompoundTag) blocks.get(0));
		assertEquals(-16, section.y());
		assertEquals("minecraft:stone", section.entry(5).state());
		assertEquals("minecraft:air", section.entry(4).state());
	}

	@Test
	void setStateRemovesASectionItLeavesAllAir() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), stoneAt(0)));

		BlockSectionFormat.setState(blocks, 0, 0, "minecraft:air", new CompoundTag());

		assertTrue(blocks.isEmpty(), "an all-air section is absent from the list");
	}

	@Test
	void setStateLeavesNoEntryForTheDecodeToRefuse() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), stoneAt(0)));

		BlockSectionFormat.setState(blocks, 0, 0, "minecraft:dirt", new CompoundTag());

		var section = BlockSectionFormat.decodeSection((CompoundTag) blocks.get(0));
		assertEquals(List.of("minecraft:air", "minecraft:dirt"), states(section));
		assertEquals("minecraft:dirt", section.entry(0).state());
	}

	@Test
	void setStateDropsAnEntryTheSectionNoLongerHolds() {
		var blocks = new ListTag();
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[0] = 1;
		cells[1] = 2;
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:dirt", "minecraft:stone"), cells));

		BlockSectionFormat.setState(blocks, 0, 1, "minecraft:dirt", new CompoundTag());

		var section = BlockSectionFormat.decodeSection((CompoundTag) blocks.get(0));
		assertEquals(List.of("minecraft:air", "minecraft:dirt"), states(section));
		assertEquals("minecraft:dirt", section.entry(0).state());
		assertEquals("minecraft:dirt", section.entry(1).state());
	}

	@Test
	void setStateKeepsTheRowOrder() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(16, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));

		BlockSectionFormat.setState(blocks, -16, 0, "minecraft:stone", new CompoundTag());

		assertEquals(-16, ((IntTag) ((CompoundTag) blocks.get(0)).get(BlockSectionFormat.Y)).value());
		assertEquals(16, ((IntTag) ((CompoundTag) blocks.get(1)).get(BlockSectionFormat.Y)).value());
	}

	@Test
	void rejectsAnUnorderedPalette() {
		var row = BlockSectionFormat.encode(0, palette("minecraft:stone", "minecraft:air"), stoneAt(0));

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row));
	}

	@Test
	void rejectsAnUnusedPaletteEntry() {
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), new int[BlockSectionFormat.CELLS]);

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row));
	}

	@Test
	void rejectsDataWithANonZeroPaddingBit() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < 5; cell++) cells[cell] = cell;
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:dirt", "minecraft:granite",
			"minecraft:sand", "minecraft:stone"), cells);
		long[] data = ((net.minecraft.nbt.LongArrayTag) row.get(BlockSectionFormat.DATA)).getAsLongArray().clone();
		data[data.length - 1] |= 1L << 3;
		row.put(BlockSectionFormat.DATA, new net.minecraft.nbt.LongArrayTag(data));

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row),
			"five entries need three bits, so one cell fills the last long and bit 3 is padding");
	}

	@Test
	void decodesACanonicalRowAtAWidthThatDoesNotDivideSixtyFour() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < BlockSectionFormat.CELLS; cell++) cells[cell] = cell % 6;
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:andesite", "minecraft:dirt",
			"minecraft:granite", "minecraft:sand", "minecraft:stone"), cells);

		var section = BlockSectionFormat.decodeSection(row);

		assertTrue(java.util.Arrays.equals(cells, section.cells()),
			"the writer leaves every long's unused high bits zero, so the decoder accepts what it wrote");
	}

	@Test
	void rejectsANonZeroPaddingBitInAnInteriorLong() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < 6; cell++) cells[cell] = cell;
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:andesite", "minecraft:dirt",
			"minecraft:granite", "minecraft:sand", "minecraft:stone"), cells);
		long[] data = ((net.minecraft.nbt.LongArrayTag) row.get(BlockSectionFormat.DATA)).getAsLongArray().clone();
		assertEquals(196, data.length, "six entries need three bits, twenty-one to a long");
		data[1] |= 1L << 63;
		row.put(BlockSectionFormat.DATA, new net.minecraft.nbt.LongArrayTag(data));

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row),
			"three bits leave bit 63 unused in every long, not only in the last one");
	}

	@Test
	void rejectsAnIndexOutsideThePalette() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[0] = 1;
		cells[1] = 2;
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:dirt", "minecraft:stone"), cells);
		var data = ((net.minecraft.nbt.LongArrayTag) row.get(BlockSectionFormat.DATA)).getAsLongArray().clone();
		data[0] = 3L;
		row.put(BlockSectionFormat.DATA, new net.minecraft.nbt.LongArrayTag(data));

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row));
	}

	@Test
	void rejectsDataOfTheWrongLength() {
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), stoneAt(0));
		row.put(BlockSectionFormat.DATA, new net.minecraft.nbt.LongArrayTag(new long[1]));

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row));
	}

	@Test
	void rejectsASingleEntryPaletteThatCarriesData() {
		var row = BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]);
		row.put(BlockSectionFormat.DATA, new net.minecraft.nbt.LongArrayTag(new long[1]));

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row));
	}

	@Test
	void rejectsASectionOfNothingButAir() {
		var row = BlockSectionFormat.encode(0, palette("minecraft:air"), new int[BlockSectionFormat.CELLS]);

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row));
	}

	@Test
	void rejectsASectionWhosePaletteNamesOnlyAirVariants() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < 3; cell++) cells[cell] = cell;
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:cave_air", "minecraft:void_air"),
			cells);

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row),
			"cave air and void air are air, so the section holds no block");
	}

	@Test
	void setStateRemovesASectionItLeavesOnlyCaveAir() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), stoneAt(0)));

		BlockSectionFormat.setState(blocks, 0, 0, "minecraft:cave_air", new CompoundTag());

		assertTrue(blocks.isEmpty(), "a section of cave air holds no block and is absent from the list");
	}

	@Test
	void rejectsARowWithAnUndeclaredMember() {
		var row = BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]);
		row.putInt("x", 0);

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row));
	}

	@Test
	void rejectsAPaletteEntryWithAnUndeclaredMember() {
		var row = BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]);
		var entries = (ListTag) row.get(BlockSectionFormat.PALETTE);
		((CompoundTag) entries.get(0)).putInt("x", 0);

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row));
	}

	@Test
	void rejectsAPropertyValueThatIsNotAString() {
		var row = BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]);
		var entries = (ListTag) row.get(BlockSectionFormat.PALETTE);
		((CompoundTag) ((CompoundTag) entries.get(0)).get(BlockSectionFormat.PROPERTIES)).putInt("axis", 1);

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row));
	}

	@Test
	void rejectsASectionOutsideTheDestinationHeight() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(32, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));

		assertThrows(IllegalArgumentException.class,
			() -> BlockSectionFormat.decode(blocks, -16, 2));
	}

	@Test
	void rejectsASectionThatIsNotOnASectionBoundary() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(1, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decode(blocks, 0, 2));
	}

	@Test
	void rejectsDuplicateOrUnorderedRows() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:dirt"), new int[BlockSectionFormat.CELLS]));

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decode(blocks, 0, 2));
	}

	@Test
	void acceptsRowsInAscendingOrder() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(-16, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:dirt"), new int[BlockSectionFormat.CELLS]));

		assertEquals(2, BlockSectionFormat.decode(blocks, -16, 2).size());
	}

	@Test
	void thePairedWalkAcceptsACanonicalSectionList() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		var visited = new ArrayList<Integer>();

		BlockSectionFormat.differingSections(blocks, blocks, 0, 2, (y, before, after) -> visited.add(y));

		assertEquals(List.of(), visited);
	}

	@Test
	void thePairedWalkHandsOverOnlyTheRowsTheTwoListsDisagreeAbout() {
		var before = new ListTag();
		before.add(BlockSectionFormat.encode(-16, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		before.add(BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), stoneAt(4)));
		var after = new ListTag();
		after.add(BlockSectionFormat.encode(-16, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		after.add(BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), stoneAt(5)));
		var visited = new ArrayList<Integer>();

		BlockSectionFormat.differingSections(before, after, -16, 2, (y, left, right) -> visited.add(y));

		// The row both lists carry identically is checked and skipped: only the row that moved is handed over.
		assertEquals(List.of(0), visited);
	}

	@Test
	void thePairedWalkPairsARowOnlyOneListCarriesWithAnAbsentSection() {
		var before = new ListTag();
		var after = new ListTag();
		after.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		var seen = new ArrayList<String>();

		BlockSectionFormat.differingSections(before, after, 0, 2,
			(y, left, right) -> seen.add(y + " " + (left == null) + " " + (right == null)));

		assertEquals(List.of("0 true false"), seen);
	}

	@Test
	void thePairedWalkChecksARowBothListsCarryIdentically() {
		// The unused palette entry makes this row invalid, but the row is identical in both lists and the lists differ
		// only at the other section, so the refusal has to come from the check the skipped row still gets.
		var shared = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"),
			new int[BlockSectionFormat.CELLS]);
		var before = new ListTag();
		before.add(shared);
		before.add(BlockSectionFormat.encode(16, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		var after = new ListTag();
		after.add(shared);
		after.add(BlockSectionFormat.encode(16, palette("minecraft:dirt"), new int[BlockSectionFormat.CELLS]));

		assertThrows(IllegalArgumentException.class,
			() -> BlockSectionFormat.differingSections(before, after, 0, 2, (y, left, right) -> { }));
	}

	@Test
	void thePairedWalkChecksTheBeforeListAgainstItsOwnRules() {
		// Only the before list is unordered; the after list is a single canonical row. A walk that checked one list's
		// rows only as it paired them would let this through, because the pair it hands over is the valid section 0.
		var before = new ListTag();
		before.add(BlockSectionFormat.encode(16, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		before.add(BlockSectionFormat.encode(0, palette("minecraft:dirt"), new int[BlockSectionFormat.CELLS]));
		var after = new ListTag();
		after.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));

		assertThrows(IllegalArgumentException.class,
			() -> BlockSectionFormat.differingSections(before, after, 0, 2, (y, left, right) -> { }));
	}

	@Test
	void thePairedWalkChecksTheAfterListAgainstItsOwnRules() {
		// The mirror of the before-list case: only the after list is unordered, and the pair it hands over is valid.
		var before = new ListTag();
		before.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		var after = new ListTag();
		after.add(BlockSectionFormat.encode(16, palette("minecraft:dirt"), new int[BlockSectionFormat.CELLS]));
		after.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));

		assertThrows(IllegalArgumentException.class,
			() -> BlockSectionFormat.differingSections(before, after, 0, 2, (y, left, right) -> { }));
	}

	@Test
	void anEmptySectionListIsNotANegativeCount() {
		var before = new ListTag();
		var after = new ListTag();
		var visited = new ArrayList<Integer>();

		BlockSectionFormat.differingSections(before, after, 0, 0, (y, left, right) -> visited.add(y));

		assertEquals(List.of(), visited, "a chunk with no sections has nothing to hand over and no count to refuse");
	}

	@Test
	void theRowIndexIsThePositionOfThatSectionAndWhereAMissingOneBelongs() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		blocks.add(BlockSectionFormat.encode(16, palette("minecraft:dirt"), new int[BlockSectionFormat.CELLS]));

		assertEquals("minecraft:dirt", BlockSectionFormat.entryAt(blocks, 16, 0).state(),
			"the second row is found by its own height, not by the first row's");
		assertEquals(BlockSectionFormat.AIR, BlockSectionFormat.entryAt(blocks, 32, 0).state(),
			"a section past the list is air");
	}

	@Test
	void thePairedWalkPairsARowOnlyTheBeforeListCarriesWithAnAbsentSection() {
		// The other direction of the one-sided case: the section went back to all air, so the before row has no pair.
		var before = new ListTag();
		before.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		var after = new ListTag();
		var seen = new ArrayList<String>();

		BlockSectionFormat.differingSections(before, after, 0, 2,
			(y, left, right) -> seen.add(y + " " + (left == null) + " " + (right == null)));

		assertEquals(List.of("0 false true"), seen);
	}

	@Test
	void validateRefusesAPaletteIndexOutsideThePalette() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[0] = 2;
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:andesite", "minecraft:stone"), cells);
		long[] data = ((net.minecraft.nbt.LongArrayTag) row.get(BlockSectionFormat.DATA)).getAsLongArray().clone();
		data[0] |= 3L;
		row.put(BlockSectionFormat.DATA, new net.minecraft.nbt.LongArrayTag(data));

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.validateSection(row));
	}

	@Test
	void acceptsARowWhoseLastEntryIsHeldOnlyByAnOddLeftoverCell() {
		// Five entries need three bits, so twenty-one cells fill a long and the twenty-first is the one cell of each long
		// that cannot be read two at a time. The last entry is held by that cell alone.
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell++) cells[cell] = cell % 4;
		cells[20] = 4;
		var row = BlockSectionFormat.encode(0, fiveEntries(), cells);

		assertEquals("minecraft:stone", BlockSectionFormat.decodeSection(row).entry(20).state(),
			"the odd-leftover cell counts as a use, so the last entry is not an unused palette entry");
	}

	@Test
	void rejectsAnIndexOutsideThePaletteInTheTailWord() {
		var row = BlockSectionFormat.encode(0, fiveEntries(), cyclingCells());
		long[] data = ((net.minecraft.nbt.LongArrayTag) row.get(BlockSectionFormat.DATA)).getAsLongArray().clone();
		assertEquals(196, data.length, "three bits leave one cell in the last long");
		data[195] = 5;
		row.put(BlockSectionFormat.DATA, new net.minecraft.nbt.LongArrayTag(data));

		assertEquals("snapshot block palette index out of range", refusal(row),
			"the last long carries a cell of its own, and its index is checked like every other");
	}

	@Test
	void rejectsAnIndexOutsideThePaletteInEitherPositionOfAPair() {
		assertEquals("snapshot block palette index out of range", refusal(outOfRangeAt(0)), "first cell of a pair");
		assertEquals("snapshot block palette index out of range", refusal(outOfRangeAt(1)), "second cell of a pair");
		assertEquals("snapshot block palette index out of range", refusal(outOfRangeAt(20)), "odd cell of a word");
	}

	@Test
	void validateRefusesAnUnusedPaletteEntry() {
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), new int[BlockSectionFormat.CELLS]);

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.validateSection(row));
	}

	@Test
	void thePairedWalkRefusesRowsThatAreNotInAscendingOrder() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:dirt"), new int[BlockSectionFormat.CELLS]));

		// Rows equal as tags, so no pair is handed over: the refusal has to come from the check, not the walk.
		assertThrows(IllegalArgumentException.class,
			() -> BlockSectionFormat.differingSections(blocks, blocks, 0, 2, (y, left, right) -> { }));
	}

	@Test
	void everyPaletteWidthDecodesThroughTheCellWalk() {
		// Every width the cell walk takes a different shape at: one word of pairs, an odd word with one cell left over,
		// a last word that is shorter than the others, and a palette too wide to hold its entries in one word's bits.
		for (int size : new int[] {2, 3, 5, 9, 17, 33, 63, 64, 65, 256, 4096}) {
			int[] cells = new int[BlockSectionFormat.CELLS];
			for (int cell = 0; cell < cells.length; cell++) cells[cell] = cell % size;
			var row = BlockSectionFormat.encode(-16, widePalette(size), cells);

			var decoded = BlockSectionFormat.decodeSection(row);

			assertEquals(size, decoded.palette().size(), "width " + size);
			assertTrue(java.util.Arrays.equals(cells, decoded.cells()), "width " + size);
			BlockSectionFormat.validateSection(row);
		}
	}

	@Test
	void acceptsAnEntryOnlyTheLastWordHolds() {
		// One cell of the section's last word is the only cell that holds the palette's last entry, so a walk that
		// stopped at the words a whole number of cells fills would refuse a canonical row.
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[100] = 1;
		cells[200] = 2;
		cells[300] = 3;
		cells[BlockSectionFormat.CELLS - 1] = 4;
		var row = BlockSectionFormat.encode(0, widePalette(5), cells);

		var decoded = BlockSectionFormat.decodeSection(row);

		assertEquals(4, decoded.cells()[BlockSectionFormat.CELLS - 1]);
	}

	@Test
	void refusesAnIndexOutsideThePaletteInTheLastWord() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell++) cells[cell] = cell % 5;
		cells[BlockSectionFormat.CELLS - 1] = 5;
		var row = BlockSectionFormat.encode(0, widePalette(5), cells);

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.validateSection(row));
	}

	@Test
	void refusesAnIndexOutsideAWidePalette() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell++) cells[cell] = cell % 65;
		cells[7] = 65;
		var row = BlockSectionFormat.encode(0, widePalette(65), cells);

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.validateSection(row));
	}

	@Test
	void refusesAnEntryNoCellHoldsOfAWidePalette() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell++) cells[cell] = cell % 64;
		var row = BlockSectionFormat.encode(0, widePalette(65), cells);

		assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.validateSection(row));
	}

	/** A palette of {@code size} distinct states, in the canonical order the format requires. */
	private static List<BlockSectionFormat.PaletteEntry> widePalette(int size) {
		var palette = new ArrayList<BlockSectionFormat.PaletteEntry>(size);
		for (int index = 0; index < size; index++) {
			palette.add(new BlockSectionFormat.PaletteEntry(String.format("minecraft:s%04d", index), new CompoundTag()));
		}
		return palette;
	}

	private static int[] cyclingCells() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell++) cells[cell] = cell % 5;
		return cells;
	}

	/** A palette-5 row that uses every entry, except that the one cell under test holds an index past the palette. */
	private static CompoundTag outOfRangeAt(int cell) {
		int[] cells = cyclingCells();
		cells[cell] = 5;
		return BlockSectionFormat.encode(0, fiveEntries(), cells);
	}

	/** The message a row is refused with, which the range rule and the unused-entry rule do not share. */
	private static String refusal(CompoundTag row) {
		return assertThrows(IllegalArgumentException.class, () -> BlockSectionFormat.decodeSection(row)).getMessage();
	}

	private static List<BlockSectionFormat.PaletteEntry> fiveEntries() {
		return palette("minecraft:air", "minecraft:andesite", "minecraft:dirt", "minecraft:granite",
			"minecraft:stone");
	}

	private static int[] stoneAt(int cell) {
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[cell] = 1;
		return cells;
	}

	private static List<BlockSectionFormat.PaletteEntry> paletteOfSize(int size) {
		String[] states = new String[size];
		for (int index = 0; index < size; index++) states[index] = String.format("minecraft:block%04d", index);
		return palette(states);
	}

	@Test
	void anEntryNoCellHoldsAnyMoreIsDroppedAndTheIndicesMoveWithIt() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[0] = 1;
		cells[1] = 2;
		cells[2] = 2;
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:dirt", "minecraft:stone"), cells));

		BlockSectionFormat.setState(blocks, 0, 0, "minecraft:stone", new CompoundTag());

		var section = BlockSectionFormat.decodeSection((CompoundTag) blocks.get(0));
		assertEquals(List.of("minecraft:air", "minecraft:stone"), states(section),
			"the entry nothing holds any more is dropped from the palette");
		assertEquals("minecraft:stone", section.entry(0).state());
		assertEquals("minecraft:stone", section.entry(1).state(), "and the cells that held stone still hold stone");
		assertEquals("minecraft:stone", section.entry(2).state(), "every cell that held stone moved down with it");
	}

	@Test
	void aSingleEntryPaletteNeedsNoDataAtAll() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		var row = BlockSectionFormat.encode(0, palette("minecraft:stone"), cells);

		assertFalse(row.contains(BlockSectionFormat.DATA), "one entry has no index to pack");
		assertEquals(0, BlockSectionFormat.pack(cells, 1).length, "and no data to hand out");
		assertEquals("minecraft:stone", BlockSectionFormat.decodeSection(row).entry(0).state());
	}

	@Test
	void aPaletteTooWideForOneWordStillChecksEveryCell() {
		for (int size : new int[] {65, 70, 255, 256}) {
			int[] cells = new int[BlockSectionFormat.CELLS];
			for (int cell = 0; cell < cells.length; cell++) cells[cell] = cell % size;
			BlockSectionFormat.validateSection(BlockSectionFormat.encode(0, paletteOfSize(size), cells));

			if (size != 65) continue;
			int[] outOfRange = cells.clone();
			outOfRange[BlockSectionFormat.CELLS - 1] = size - 1;
			BlockSectionFormat.validateSection(BlockSectionFormat.encode(0, paletteOfSize(size), outOfRange));
		}
	}

	/**
	 * The pair table is memoized once per palette size per JVM, so only the test that builds a size
	 * first executes the code that builds it. These sizes are load-bearing: no other test may use 11,
	 * 23 or 47, or the build-path mutants this test kills silently become survivors again.
	 */
	@Test
	void everyPairOfIndicesAtEveryWidthIsJudgedAgainstThePalette() {
		for (int size : new int[] {11, 23, 47}) {
			int bits = BlockSectionFormat.bits(size);
			int mask = (1 << bits) - 1;
			int[] base = new int[BlockSectionFormat.CELLS];
			for (int cell = 0; cell < base.length; cell++) base[cell] = cell % size;
			for (int pair = 0; pair < 1 << (bits + bits); pair++) {
				int first = pair & mask;
				int second = pair >>> bits;
				int[] cells = base.clone();
				cells[0] = first;
				cells[1] = second;
				var row = BlockSectionFormat.encode(0, paletteOfSize(size), cells);
				String where = "palette of " + size + ", pair (" + first + "," + second + ")";
				if (first < size && second < size) {
					BlockSectionFormat.validateSection(row);
				} else {
					assertEquals("snapshot block palette index out of range", refusal(row), where);
				}
			}
		}
	}

	@Test
	void everyPaletteWidthRefusesAnIndexJustOutsideIt() {
		for (int size : new int[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 15, 16, 17, 31, 32, 33, 64}) {
			int[] cells = new int[BlockSectionFormat.CELLS];
			for (int cell = 0; cell < cells.length; cell++) cells[cell] = cell % size;
			BlockSectionFormat.validateSection(BlockSectionFormat.encode(0, paletteOfSize(size), cells));
			// A power of two fills its width exactly, so one past the palette cannot be packed at all.
			if (size == 1 || Integer.bitCount(size) == 1) continue;

			for (int cell : new int[] {0, 1, 2, 3, 20, 21, 4094, 4095}) {
				int[] outOfRange = cells.clone();
				outOfRange[cell] = size;
				assertEquals("snapshot block palette index out of range",
					refusal(BlockSectionFormat.encode(0, paletteOfSize(size), outOfRange)),
					"palette of " + size + ", cell " + cell);
			}
		}
	}

	private static List<BlockSectionFormat.PaletteEntry> palette(String... states) {
		var palette = new ArrayList<BlockSectionFormat.PaletteEntry>(states.length);
		for (String state : states) palette.add(new BlockSectionFormat.PaletteEntry(state, new CompoundTag()));
		return palette;
	}

	private static List<String> states(BlockSectionFormat.Section section) {
		var states = new ArrayList<String>(section.palette().size());
		for (BlockSectionFormat.PaletteEntry entry : section.palette()) states.add(entry.state());
		return states;
	}

	/** A row whose palette fills several bits decodes through the pair table, which has to read every cell back. */
	@Test
	void aRowWithAMultiEntryPaletteDecodesThroughThePairTable() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < BlockSectionFormat.CELLS; cell++) cells[cell] = cell % 5;
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:andesite", "minecraft:dirt",
			"minecraft:granite", "minecraft:sand"), cells);

		var section = BlockSectionFormat.decodeSection(row);

		assertTrue(java.util.Arrays.equals(cells, section.cells()),
			"every cell of a five entry palette has to survive the pair table");
	}

	/** The last cell of a wide palette is inside it, and the pair table has to say so. */
	@Test
	void aRowThatUsesTheLastPaletteEntryDecodes() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < BlockSectionFormat.CELLS; cell++) cells[cell] = cell % 12;
		var states = new java.util.ArrayList<>(java.util.List.of("minecraft:air", "minecraft:andesite",
			"minecraft:dirt", "minecraft:granite", "minecraft:sand", "minecraft:stone", "minecraft:cobblestone",
			"minecraft:diorite", "minecraft:gravel", "minecraft:grass_block", "minecraft:oak_log",
			"minecraft:oak_planks"));
		java.util.Collections.sort(states);
		var row = BlockSectionFormat.encode(0, palette(states.toArray(String[]::new)), cells);

		var section = BlockSectionFormat.decodeSection(row);

		assertTrue(java.util.Arrays.equals(cells, section.cells()),
			"the highest index a twelve entry palette can hold is still inside it");
	}
}
