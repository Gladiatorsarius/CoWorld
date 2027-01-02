package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * The sectioned {@code blocks} encoding both endpoints share: one palette-encoded compound per section that holds a
 * non-air block, and no compound at all for a section that is all air.
 *
 * <p>This replaces the per-block row list of format 1's first two hash formats. A full-height chunk used to write
 * 98,304 compounds of {@code {x, y, z, state, properties}} - 8.1 MB on the benchmark box - and nearly all of that
 * was the coordinates and the state name repeated for every cell. A section row carries the section's palette once
 * and one palette index per cell, so a chunk of air and a handful of terrain states is a few tens of kilobytes, and
 * an all-air section costs nothing at all.
 *
 * <p>A row is {@code {y: Int, palette: List, data: LongArray}}: {@code y} is the absolute Y of the section's bottom,
 * the palette is a list of {@code {state: String, properties: Compound}} entries in canonical order, and
 * {@code data} packs one palette index per cell in canonical (y, z, x) order. A palette of one entry needs no data:
 * every cell holds that entry. The index width is derived from the palette size, never stored, so two encodings of
 * the same section cannot disagree about it.
 *
 * <p>Canonical order is what makes the hash a content hash. A palette is ordered by {@link #key}, the state name
 * followed by each property name and value in name order, so the order follows the chunk's content and not the
 * native palette's history. Two sections with the same cells encode to the same bytes whatever order their states
 * were first seen in, which is what lets the client's own capture match the server's digest.
 *
 * <p>Every rule is checked on decode, so a section has exactly one accepted encoding: entries strictly ordered by
 * key, every entry used by a cell, every index inside the palette, data of the one length the palette size implies,
 * every bit past the last cell of every long zero - not only of the last long, since a width that does not divide 64
 * leaves unused high bits in each of them - a row inside the destination's height, rows strictly ascending, and a
 * present row holding at least one non-air cell, where air means {@link #isAir}. A refusal is an
 * {@link IllegalArgumentException}; nothing here coerces, defaults or repairs.
 */
public final class BlockSectionFormat {
	/** Blocks along one section edge. */
	public static final int SECTION_HEIGHT = 16;
	/** Cells in one section, in canonical (y, z, x) order. */
	public static final int CELLS = 4096;
	/** The block state an absent section holds, and the state a palette names for an air cell. */
	public static final String AIR = "minecraft:air";
	/** The other two states a section counts as air, alongside {@link #AIR}. */
	private static final String CAVE_AIR = "minecraft:cave_air";
	private static final String VOID_AIR = "minecraft:void_air";
	/** Row member names. Both writers and the decoder read them here, so the row shape lives in one place. */
	static final String Y = "y";
	static final String PALETTE = "palette";
	static final String DATA = "data";
	static final String STATE = "state";
	static final String PROPERTIES = "properties";

	private static final PaletteEntry AIR_ENTRY = new PaletteEntry(AIR, new CompoundTag());
	/** An absent section's cells: every cell holds entry zero, which is the one entry its palette carries. */
	private static final int[] ABSENT_CELLS = new int[CELLS];
	/**
	 * The cell walk's pair table per palette size, built by the first row of that size: see {@link #pairTable(int)}.
	 */
	private static final AtomicReferenceArray<long[]> PAIR_TABLES = new AtomicReferenceArray<>(Long.SIZE);

	private BlockSectionFormat() {
	}

	/** One palette entry: the full namespaced state name and its declared property values. */
	public record PaletteEntry(String state, CompoundTag properties) {
		public PaletteEntry {
			properties = properties.copy();
		}

		/** A copy, so a caller cannot edit the entry through the tag it reads. */
		@Override
		public CompoundTag properties() {
			return properties.copy();
		}
	}

	/** A cell a walk reports, and whether the walk should go on. */
	@FunctionalInterface
	public interface CellVisitor {
		/** Visits one differing cell, in canonical cell order. Returns false to stop the walk. */
		boolean visit(int cell);
	}

	/** One present section: its absolute bottom Y, its canonical palette and one palette index per cell. */
	public record Section(int y, List<PaletteEntry> palette, int[] cells) {
		public Section {
			palette = List.copyOf(palette);
		}

		/** The palette entry one cell holds, addressed in canonical (y, z, x) order. */
		public PaletteEntry entry(int cell) {
			return palette.get(cells[cell]);
		}
	}

	/**
	 * True for the three vanilla states a section counts as empty, the ones {@code LevelChunkSection.hasOnlyAir()}
	 * reads through {@code BlockState.isAir()}. A palette that names only these holds no block, so no row carries it.
	 */
	public static boolean isAir(String state) {
		return AIR.equals(state) || CAVE_AIR.equals(state) || VOID_AIR.equals(state);
	}

	/**
	 * Visits every cell two sections disagree about, in canonical cell order, until the visitor stops the walk. The two
	 * sections' own Y is the caller's to pair; this compares cells only.
	 *
	 * <p>A cell is compared by the canonical key of the state it holds, so a palette in a different order cannot hide a
	 * difference and a property change is not mistaken for the same block. An absent section is air everywhere, which
	 * is how the format states an all-air section.
	 *
	 * <p>The keys are built once per palette entry, not once per cell, and two sections that carry the same palette
	 * compare plain palette indices, so a chunk that barely moved costs one pass over its cells and no key at all.
	 * Building a key per cell put a full-height chunk's walk at 7.2 ms on the measurement box, against 0.011 ms here.
	 */
	public static void differingCells(Section left, Section right, CellVisitor visitor) {
		if (left == null && right == null) return;
		int[] leftCells = left == null ? ABSENT_CELLS : left.cells();
		int[] rightCells = right == null ? ABSENT_CELLS : right.cells();
		if (left != null && right != null && left.palette().equals(right.palette())) {
			if (Arrays.equals(leftCells, rightCells)) return;
			for (int cell = 0; cell < CELLS; cell++) {
				if (leftCells[cell] == rightCells[cell]) continue;
				if (!visitor.visit(cell)) return;
			}
			return;
		}
		var shared = new HashMap<String, Integer>();
		int[] leftRanks = ranks(left == null ? List.of(AIR_ENTRY) : left.palette(), shared);
		int[] rightRanks = ranks(right == null ? List.of(AIR_ENTRY) : right.palette(), shared);
		for (int cell = 0; cell < CELLS; cell++) {
			if (leftRanks[leftCells[cell]] == rightRanks[rightCells[cell]]) continue;
			if (!visitor.visit(cell)) return;
		}
	}

	/** One palette's entries as ranks in a key order both palettes share, so two cells compare as two ints. */
	private static int[] ranks(List<PaletteEntry> palette, Map<String, Integer> ranks) {
		int[] out = new int[palette.size()];
		for (int index = 0; index < out.length; index++) {
			String key = key(palette.get(index));
			Integer known = ranks.get(key);
			if (known == null) {
				known = ranks.size();
				ranks.put(key, known);
			}
			out[index] = known;
		}
		return out;
	}

	/** A cell's position in its section's canonical (y, z, x) order. */
	public static int cellIndex(int x, int y, int z) {
		return (y << 8) | (z << 4) | x;
	}

	/** Bits one palette index needs; zero when the palette holds a single entry and needs no data at all. */
	public static int bits(int paletteSize) {
		if (paletteSize < 1) throw new IllegalArgumentException("a palette holds at least one entry");
		return paletteSize == 1 ? 0 : Integer.SIZE - Integer.numberOfLeadingZeros(paletteSize - 1);
	}

	/** The one data length a palette size implies. */
	public static int dataLength(int paletteSize) {
		int bits = bits(paletteSize);
		if (bits == 0) return 0;
		int perLong = Long.SIZE / bits;
		return (CELLS + perLong - 1) / perLong;
	}

	/** Packs one section's cells least-significant-bit first, without straddling two longs. */
	static long[] pack(int[] cells, int paletteSize) {
		int bits = bits(paletteSize);
		long[] data = new long[dataLength(paletteSize)];
		if (bits == 0) return data;
		int perLong = Long.SIZE / bits;
		for (int cell = 0; cell < CELLS; cell++) {
			data[cell / perLong] |= (long) cells[cell] << ((cell % perLong) * bits);
		}
		return data;
	}

	/**
	 * Reads one section's cells back, in the same order {@link #pack} wrote them. One long at a time and shifting it
	 * down, so a cell's position never costs a division: this runs on every decode of every section, and a division
	 * per cell was most of a root decode's time.
	 */
	static int[] unpack(long[] data, int paletteSize) {
		int bits = bits(paletteSize);
		int[] cells = new int[CELLS];
		if (bits == 0) return cells;
		int perLong = Long.SIZE / bits;
		long mask = (1L << bits) - 1;
		int cell = 0;
		for (long word : data) {
			for (int slot = 0; slot < perLong && cell < CELLS; slot++) {
				cells[cell++] = (int) (word & mask);
				word >>>= bits;
			}
		}
		return cells;
	}

	/**
	 * The canonical order key of one palette entry: state name, then each property name and value in name order.
	 *
	 * <p>Nearly every terrain state declares no property at all, and then the key is the state name itself: sorting
	 * nothing was most of what the palette parse spent on a row, which is what an unchanged chunk's delta pays.
	 */
	public static String key(String state, CompoundTag properties) {
		if (properties.isEmpty()) return state;
		var sorted = new TreeMap<String, String>();
		for (String name : properties.keySet()) {
			if (!(properties.get(name) instanceof StringTag value)) {
				throw new IllegalArgumentException("snapshot block property is not a string");
			}
			sorted.put(name, value.value());
		}
		return keyOfOrdered(state, sorted);
	}

	/** The same key for a state whose properties a caller already holds as strings, in any order. */
	public static String key(String state, Map<String, String> properties) {
		return keyOfOrdered(state, new TreeMap<>(properties));
	}

	/** The key of a state whose properties are already in name order, so nothing is sorted twice. */
	private static String keyOfOrdered(String state, Map<String, String> ordered) {
		if (ordered.isEmpty()) return state;
		var key = new StringBuilder(state);
		for (var property : ordered.entrySet()) {
			key.append('\u0000').append(property.getKey()).append('\u0000').append(property.getValue());
		}
		return key.toString();
	}

	/**
	 * Decodes and validates every row of one chunk's section list, in the order the list carries them. A section the
	 * list does not name is all air; this returns only the sections it names.
	 */
	public static List<Section> decode(ListTag blocks, int minY, int sectionCount) {
		var sections = new ArrayList<Section>(blocks.size());
		forEachRow(blocks, minY, sectionCount, row -> sections.add(decodeSection(row)));
		return List.copyOf(sections);
	}

	/**
	 * Checks every rule {@link #decode} checks, and materialises no cell array: what a chunk that did not move owes.
	 */
	public static void validate(ListTag blocks, int minY, int sectionCount) {
		forEachRow(blocks, minY, sectionCount, BlockSectionFormat::validateSection);
	}

	/** A pair of sections one chunk's two lists disagree about, at the Y they sit at; either side may be absent. */
	@FunctionalInterface
	public interface SectionPairVisitor {
		/** Visits one disagreeing pair, in ascending section Y. */
		void visit(int sectionY, Section before, Section after);
	}

	/**
	 * Walks the section lists of two captures of one chunk together, in ascending section Y, checking every rule
	 * {@link #decode} checks on both, and hands only the pairs that disagree to the visitor.
	 *
	 * <p>A row both lists carry identically holds the same cells on both sides, so no cell of it can differ: it is
	 * checked and skipped, and no cell array is built for it. A row only one list carries is decoded and paired with
	 * an absent section, which is air everywhere. The encoding of a section is unique, so two rows that are equal as
	 * tags are the same section and two that differ are not.
	 */
	public static void differingSections(ListTag before, ListTag after, int minY, int sectionCount,
			SectionPairVisitor visitor) {
		forEachRow(before, minY, sectionCount, row -> { });
		forEachRow(after, minY, sectionCount, row -> { });
		int leftAt = 0;
		int rightAt = 0;
		while (leftAt < before.size() || rightAt < after.size()) {
			int leftY = leftAt < before.size() ? yOf(before.get(leftAt)) : Integer.MAX_VALUE;
			int rightY = rightAt < after.size() ? yOf(after.get(rightAt)) : Integer.MAX_VALUE;
			int y = Math.min(leftY, rightY);
			var left = leftY == y ? (CompoundTag) before.get(leftAt++) : null;
			var right = rightY == y ? (CompoundTag) after.get(rightAt++) : null;
			if (left != null && right != null && left.equals(right)) {
				validateSection(left);
				continue;
			}
			visitor.visit(y, left == null ? null : decodeSection(left), right == null ? null : decodeSection(right));
		}
	}

	/** Walks one chunk's section list in the order the list carries it, checking the row order and the height. */
	private static void forEachRow(ListTag blocks, int minY, int sectionCount, java.util.function.Consumer<CompoundTag> visit) {
		if (sectionCount < 0) throw new IllegalArgumentException("negative section count");
		long top = (long) minY + (long) sectionCount * SECTION_HEIGHT - 1;
		int previous = 0;
		boolean first = true;
		for (int index = 0; index < blocks.size(); index++) {
			if (!(blocks.get(index) instanceof CompoundTag row)) {
				throw new IllegalArgumentException("invalid snapshot block section " + index);
			}
			int y = yOf(row);
			if (y < minY || y > top || (y & (SECTION_HEIGHT - 1)) != 0) {
				throw new IllegalArgumentException("snapshot block section outside the destination height");
			}
			if (!first && y <= previous) {
				throw new IllegalArgumentException("duplicate or unordered snapshot block section");
			}
			previous = y;
			first = false;
			visit.accept(row);
		}
	}

	/** Decodes and validates one section row. */
	public static Section decodeSection(CompoundTag row) {
		Parsed parsed = parse(row);
		checkIndices(parsed.data(), parsed.palette().size());
		return new Section(parsed.y(), parsed.palette(), unpack(parsed.data(), parsed.palette().size()));
	}

	/** Checks one section row's every rule, and builds no cell array. */
	public static void validateSection(CompoundTag row) {
		Parsed parsed = parse(row);
		checkIndices(parsed.data(), parsed.palette().size());
	}

	/** One row's Y, canonical palette and packed cells, before the cell walk: what both entry points share. */
	private record Parsed(int y, List<PaletteEntry> palette, long[] data) {
	}

	/** Parses and checks one row, up to the cell walk {@link #checkIndices} does. */
	private static Parsed parse(CompoundTag row) {
		if (!(row.get(Y) instanceof IntTag y)) throw new IllegalArgumentException("invalid snapshot block section");
		if (!(row.get(PALETTE) instanceof ListTag entries) || entries.isEmpty() || entries.size() > CELLS) {
			throw new IllegalArgumentException("invalid snapshot block palette");
		}
		var palette = new ArrayList<PaletteEntry>(entries.size());
		String previous = null;
		for (Tag node : entries) {
			if (!(node instanceof CompoundTag entry) || entry.size() != 2
				|| !(entry.get(STATE) instanceof StringTag state)
				|| !(entry.get(PROPERTIES) instanceof CompoundTag properties)) {
				throw new IllegalArgumentException("invalid snapshot block palette entry");
			}
			String key = key(state.value(), properties);
			if (previous != null && previous.compareTo(key) >= 0) {
				throw new IllegalArgumentException("duplicate or unordered snapshot block palette entry");
			}
			previous = key;
			palette.add(new PaletteEntry(state.value(), properties));
		}
		int bits = bits(palette.size());
		if (row.size() != (bits == 0 ? 2 : 3)) throw new IllegalArgumentException("invalid snapshot block section members");
		long[] packed = new long[0];
		if (bits != 0) {
			if (!(row.get(DATA) instanceof LongArrayTag data)) {
				throw new IllegalArgumentException("invalid snapshot block section data");
			}
			packed = data.getAsLongArray();
			if (packed.length != dataLength(palette.size()) || !paddingIsZero(packed, palette.size())) {
				throw new IllegalArgumentException("invalid snapshot block section data");
			}
		}
		if (holdsNoBlock(palette)) throw new IllegalArgumentException("snapshot carries an all-air block section");
		return new Parsed(y.value(), palette, packed);
	}

	/**
	 * Checks every index is inside the palette and every entry is held by a cell, walking the packed words instead of a
	 * materialised cell array: this is the rule pass an unchanged chunk's delta pays, and it writes nothing.
	 *
	 * <p>A palette of at most 63 entries keeps the used set in one word's bits, and its two-cell pairs are read through
	 * {@link #pairTable(int)}: a cell then costs half a table load and half an or, where shifting each cell out of the word
	 * and storing its flag cost four fifths of the rule pass. A palette wider than 63 entries cannot hold its entries in
	 * one word, so it keeps a flag per entry; no terrain section carries one.
	 */
	private static void checkIndices(long[] data, int paletteSize) {
		if (needsWidePalette(paletteSize)) {
			checkWidePaletteIndices(data, paletteSize);
			return;
		}
		int bits = bits(paletteSize);
		if (bits == 0) return;
		long[] pairs = pairTable(paletteSize);
		int perLong = Long.SIZE / bits;
		int pairBits = bits + bits;
		long pairMask = (1L << pairBits) - 1;
		long mask = (1L << bits) - 1;
		long used = 0;
		// The words a whole number of cells fills, then the one word the cells past them sit in, so no cell pays for
		// a test of the cell count.
		int full = CELLS / perLong;
		for (int word = 0; word < full; word++) {
			long packed = data[word];
			for (int pair = 0; pair < perLong / 2; pair++) {
				long found = pairs[(int) (packed & pairMask)];
				if (isRefusedPair(found)) {
					throw new IllegalArgumentException("snapshot block palette index out of range");
				}
				used |= found;
				packed >>>= pairBits;
			}
			if ((perLong & 1) != 0) {
				int index = (int) (packed & mask);
				if (index >= paletteSize) {
					throw new IllegalArgumentException("snapshot block palette index out of range");
				}
				used |= 1L << index;
			}
		}
		int tail = full * perLong;
		if (tail < CELLS) {
			long packed = data[full];
			for (int cell = tail; cell < CELLS; cell++) {
				int index = (int) (packed & mask);
				if (index >= paletteSize) {
					throw new IllegalArgumentException("snapshot block palette index out of range");
				}
				used |= 1L << index;
				packed >>>= bits;
			}
		}
		if (used != (1L << paletteSize) - 1) {
			throw new IllegalArgumentException("unused snapshot block palette entry");
		}
	}

	/**
	 * Whether a palette is too wide to hold one bit per entry in a single word. A palette of exactly sixty-three
	 * entries fits either walk and both answer the same, so the comparison's own boundary is excluded by name.
	 */
	private static boolean needsWidePalette(int paletteSize) {
		return paletteSize > Long.SIZE - 1;
	}

	/** Whether the pair table refused a pair, its -1 for a pair with a cell outside the palette. */
	private static boolean isRefusedPair(long found) {
		return found < 0;
	}

	/**
	 * The cell walk's pair table for one palette size: entry {@code pair} holds the two bits that size's two packed
	 * indices set, or -1 when one of them is outside the palette, so one load answers both the range rule and the used
	 * entry. A table is a function of the size alone and never changes, so the first row of a size builds it and every
	 * later row reads the one that was published.
	 */
	private static long[] pairTable(int paletteSize) {
		long[] known = PAIR_TABLES.get(paletteSize);
		if (known != null) return known;
		long[] table = buildPairTable(paletteSize);
		PAIR_TABLES.compareAndSet(paletteSize, null, table);
		return table;
	}

	/** The table itself, without the memo: entry {@code pair} holds the two bits its indices set, or -1. */
	static long[] buildPairTable(int paletteSize) {
		int bits = bits(paletteSize);
		int fieldMask = (1 << bits) - 1;
		var table = new long[1 << (bits + bits)];
		for (int pair = 0; pair < table.length; pair++) {
			int first = pair & fieldMask;
			int second = pair >>> bits;
			table[pair] = first >= paletteSize || second >= paletteSize ? -1L : (1L << first) | (1L << second);
		}
		return table;
	}

	/** The same rule pass for a palette too wide to hold its entries in one word's bits. */
	private static void checkWidePaletteIndices(long[] data, int paletteSize) {
		int bits = bits(paletteSize);
		boolean[] used = new boolean[paletteSize];
		int perLong = Long.SIZE / bits;
		long mask = (1L << bits) - 1;
		int cell = 0;
		for (long word : data) {
			for (int slot = 0; slot < perLong && cell < CELLS; slot++) {
				int index = (int) (word & mask);
				if (index >= paletteSize) {
					throw new IllegalArgumentException("snapshot block palette index out of range");
				}
				used[index] = true;
				word >>>= bits;
				cell++;
			}
		}
		for (boolean one : used) {
			if (!one) throw new IllegalArgumentException("unused snapshot block palette entry");
		}
	}

	/** The palette entry one cell of one absolute section holds, or air when the list does not name that section. */
	public static PaletteEntry entryAt(ListTag blocks, int sectionY, int cell) {
		int at = rowIndex(blocks, sectionY);
		if (at >= blocks.size() || yOf(blocks.get(at)) != sectionY) return AIR_ENTRY;
		return decodeSection((CompoundTag) blocks.get(at)).entry(cell);
	}

	/**
	 * Writes one cell's state into a chunk's section list and keeps the encoding canonical: the palette stays in key
	 * order and the indices move with it, an entry no cell holds any more is dropped, a section the list did not name
	 * is created, and a section that this leaves all air is removed again. The list keeps its ascending row order.
	 */
	public static void setState(ListTag blocks, int sectionY, int cell, String state, CompoundTag properties) {
		int at = rowIndex(blocks, sectionY);
		boolean present = at < blocks.size() && yOf(blocks.get(at)) == sectionY;
		Section section = present ? decodeSection((CompoundTag) blocks.get(at))
			: new Section(sectionY, List.of(AIR_ENTRY), new int[CELLS]);
		var palette = new ArrayList<>(section.palette());
		int[] cells = section.cells().clone();
		String key = key(state, properties);
		int index = 0;
		while (index < palette.size() && key(palette.get(index)).compareTo(key) < 0) index++;
		if (index == palette.size() || !key(palette.get(index)).equals(key)) {
			palette.add(index, new PaletteEntry(state, properties));
			for (int other = 0; other < CELLS; other++) {
				if (cells[other] >= index) cells[other]++;
			}
		}
		cells[cell] = index;
		prune(palette, cells);
		if (holdsNoBlock(palette)) {
			if (present) blocks.remove(at);
			return;
		}
		CompoundTag row = encode(sectionY, palette, cells);
		if (present) {
			blocks.set(at, row);
		} else {
			blocks.add(at, row);
		}
	}

	/** The canonical row of one section, for a caller that edits a decoded root rather than a live chunk. */
	public static CompoundTag encode(int sectionY, List<PaletteEntry> palette, int[] cells) {
		var row = new CompoundTag();
		row.putInt(Y, sectionY);
		var entries = new ListTag();
		for (PaletteEntry entry : palette) {
			var node = new CompoundTag();
			node.putString(STATE, entry.state());
			node.put(PROPERTIES, entry.properties);
			entries.add(node);
		}
		row.put(PALETTE, entries);
		if (bits(palette.size()) > 0) row.put(DATA, new LongArrayTag(pack(cells, palette.size())));
		return row;
	}

	/** The canonical key of one palette entry, the order {@link #key(String, CompoundTag)} defines. */
	private static String key(PaletteEntry entry) {
		return key(entry.state, entry.properties);
	}

	/**
	 * True when every bit past the last cell of every long is zero, as the one accepted encoding requires. A width that
	 * does not divide 64 leaves unused high bits in each long, and the last long may carry fewer cells than the others.
	 */
	private static boolean paddingIsZero(long[] data, int paletteSize) {
		int bits = bits(paletteSize);
		int perLong = Long.SIZE / bits;
		for (int word = 0; word < data.length; word++) {
			int usedBits = Math.min(perLong, CELLS - word * perLong) * bits;
			long mask = usedBits == Long.SIZE ? -1L : (1L << usedBits) - 1;
			if ((data[word] & ~mask) != 0) return false;
		}
		return true;
	}

	/** True when every palette entry is an air state, so the section holds no block and carries no row. */
	private static boolean holdsNoBlock(List<PaletteEntry> palette) {
		for (PaletteEntry entry : palette) {
			if (!isAir(entry.state())) return false;
		}
		return true;
	}

	/** The row index of one section, which is also where a missing section's row belongs. */
	private static int rowIndex(ListTag blocks, int sectionY) {
		int at = 0;
		while (at < blocks.size() && yOf(blocks.get(at)) < sectionY) at++;
		return at;
	}

	private static int yOf(Tag row) {
		if (!(row instanceof CompoundTag compound) || !(compound.get(Y) instanceof IntTag y)) {
			throw new IllegalArgumentException("invalid snapshot block section");
		}
		return y.value();
	}

	/** Drops the palette entries no cell holds and moves the indices down with them, so the palette stays canonical. */
	private static void prune(List<PaletteEntry> palette, int[] cells) {
		boolean[] used = new boolean[palette.size()];
		int kept = 0;
		for (int cell = 0; cell < CELLS; cell++) {
			if (used[cells[cell]]) continue;
			used[cells[cell]] = true;
			kept++;
		}
		if (kept == palette.size()) return;
		int[] moved = new int[palette.size()];
		for (int index = 0, next = 0; index < palette.size(); index++) moved[index] = used[index] ? next++ : -1;
		for (int cell = 0; cell < CELLS; cell++) cells[cell] = moved[cells[cell]];
		var compacted = new ArrayList<PaletteEntry>(kept);
		for (int index = 0; index < palette.size(); index++) {
			if (used[index]) compacted.add(palette.get(index));
		}
		palette.clear();
		palette.addAll(compacted);
	}
}
