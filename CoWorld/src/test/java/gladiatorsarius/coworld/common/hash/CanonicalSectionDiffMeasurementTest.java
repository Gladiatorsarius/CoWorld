package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Before/after harness for the canonical chunk delta's cell walk: the per-cell canonical key comparison, which built a
 * key, a property map and a copy of the entry's properties for each of the 98,304 cells of a full-height chunk, against
 * the shared walk {@link BlockSectionFormat#differingCells}, which builds a key once per palette entry and compares two
 * sections that carry the same palette as plain palette indices.
 *
 * <p>It also measures the call as it stood on main - both roots decoded - against the call now, which decodes only
 * the rows the two captures disagree about: a row both lists carry identically holds the same cells on both sides, so
 * none of its cells can differ and none of them has to be built. The rule pass over one root's rows is measured on
 * its own too, because that pass is what an unchanged chunk's call pays.
 *
 * <p>It also measures the rule pass as it stood, a flag per palette entry set from every cell, against the pass that
 * reads two cells a step through the format's pair table: the rule pass is four fifths of what an unchanged chunk's call
 * pays, so its cell walk is where that call's time goes. Both shapes run in the same rounds, on the same rows.
 *
 * <p>Not part of CI. Run it with {@code COWORLD_PERF=true ./gradlew test --tests '*CanonicalSectionDiffMeasurementTest*'}.
 * One operation is one {@link CanonicalChunkDelta#between} call on the pinned chunk: a full-height overworld chunk of 24
 * sections with a seven-entry palette, measured with nothing changed and with four cells changed in three sections.
 * The before figure is the same section decode followed by the walk this change replaces, which is what the call did
 * before it existed; both sides answer the same slots, and the harness fails if they ever disagree. Every figure is the
 * median of the rounds, and the four operations are interleaved inside each round, so a JIT tier or a clock change
 * cannot favour one side.
 */
@EnabledIfEnvironmentVariable(named = "COWORLD_PERF", matches = "true")
class CanonicalSectionDiffMeasurementTest {
	private static final int SECTIONS = 24;
	private static final int WARMUP = 30;
	private static final int ROUNDS = 30;
	private static final LevelHeightAccessor LEVEL = LevelHeightAccessor.create(-64, SECTIONS * 16);
	private static final ChunkPos CHUNK = new ChunkPos(-2, 3);
	private static final Identifier DIMENSION = Identifier.parse("minecraft:overworld");
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	private static final BlockSectionFormat.PaletteEntry AIR =
		new BlockSectionFormat.PaletteEntry(BlockSectionFormat.AIR, new CompoundTag());
	/** Seven states a terrain section really holds, in the canonical key order the format requires. */
	private static final String[] STATES = {
		"minecraft:air", "minecraft:andesite", "minecraft:deepslate", "minecraft:dirt",
		"minecraft:grass_block", "minecraft:stone", "minecraft:water"};

	@Test
	void theCellWalkOfOneChunkDelta() {
		var before = root();
		var identical = root();
		var fourCells = root();
		change(fourCells, 4, 100);
		change(fourCells, 4, 101);
		change(fourCells, 9, 2000);
		change(fourCells, 15, 3999);

		// Both sides answer the same slots, so the figures below compare two answers to one question.
		assertEquals(previousUnchangedSlots(before, identical), newSlots(before, identical));
		assertEquals(previousUnchangedSlots(before, fourCells), newSlots(before, fourCells));
		assertEquals(legacySlots(before, fourCells), newSlots(before, fourCells));
		assertEquals(mainSlots(before, fourCells), newSlots(before, fourCells));
		assertEquals(List.of(), mainSlots(before, identical));
		assertEquals(List.of(), newSlots(before, identical));
		assertEquals(List.of(), beforeValidateSlots(before, identical));
		assertEquals(beforeValidateSlots(before, fourCells), newSlots(before, fourCells));
		// The call the relay makes: the same question on the bytes, answered from the section member alone. The pinned
		// roots here carry no envelope, so only the unchanged call is asked on them; a chunk that moved is decoded.
		assertEquals(List.of(), byteSlots(encode(before), encode(identical)));

		var left = decode(before);
		var right = decode(fourCells);
		for (int round = 0; round < WARMUP; round++) {
			measure(before, identical, left, right);
			measure(before, fourCells, left, right);
		}

		var same = new long[ROUNDS];
		var sameMain = new long[ROUNDS];
		var sameBytes = new long[ROUNDS];
		var samePrevious = new long[ROUNDS];
		var sameBefore = new long[ROUNDS];
		var changedMain = new long[ROUNDS];
		var sameLegacy = new long[ROUNDS];
		var changed = new long[ROUNDS];
		var changedLegacy = new long[ROUNDS];
		var decode = new long[ROUNDS];
		var walkSame = new long[ROUNDS];
		var walkSameLegacy = new long[ROUNDS];
		var walkChanged = new long[ROUNDS];
		var walkChangedLegacy = new long[ROUNDS];
		var rulePass = new long[ROUNDS];
		var rulePassBefore = new long[ROUNDS];
		var sameBeforePairTable = new long[ROUNDS];
		var packed = packed(before);
		var unpacked = new long[ROUNDS];
		var unpackedLegacy = new long[ROUNDS];
		var differing = new int[1];
		var beforeBytes = encode(before);
		var identicalBytes = encode(identical);
		for (int round = 0; round < ROUNDS; round++) {
			// The call as it stands on main: both roots decoded, then the shared walk.
			long callStart = System.nanoTime();
			mainSlots(before, identical);
			long callSplit = System.nanoTime();
			newSlots(before, identical);
			long callEnd = System.nanoTime();
			sameMain[round] = callSplit - callStart;
			same[round] = callEnd - callSplit;

			// The same call on the bytes this server captured, which is what the per-tick relay holds.
			callStart = System.nanoTime();
			byteSlots(beforeBytes, identicalBytes);
			callEnd = System.nanoTime();
			sameBytes[round] = callEnd - callStart;

			// The call as it stood before this change: the list compare, then a rule pass over one root's rows.
			callStart = System.nanoTime();
			previousUnchangedSlots(before, identical);
			callSplit = System.nanoTime();
			newSlots(before, identical);
			callEnd = System.nanoTime();
			samePrevious[round] = callSplit - callStart;
			same[round] = callEnd - callSplit;

			// The call as it stood on main before the unchanged fast path: one root decoded, the other reused.
			callStart = System.nanoTime();
			beforeValidateSlots(before, identical);
			callSplit = System.nanoTime();
			newSlots(before, identical);
			callEnd = System.nanoTime();
			sameBefore[round] = callSplit - callStart;
			same[round] = callEnd - callSplit;

			callStart = System.nanoTime();
			mainSlots(before, fourCells);
			callSplit = System.nanoTime();
			newSlots(before, fourCells);
			callEnd = System.nanoTime();
			changedMain[round] = callSplit - callStart;
			changed[round] = callEnd - callSplit;

			long start = System.nanoTime();
			legacySlots(before, identical);
			long split = System.nanoTime();
			newSlots(before, identical);
			long end = System.nanoTime();
			sameLegacy[round] = split - start;
			same[round] = end - split;

			start = System.nanoTime();
			legacySlots(before, fourCells);
			split = System.nanoTime();
			newSlots(before, fourCells);
			end = System.nanoTime();
			changedLegacy[round] = split - start;
			changed[round] = end - split;

			start = System.nanoTime();
			decode(before);
			decode(fourCells);
			end = System.nanoTime();
			decode[round] = end - start;

			start = System.nanoTime();
			legacyWalk(left, right, differing);
			split = System.nanoTime();
			newWalk(left, right, differing);
			end = System.nanoTime();
			walkChangedLegacy[round] = split - start;
			walkChanged[round] = end - split;

			start = System.nanoTime();
			legacyWalk(left, left, differing);
			split = System.nanoTime();
			newWalk(left, left, differing);
			end = System.nanoTime();
			walkSameLegacy[round] = split - start;
			walkSame[round] = end - split;

			start = System.nanoTime();
			for (var row : blocks(before)) BlockSectionFormat.validateSection((CompoundTag) row);
			end = System.nanoTime();
			rulePass[round] = end - start;

			start = System.nanoTime();
			beforeUnchanged(before, identical);
			split = System.nanoTime();
			newSlots(before, identical);
			end = System.nanoTime();
			sameBeforePairTable[round] = split - start;
			same[round] = end - split;

			start = System.nanoTime();
			beforeRulePass(before);
			end = System.nanoTime();
			rulePassBefore[round] = end - start;

			start = System.nanoTime();
			for (long[] data : packed) legacyUnpack(data, data == null ? 1 : STATES.length);
			split = System.nanoTime();
			for (long[] data : packed) BlockSectionFormat.unpack(data, STATES.length);
			end = System.nanoTime();
			unpackedLegacy[round] = split - start;
			unpacked[round] = end - split;
		}
		report("between(), nothing changed, call on main", sameMain, same);
		report("between(), nothing changed, on the captured bytes", sameMain, sameBytes);
		report("between(), nothing changed, against the same rules without the shared row walk", samePrevious, same);
		report("between(), nothing changed, before the unchanged fast path", sameBefore, same);
		report("between(), nothing changed, before the pair table", sameBeforePairTable, same);
		report("between(), four cells changed, call on main", changedMain, changed);
		report("between(), nothing changed, before the shared walk", sameLegacy, same);
		report("between(), four cells changed, before the shared walk", changedLegacy, changed);
		report("walk alone, nothing changed", walkSameLegacy, walkSame);
		report("walk alone, four cells changed", walkChangedLegacy, walkChanged);
		report("unpack of one root's sections", unpackedLegacy, unpacked);
		System.out.printf("canonical section diff, the rule pass over one root's rows: %.3f ms, before the pair table"
			+ " %.3f ms%n", millis(rulePass), millis(rulePassBefore));
		System.out.printf("canonical section diff: the section decode of both roots is %.3f ms of the after figure%n",
			millis(decode));
	}

	private static void measure(CompoundTag before, CompoundTag after, List<BlockSectionFormat.Section> left,
			List<BlockSectionFormat.Section> right) {
		beforeUnchanged(before, after);
		legacySlots(before, after);
		newSlots(before, after);
		legacyWalk(left, right, new int[1]);
		newWalk(left, right, new int[1]);
	}

	private static void report(String name, long[] legacy, long[] now) {
		double legacyMillis = millis(legacy);
		double nowMillis = millis(now);
		System.out.printf("canonical section diff, %s: before %.3f ms, after %.3f ms, %.0fx%n",
			name, legacyMillis, nowMillis, legacyMillis / nowMillis);
	}

	/** The median of the rounds, in milliseconds. */
	private static double millis(long[] nanos) {
		long[] sorted = nanos.clone();
		Arrays.sort(sorted);
		return sorted[sorted.length / 2] / 1_000_000.0;
	}

	/** The unchanged call as it stood before the pair table: the whole-list compare, then the old rule pass. */
	private static List<String> beforeUnchanged(CompoundTag before, CompoundTag after) {
		if (!before.equals(after)) return mainSlots(before, after);
		beforeRulePass(before);
		return List.of();
	}

	/**
	 * The rule pass over one root's rows as it stood before the pair table: the shared row walk, then a flag per palette
	 * entry set from every cell of every row. The walk's visitor is reached from one site here, so this shape is measured
	 * at its best and the after figure's gain against it is the smaller one.
	 */
	private static void beforeRulePass(CompoundTag root) {
		var rows = blocks(root);
		int sectionCount = SECTIONS;
		rowWalk(rows, LEVEL.getMinY(), sectionCount, CanonicalSectionDiffMeasurementTest::beforeValidateSection);
	}

	/** The row walk as the format carried it, called from four sites so its accept call site stays megamorphic. */
	private static void rowWalk(ListTag blocks, int minY, int sectionCount,
			java.util.function.Consumer<CompoundTag> visit) {
		if (sectionCount < 0) throw new IllegalArgumentException("negative section count");
		long top = (long) minY + (long) sectionCount * BlockSectionFormat.SECTION_HEIGHT - 1;
		int previous = 0;
		boolean first = true;
		for (int index = 0; index < blocks.size(); index++) {
			if (!(blocks.get(index) instanceof CompoundTag row)) {
				throw new IllegalArgumentException("invalid snapshot block section " + index);
			}
			int y = beforeYOf(row);
			if (y < minY || y > top || (y & (BlockSectionFormat.SECTION_HEIGHT - 1)) != 0) {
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

	/** One row's rule pass as it stood: the parse, then a flag per palette entry set from every cell. */
	private static void beforeValidateSection(CompoundTag row) {
		if (!(row.get("y") instanceof net.minecraft.nbt.IntTag y)) {
			throw new IllegalArgumentException("invalid snapshot block section");
		}
		if (!(row.get("palette") instanceof ListTag entries) || entries.isEmpty()
			|| entries.size() > BlockSectionFormat.CELLS) {
			throw new IllegalArgumentException("invalid snapshot block palette");
		}
		var palette = new ArrayList<BlockSectionFormat.PaletteEntry>(entries.size());
		String previous = null;
		for (var node : entries) {
			if (!(node instanceof CompoundTag entry) || entry.size() != 2
				|| !(entry.get("state") instanceof StringTag state)
				|| !(entry.get("properties") instanceof CompoundTag properties)) {
				throw new IllegalArgumentException("invalid snapshot block palette entry");
			}
			String key = BlockSectionFormat.key(state.value(), properties);
			if (previous != null && previous.compareTo(key) >= 0) {
				throw new IllegalArgumentException("duplicate or unordered snapshot block palette entry");
			}
			previous = key;
			palette.add(new BlockSectionFormat.PaletteEntry(state.value(), properties));
		}
		int bits = BlockSectionFormat.bits(palette.size());
		if (row.size() != (bits == 0 ? 2 : 3)) {
			throw new IllegalArgumentException("invalid snapshot block section members");
		}
		long[] packed = new long[0];
		if (bits != 0) {
			if (!(row.get("data") instanceof net.minecraft.nbt.LongArrayTag data)) {
				throw new IllegalArgumentException("invalid snapshot block section data");
			}
			packed = data.getAsLongArray();
			if (packed.length != BlockSectionFormat.dataLength(palette.size())
				|| !beforePaddingIsZero(packed, palette.size())) {
				throw new IllegalArgumentException("invalid snapshot block section data");
			}
		}
		boolean holdsBlock = false;
		for (var entry : palette) {
			if (!BlockSectionFormat.isAir(entry.state())) {
				holdsBlock = true;
				break;
			}
		}
		if (!holdsBlock) throw new IllegalArgumentException("snapshot carries an all-air block section");
		int paletteSize = palette.size();
		boolean[] used = new boolean[paletteSize];
		if (bits == 0) {
			used[0] = true;
		} else {
			int perLong = Long.SIZE / bits;
			long mask = (1L << bits) - 1;
			int cell = 0;
			for (long word : packed) {
				for (int slot = 0; slot < perLong && cell < BlockSectionFormat.CELLS; slot++) {
					int index = (int) (word & mask);
					if (index >= paletteSize) {
						throw new IllegalArgumentException("snapshot block palette index out of range");
					}
					used[index] = true;
					word >>>= bits;
					cell++;
				}
			}
		}
		for (boolean one : used) {
			if (!one) throw new IllegalArgumentException("unused snapshot block palette entry");
		}
	}

	private static boolean beforePaddingIsZero(long[] data, int paletteSize) {
		int bits = BlockSectionFormat.bits(paletteSize);
		int perLong = Long.SIZE / bits;
		for (int word = 0; word < data.length; word++) {
			int usedBits = Math.min(perLong, BlockSectionFormat.CELLS - word * perLong) * bits;
			long mask = usedBits == Long.SIZE ? -1L : (1L << usedBits) - 1;
			if ((data[word] & ~mask) != 0) return false;
		}
		return true;
	}

	private static int beforeYOf(net.minecraft.nbt.Tag row) {
		if (!(row instanceof CompoundTag compound)
			|| !(compound.get("y") instanceof net.minecraft.nbt.IntTag y)) {
			throw new IllegalArgumentException("invalid snapshot block section");
		}
		return y.value();
	}

	/** The call as it was before the shared walk: decode both roots, then a canonical key per cell. */
	private static List<String> legacySlots(CompoundTag before, CompoundTag after) {
		var left = decode(before);
		var right = decode(after);
		var slots = new ArrayList<String>();
		int leftAt = 0;
		int rightAt = 0;
		while (leftAt < left.size() || rightAt < right.size()) {
			int y = Math.min(leftAt < left.size() ? left.get(leftAt).y() : Integer.MAX_VALUE,
				rightAt < right.size() ? right.get(rightAt).y() : Integer.MAX_VALUE);
			var leftSection = leftAt < left.size() && left.get(leftAt).y() == y ? left.get(leftAt++) : null;
			var rightSection = rightAt < right.size() && right.get(rightAt).y() == y ? right.get(rightAt++) : null;
			for (int cell = 0; cell < BlockSectionFormat.CELLS; cell++) {
				var beforeEntry = leftSection == null ? AIR : leftSection.entry(cell);
				var afterEntry = rightSection == null ? AIR : rightSection.entry(cell);
				if (BlockSectionFormat.key(beforeEntry.state(), beforeEntry.properties())
					.equals(BlockSectionFormat.key(afterEntry.state(), afterEntry.properties()))) {
					continue;
				}
				slots.add(slot(y, cell, stateId(beforeEntry), stateId(afterEntry)));
			}
		}
		return slots;
	}

	/**
	 * The unchanged call as it stands on main, written out by hand instead of through the shared row walk: the
	 * whole-list compare, then a rule pass over one root's rows that builds no cell. It is the floor the unchanged call
	 * could reach if the shared walk cost nothing, which is what makes the difference between the two figures the price
	 * of sharing one row walk between decode, validate and the paired walk.
	 */
	private static List<String> previousUnchangedSlots(CompoundTag before, CompoundTag after) {
		if (!before.equals(after)) return mainSlots(before, after);
		for (var row : blocks(before)) BlockSectionFormat.validateSection((CompoundTag) row);
		return List.of();
	}

	/**
	 * The call as it stands on main: both roots decoded, then the shared walk. The pairing is the delta's own, by
	 * ascending section Y, so the two answers are the same question asked twice.
	 */
	private static List<String> mainSlots(CompoundTag before, CompoundTag after) {
		var left = decode(before);
		var right = decode(after);
		var slots = new ArrayList<String>();
		int leftAt = 0;
		int rightAt = 0;
		while (leftAt < left.size() || rightAt < right.size()) {
			int y = Math.min(leftAt < left.size() ? left.get(leftAt).y() : Integer.MAX_VALUE,
				rightAt < right.size() ? right.get(rightAt).y() : Integer.MAX_VALUE);
			var leftSection = leftAt < left.size() && left.get(leftAt).y() == y ? left.get(leftAt++) : null;
			var rightSection = rightAt < right.size() && right.get(rightAt).y() == y ? right.get(rightAt++) : null;
			BlockSectionFormat.differingCells(leftSection, rightSection, cell -> {
				slots.add(slot(y, cell, stateId(leftSection == null ? AIR : leftSection.entry(cell)),
					stateId(rightSection == null ? AIR : rightSection.entry(cell))));
				return true;
			});
		}
		return slots;
	}

	/** The call as it stood on main before the unchanged fast path: one root decoded, the other reused when equal. */
	private static List<String> beforeValidateSlots(CompoundTag before, CompoundTag after) {
		var left = decode(before);
		var right = before.equals(after) ? left : decode(after);
		var slots = new ArrayList<String>();
		int leftAt = 0;
		int rightAt = 0;
		while (leftAt < left.size() || rightAt < right.size()) {
			int y = Math.min(leftAt < left.size() ? left.get(leftAt).y() : Integer.MAX_VALUE,
				rightAt < right.size() ? right.get(rightAt).y() : Integer.MAX_VALUE);
			var leftSection = leftAt < left.size() && left.get(leftAt).y() == y ? left.get(leftAt++) : null;
			var rightSection = rightAt < right.size() && right.get(rightAt).y() == y ? right.get(rightAt++) : null;
			BlockSectionFormat.differingCells(leftSection, rightSection, cell -> {
				slots.add(slot(y, cell, stateId(leftSection == null ? AIR : leftSection.entry(cell)),
					stateId(rightSection == null ? AIR : rightSection.entry(cell))));
				return true;
			});
		}
		return slots;
	}

	/** The call after the change. */
	private static List<String> newSlots(CompoundTag before, CompoundTag after) {
		var slots = new ArrayList<String>();
		for (var slot : CanonicalChunkDelta.between(LEVEL, CHUNK, before, after)) {
			slots.add(slot.position().getX() + "," + slot.position().getY() + "," + slot.position().getZ() + " "
				+ slot.before().id() + "->" + slot.after().id());
		}
		return slots;
	}

	/** The same answer from the captured bytes, which is the call a per-tick delta makes. */
	private static List<String> byteSlots(byte[] before, byte[] after) {
		var slots = new ArrayList<String>();
		for (var slot : CanonicalChunkDelta.between(LEVEL, CHUNK, before, after, DIMENSION, LIMITS)) {
			slots.add(slot.position().getX() + "," + slot.position().getY() + "," + slot.position().getZ() + " "
				+ slot.before().id() + "->" + slot.after().id());
		}
		return slots;
	}

	/** One root as the canonical bytes a capture carries. */
	private static byte[] encode(CompoundTag root) {
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, writer);
		return writer.end().toByteArray();
	}

	/** The walk as it was: one canonical key per cell, on both sides. */
	private static int legacyWalk(List<BlockSectionFormat.Section> left, List<BlockSectionFormat.Section> right,
			int[] differing) {
		int found = 0;
		for (int index = 0; index < Math.max(left.size(), right.size()); index++) {
			var leftSection = index < left.size() ? left.get(index) : null;
			var rightSection = index < right.size() ? right.get(index) : null;
			for (int cell = 0; cell < BlockSectionFormat.CELLS; cell++) {
				var beforeEntry = leftSection == null ? AIR : leftSection.entry(cell);
				var afterEntry = rightSection == null ? AIR : rightSection.entry(cell);
				if (BlockSectionFormat.key(beforeEntry.state(), beforeEntry.properties())
					.equals(BlockSectionFormat.key(afterEntry.state(), afterEntry.properties()))) {
					continue;
				}
				found++;
			}
		}
		differing[0] = found;
		return found;
	}

	/** The walk after the change. */
	private static int newWalk(List<BlockSectionFormat.Section> left, List<BlockSectionFormat.Section> right,
			int[] differing) {
		int found = 0;
		for (int index = 0; index < Math.max(left.size(), right.size()); index++) {
			var leftSection = index < left.size() ? left.get(index) : null;
			var rightSection = index < right.size() ? right.get(index) : null;
			int[] counter = new int[1];
			BlockSectionFormat.differingCells(leftSection, rightSection, cell -> {
				counter[0]++;
				return true;
			});
			found += counter[0];
		}
		differing[0] = found;
		return found;
	}

	/** The packed cell data of every section of one root, which is what a decode unpacks. */
	private static List<long[]> packed(CompoundTag root) {
		var all = new ArrayList<long[]>();
		for (var node : blocks(root)) {
			all.add(((CompoundTag) node).getLongArray("data").orElseThrow());
		}
		return all;
	}

	/** The unpack as it was: one division and one modulo per cell. */
	private static int[] legacyUnpack(long[] data, int paletteSize) {
		int bits = BlockSectionFormat.bits(paletteSize);
		int[] cells = new int[BlockSectionFormat.CELLS];
		if (bits == 0) return cells;
		int perLong = Long.SIZE / bits;
		long mask = (1L << bits) - 1;
		for (int cell = 0; cell < BlockSectionFormat.CELLS; cell++) {
			cells[cell] = (int) ((data[cell / perLong] >>> ((cell % perLong) * bits)) & mask);
		}
		return cells;
	}

	private static List<BlockSectionFormat.Section> decode(CompoundTag root) {
		return BlockSectionFormat.decode(blocks(root), LEVEL.getMinY(), SECTIONS);
	}

	private static String slot(int sectionY, int cell, String before, String after) {
		return (CHUNK.getMinBlockX() + (cell & 15)) + "," + (sectionY + (cell >>> 8)) + ","
			+ (CHUNK.getMinBlockZ() + ((cell >>> 4) & 15)) + " " + before + "->" + after;
	}

	private static String stateId(BlockSectionFormat.PaletteEntry entry) {
		var properties = new TreeMap<String, String>();
		var tag = entry.properties();
		for (String name : tag.keySet()) {
			if (tag.get(name) instanceof StringTag value) properties.put(name, value.value());
		}
		if (properties.isEmpty()) return entry.state();
		var id = new StringBuilder(entry.state()).append('[');
		boolean first = true;
		for (var property : properties.entrySet()) {
			if (!first) id.append(',');
			id.append(property.getKey()).append('=').append(property.getValue());
			first = false;
		}
		return id.append(']').toString();
	}

	private static ListTag blocks(CompoundTag root) {
		return root.getList("blocks").orElseThrow();
	}

	private static CompoundTag root() {
		var list = new ListTag();
		for (int index = 0; index < SECTIONS; index++) list.add(section(index));
		var root = new CompoundTag();
		root.put("blocks", list);
		return root;
	}

	private static CompoundTag section(int index) {
		var palette = new ArrayList<BlockSectionFormat.PaletteEntry>();
		for (String state : STATES) palette.add(new BlockSectionFormat.PaletteEntry(state, new CompoundTag()));
		palette.sort((left, right) -> BlockSectionFormat.key(left.state(), left.properties())
			.compareTo(BlockSectionFormat.key(right.state(), right.properties())));
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell++) cells[cell] = (cell * 31 + index * 17) % palette.size();
		// Every palette entry has to be held by some cell, or the decoder refuses the row.
		for (int entry = 0; entry < palette.size(); entry++) cells[entry * 4093 % cells.length] = entry;
		return BlockSectionFormat.encode(LEVEL.getMinY() + index * 16, palette, cells);
	}

	/** Moves one cell of one section to its palette's next entry, keeping the row canonical. */
	private static void change(CompoundTag root, int row, int cell) {
		var rows = blocks(root);
		var section = (CompoundTag) rows.get(row);
		var palette = palette(section);
		int[] cells = BlockSectionFormat.unpack(section.getLongArray("data").orElseThrow(), palette.size());
		cells[cell] = (cells[cell] + 1) % palette.size();
		rows.set(row, BlockSectionFormat.encode(LEVEL.getMinY() + row * 16, palette, cells));
	}

	private static List<BlockSectionFormat.PaletteEntry> palette(CompoundTag section) {
		var entries = new ArrayList<BlockSectionFormat.PaletteEntry>();
		for (var node : section.getList("palette").orElseThrow()) {
			var entry = (CompoundTag) node;
			entries.add(new BlockSectionFormat.PaletteEntry(entry.getString("state").orElseThrow(),
				entry.getCompound("properties").orElseThrow()));
		}
		return entries;
	}
}
