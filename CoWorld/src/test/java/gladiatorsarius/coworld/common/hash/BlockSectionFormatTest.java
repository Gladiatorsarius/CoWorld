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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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

	@Test
	void theDataLengthRoundsUpToTheWordTheLastCellSitsIn() {
		// Eight bits a cell is eight cells a word, so a section's cells are exactly 512 words and nothing is rounded up.
		assertEquals(512, BlockSectionFormat.dataLength(200), "a width that divides the cells evenly needs no extra word");
		// Three bits a cell is twenty-one cells a word, so the same cells need 196 words and the last is partly used.
		assertEquals(196, BlockSectionFormat.dataLength(5));
		assertEquals(0, BlockSectionFormat.dataLength(1), "one entry means every cell holds it and there is no data");
	}

	@Test
	void aStateWithNoPropertiesIsItsOwnKey() {
		assertEquals("minecraft:stone", BlockSectionFormat.key("minecraft:stone", java.util.Map.of()),
			"a state with no properties needs no separator at all");
		assertEquals("minecraft:oak_stairs\u0000facing\u0000east",
			BlockSectionFormat.key("minecraft:oak_stairs", java.util.Map.of("facing", "east")));
	}

	@Test
	void aSingleEntryPalettePacksNoWords() {
		assertArrayEquals(new long[0], BlockSectionFormat.pack(new int[BlockSectionFormat.CELLS], 1),
			"one entry means every cell holds it, so there is nothing to pack");
	}

	@Test
	void theEntryOfACellComesFromTheRowThatNamesItsSection() {
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[3] = 1;
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		blocks.add(BlockSectionFormat.encode(16, palette("minecraft:air", "minecraft:stone"), cells));

		assertEquals("minecraft:stone", BlockSectionFormat.entryAt(blocks, 16, 3).state(),
			"the row for that section, not the one before it");
		assertEquals("minecraft:air", BlockSectionFormat.entryAt(blocks, 32, 3).state(),
			"a section the list does not name is air");
	}

	@Test
	void thePairedCellsWalkNamesOnlyTheCellsTwoSectionsOfOnePaletteDisagreeAbout() {
		var shared = palette("minecraft:air", "minecraft:stone");
		int[] left = new int[BlockSectionFormat.CELLS];
		int[] right = new int[BlockSectionFormat.CELLS];
		right[7] = 1;
		right[9] = 1;
		var visited = new ArrayList<Integer>();
		BlockSectionFormat.differingCells(new BlockSectionFormat.Section(0, shared, left),
			new BlockSectionFormat.Section(0, shared, right), cell -> {
				visited.add(cell);
				return true;
			});

		assertEquals(List.of(7, 9), visited, "only the cells that disagree, in cell order");
	}

	@Test
	void aVisitorThatAnswersFalseStopsThePairedCellsWalk() {
		var shared = palette("minecraft:air", "minecraft:stone");
		int[] left = new int[BlockSectionFormat.CELLS];
		int[] right = new int[BlockSectionFormat.CELLS];
		right[7] = 1;
		right[9] = 1;
		var visited = new ArrayList<Integer>();
		BlockSectionFormat.differingCells(new BlockSectionFormat.Section(0, shared, left),
			new BlockSectionFormat.Section(0, shared, right), cell -> {
				visited.add(cell);
				return false;
			});

		assertEquals(List.of(7), visited, "a visitor that stops the walk is not called again");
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

	@Test
	void rejectsAnUnusedFirstEntryRatherThanCountingTheZeroPair() {
		// Four entries need two bits, sixteen cells a word and an even word, so every cell is read as one of eight pairs.
		// No cell holds the first entry: a walk that read one pair past the word's eight would see the zero pair and
		// count that entry as used.
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell++) cells[cell] = 1 + cell % 3;
		var row = BlockSectionFormat.encode(0, widePalette(4), cells);

		assertEquals("unused snapshot block palette entry", refusal(row));
	}

	@Test
	void rejectsAnUnusedFirstEntryRatherThanCountingTheOddLeftoverCell() {
		// Eight entries need three bits, twenty-one cells a word: the word's last cell is read on its own. A walk that
		// read one cell past the last word would take the zero that follows the section's cells for the first entry.
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell++) cells[cell] = 1 + cell % 7;
		var row = BlockSectionFormat.encode(0, widePalette(8), cells);

		assertEquals("unused snapshot block palette entry", refusal(row));
	}

	@Test
	void theTailWordIsReadDownFromItsFirstCellAndNotUp() {
		// Seventeen entries need five bits and twelve cells a word, so the last word carries four cells. Entries one to
		// three are held by that word alone: a walk that shifted its cells up instead of down would read the first cell
		// four times and leave those three entries unused.
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int entry = 4; entry < 17; entry++) cells[entry] = entry;
		cells[BlockSectionFormat.CELLS - 4] = 0;
		cells[BlockSectionFormat.CELLS - 3] = 1;
		cells[BlockSectionFormat.CELLS - 2] = 2;
		cells[BlockSectionFormat.CELLS - 1] = 3;
		var row = BlockSectionFormat.encode(0, widePalette(17), cells);

		assertEquals("minecraft:s0003", BlockSectionFormat.decodeSection(row).entry(BlockSectionFormat.CELLS - 1).state(),
			"the last word's cells are all read, and the row is canonical");
	}

	@Test
	void aWidePaletteWalkDoesNotCountAnEntryNoCellHolds() {
		// Sixty-four entries need six bits and ten cells a word. No cell holds the first entry: a walk that read one
		// cell past the word's ten, or that stepped the cell count backwards, would read the zero word and count it.
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell++) cells[cell] = 1 + cell % 63;
		var row = BlockSectionFormat.encode(0, widePalette(64), cells);

		assertEquals("unused snapshot block palette entry", refusal(row));
	}

	@Test
	void anEmptySectionListFitsAChunkOfNoSections() {
		BlockSectionFormat.validate(new ListTag(), 0, 0);
	}

	@Test
	void aRowSitsAtTheBottomOfTheDestinationHeight() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(-16, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));

		BlockSectionFormat.validate(blocks, -16, 2);
	}

	@Test
	void thePairedWalkChecksTheAfterListAgainstItsOwnRules() {
		// Only the after list is unordered; the before list is a single canonical row.
		var before = new ListTag();
		before.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));
		var after = new ListTag();
		after.add(BlockSectionFormat.encode(16, palette("minecraft:dirt"), new int[BlockSectionFormat.CELLS]));
		after.add(BlockSectionFormat.encode(0, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));

		assertThrows(IllegalArgumentException.class,
			() -> BlockSectionFormat.differingSections(before, after, 0, 2, (y, left, right) -> { }));
	}

	@Test
	void anAbsentSectionIsAirWhateverOrderTheOtherPaletteNames() {
		// The right palette names stone first, so its index 0 is not air: comparing indices against the absent
		// section's all-zero cells would call every stone cell equal and every air cell different.
		var right = palette("minecraft:stone", "minecraft:air");
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[5] = 1;
		var visited = new ArrayList<Integer>();

		BlockSectionFormat.differingCells(null, new BlockSectionFormat.Section(0, right, cells), cell -> {
			visited.add(cell);
			return true;
		});

		assertEquals(BlockSectionFormat.CELLS - 1, visited.size(), "every cell but the one that holds air");
		assertFalse(visited.contains(5));
	}

	@Test
	void rejectsADuplicatePaletteEntry() {
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone", "minecraft:stone"),
			new int[BlockSectionFormat.CELLS]);

		assertEquals("duplicate or unordered snapshot block palette entry", refusal(row));
	}

	@Test
	void setStateDropsAMiddleEntryAndMovesTheIndicesAboveItDown() {
		// The dropped entry sits between two the section still holds, and the section holds more than one bit's worth
		// of entries, so a cell moved to a negative or an unmoved index lands outside the compacted palette.
		var blocks = new ListTag();
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[0] = 0;
		cells[1] = 1;
		cells[2] = 2;
		cells[3] = 3;
		blocks.add(BlockSectionFormat.encode(0,
			palette("minecraft:air", "minecraft:andesite", "minecraft:dirt", "minecraft:stone"), cells));

		BlockSectionFormat.setState(blocks, 0, 1, "minecraft:stone", new CompoundTag());

		var section = BlockSectionFormat.decodeSection((CompoundTag) blocks.get(0));
		assertEquals(List.of("minecraft:air", "minecraft:dirt", "minecraft:stone"), states(section));
		assertEquals("minecraft:stone", section.entry(1).state());
		assertEquals("minecraft:dirt", section.entry(2).state());
		assertEquals("minecraft:stone", section.entry(3).state());
	}

	@Test
	void thePairTableIsBuiltAgainWhenItsMemoHoldsNothing() throws Exception {
		// PIT runs every mutant of a class in one JVM, so the memo the first row publishes hides the build path from
		// every later run. Clearing it makes the build run again inside the test that needs it.
		var row = BlockSectionFormat.encode(0, palette("minecraft:air", "minecraft:stone"), stoneAt(0));
		java.lang.reflect.Field field = BlockSectionFormat.class.getDeclaredField("PAIR_TABLES");
		field.setAccessible(true);
		@SuppressWarnings("unchecked")
		var tables = (java.util.concurrent.atomic.AtomicReferenceArray<long[]>) field.get(null);
		for (int size = 0; size < tables.length(); size++) tables.set(size, null);

		BlockSectionFormat.validateSection(row);
		BlockSectionFormat.validateSection(row);
	}

	@Test
	void theBitsAPaletteWidthNeeds() {
		assertEquals(0, BlockSectionFormat.bits(1));
		assertEquals(1, BlockSectionFormat.bits(2));
		assertEquals(2, BlockSectionFormat.bits(3));
		assertEquals(2, BlockSectionFormat.bits(4));
		assertEquals(3, BlockSectionFormat.bits(5));
		assertEquals(6, BlockSectionFormat.bits(63));
		assertEquals(6, BlockSectionFormat.bits(64));
		assertEquals(7, BlockSectionFormat.bits(65));
	}

	@Test
	void aRowAtTheTopOfTheDestinationHeightIsInside() {
		var blocks = new ListTag();
		blocks.add(BlockSectionFormat.encode(16, palette("minecraft:stone"), new int[BlockSectionFormat.CELLS]));

		BlockSectionFormat.validate(blocks, 1, 1);
	}

	@Test
	void thePairedCellsWalkComparesKeysAcrossTwoDifferentPalettes() {
		// The two palettes name the same states in opposite order, so the same index is a different block on each
		// side: a walk that compared the indices because the palettes differ would name the wrong cells.
		var left = palette("minecraft:air", "minecraft:stone");
		var right = palette("minecraft:stone", "minecraft:air");
		int[] leftCells = new int[BlockSectionFormat.CELLS];
		int[] rightCells = new int[BlockSectionFormat.CELLS];
		rightCells[7] = 1;
		var visited = new ArrayList<Integer>();

		BlockSectionFormat.differingCells(new BlockSectionFormat.Section(0, left, leftCells),
			new BlockSectionFormat.Section(0, right, rightCells), cell -> {
				visited.add(cell);
				return true;
			});

		assertEquals(BlockSectionFormat.CELLS - 1, visited.size());
		assertFalse(visited.contains(7), "both sections hold air at cell 7");
	}

	@Test
	void aSectionWithNoPairIsComparedWithAir() {
		var left = palette("minecraft:stone", "minecraft:air");
		int[] leftCells = new int[BlockSectionFormat.CELLS];
		leftCells[3] = 1;
		var visited = new ArrayList<Integer>();

		BlockSectionFormat.differingCells(new BlockSectionFormat.Section(0, left, leftCells), null, cell -> {
			visited.add(cell);
			return true;
		});

		assertEquals(BlockSectionFormat.CELLS - 1, visited.size());
		assertFalse(visited.contains(3), "the one cell that holds air");
	}
}
