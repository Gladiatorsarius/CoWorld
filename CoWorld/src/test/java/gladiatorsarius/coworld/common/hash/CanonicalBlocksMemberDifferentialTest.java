package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The one property {@link CanonicalBlocksMember} is allowed to have: its answer is the decoder's answer.
 *
 * <p>The walk exists so that a chunk that did not move costs no decode, and the answer it may never give is "the same
 * member" for two members the decoder reads differently, because that answer skips the decode and reports no slots for
 * a chunk that changed. Hand-written cases cannot cover that: the walk is a parser over the whole root, so what
 * surrounds the member (every other tag type, nested decoys that are named {@code blocks} too, the member first, last
 * and alone) and what corrupts it (a flipped bit, a shifted length, a truncated tail) are what decide it. The roots
 * below are generated, and every pair is judged by the real decoder - the answer the caller would have got without the
 * walk.
 *
 * <p>The generator is seeded, so the same roots come out on every run: nothing here reads the clock, the file system or
 * a source of entropy, and a run that fails fails again on the same bytes.
 */
class CanonicalBlocksMemberDifferentialTest {
	private static final String BLOCKS = "blocks";
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/** The overworld: lowest section at -64, so a negative Y is ordinary here. */
	private static final int MIN_Y = -64;
	private static final long SEED = 20_261_231L;
	private static final int ROOT_PAIRS = 4_000;
	private static final int MUTATION_PAIRS = 4_000;
	/** Enough pairs that a generator that stopped generating, or a walk that always answered one way, fails. */
	private static final int MINIMUM_JUDGED = 3_500;
	private static final int MINIMUM_PER_DIRECTION = 300;
	private static final int MINIMUM_CHANGED = 300;
	/** A corruption mostly breaks the root's own structure, which the decoder refuses and the walk is not asked to judge. */
	private static final int MINIMUM_CORRUPTED_JUDGED = 1_800;
	/** Member keys a generated root draws from, including one that only ends in {@code blocks}. */
	private static final List<String> KEYS = List.of("blocks", "blocks2", "block_entities", "block_ticks", "chunk_x",
		"chunk_z", "dimension", "entities", "extra", "fluid_ticks", "hash_format", "light", "mod_data", "myblocks",
		"random", "redstone", "zzz", "aaa", "\u00f1and\u00fa", "\ud834\udd1e-tune", "");
	/** Block states in canonical order, which is what a section row's palette is ordered by. */
	private static final List<String> STATES = List.of("minecraft:air", "minecraft:andesite",
		"minecraft:grass_block", "minecraft:oak_log", "minecraft:stone", "minecraft:water");

	@Test
	void answersWhatTheDecoderAnswersOverGeneratedRoots() {
		var roots = new Roots();
		int judged = 0;
		int same = 0;
		int different = 0;
		for (int round = 0; round < ROOT_PAIRS; round++) {
			// The shape production meets is two captures of one chunk whose surroundings moved, so half of these
			// pairs carry the same section rows into two different roots and the other half carry other rows.
			var rows = roots.rows();
			byte[] left = roots.root(rows);
			byte[] right = roots.root(round % 2 == 0 ? rows : roots.rows());
			Boolean expected = expectedAnswer(left, right);
			if (expected == null) continue;
			judged++;
			if (expected) same++; else different++;
			assertEquals(expected, CanonicalBlocksMember.identical(left, right),
				"the walk and the decoder disagree about pair " + round);
		}

		assertTrue(judged >= MINIMUM_JUDGED,
			"only " + judged + " of " + ROOT_PAIRS + " generated pairs reached the decoder, so this test judged too "
				+ "little to mean anything");
		assertTrue(same >= MINIMUM_PER_DIRECTION && different >= MINIMUM_PER_DIRECTION,
			"the generator produced " + same + " equal and " + different + " unequal member pairs, so one direction of "
				+ "the answer is barely exercised");
	}

	@Test
	void neverCallsTwoMembersTheSameWhenTheDecoderReadsThemDifferently() {
		var roots = new Roots();
		int judged = 0;
		int caught = 0;
		for (int round = 0; round < MUTATION_PAIRS; round++) {
			// Half of the pairs carry nothing but the section list, so every corrupted byte of them is a byte of the
			// member: a walk that reads past it, or that judges a prefix of it, answers on the wrong bytes.
			byte[] original = round % 2 == 0 ? roots.root() : roots.blocksOnly();
			byte[] corrupted = roots.corrupt(original);
			Boolean expected = expectedAnswer(original, corrupted);
			if (expected == null) continue;
			judged++;
			if (!expected) caught++;
			boolean same = CanonicalBlocksMember.identical(original, corrupted);
			assertFalse(same && !expected,
				"the walk called pair " + round + " the same member while the decoder reads the two differently");
			assertEquals(expected, same, "the walk and the decoder disagree about pair " + round);
		}

		assertTrue(judged >= MINIMUM_CORRUPTED_JUDGED,
			"only " + judged + " of " + MUTATION_PAIRS + " corrupted pairs still decoded, so this test judged too "
				+ "little to mean anything");
		assertTrue(caught >= MINIMUM_CHANGED,
			"only " + caught + " corrupted pairs changed the member, so the walk was hardly asked to tell two apart");
	}

	@Test
	void judgesTheMemberWhereItSitsAndNotWhatSurroundsIt() {
		var row = row(0, "minecraft:stone");
		var otherRow = row(0, "minecraft:andesite");
		var cases = List.of(
			new Case("the member alone, equal", root(w -> blocks(w, row)), root(w -> blocks(w, row)), true),
			new Case("the member alone, one cell apart", root(w -> blocks(w, row)),
				root(w -> blocks(w, otherRow)), false),
			new Case("the member last of twenty, equal", root(w -> { manyMembers(w); blocks(w, row); }),
				root(w -> { manyMembers(w); blocks(w, row); }), true),
			new Case("the member last of twenty, one cell apart", root(w -> { manyMembers(w); blocks(w, row); }),
				root(w -> { manyMembers(w); blocks(w, otherRow); }), false),
			new Case("the member first of twenty, equal", root(w -> { blocks(w, row); manyMembers(w); }),
				root(w -> { blocks(w, row); manyMembers(w); }), true),
			new Case("an empty section list on both sides", root(w -> blocks(w)), root(w -> blocks(w)), true),
			new Case("an empty section list against one row", root(w -> blocks(w)), root(w -> blocks(w, row)), false),
			new Case("a nested member named blocks that matches while the real one differs",
				root(w -> { decoy(w, 0); blocks(w, row); }), root(w -> { decoy(w, 0); blocks(w, otherRow); }), false),
			new Case("a nested member named blocks that differs while the real one matches",
				root(w -> { decoy(w, 0); blocks(w, row); }), root(w -> { decoy(w, 16); blocks(w, row); }), true),
			new Case("a member whose key only ends in blocks",
				root(w -> { otherList(w, "myblocks", 1); blocks(w, row); }),
				root(w -> { otherList(w, "myblocks", 2); blocks(w, row); }), true),
			new Case("an empty root", root(w -> { }), root(w -> { }), false),
			new Case("a member that is a string, on both sides",
				root(w -> w.putString(BLOCKS, "minecraft:stone")),
				root(w -> w.putString(BLOCKS, "minecraft:stone")), false),
			new Case("a byte array before the member that shifted it",
				root(w -> { w.putByteArray("aaaa", new byte[64]); blocks(w, row); }),
				root(w -> { w.putByteArray("aaaa", new byte[65]); blocks(w, row); }), true),
			new Case("a twenty-deep value before the member",
				root(w -> { deep(w, "aaa", 20); blocks(w, row); }), root(w -> { deep(w, "aaa", 20); blocks(w, row); }),
				true),
			new Case("a twenty-deep value before the member, different",
				root(w -> { deep(w, "aaa", 20); blocks(w, row); }), root(w -> { deep(w, "aab", 20); blocks(w, row); }),
				true),
			new Case("a multi-byte utf-8 key and value before the member",
				root(w -> { w.putString("\u00f1and\u00fa\ud834\udd1e", "\u00f1and\u00fa"); blocks(w, row); }),
				root(w -> { w.putString("\u00f1and\u00fa\ud834\udd1e", "\u00f1and\u00fa"); blocks(w, row); }), true),
			new Case("the same rows in a root whose other members differ",
				root(w -> { w.putInt("aaa", 1); blocks(w, row); }), root(w -> { w.putInt("aaa", 2); blocks(w, row); }),
				true));

		for (Case one : cases) {
			assertEquals(one.expected(), CanonicalBlocksMember.identical(one.left(), one.right()), one.name());
			assertEquals(one.expected(), expectedAnswer(one.left(), one.right()), one.name() + " (decoder)");
		}
	}

	@Test
	void doesNotThrowOnBytesItCannotWalk() {
		var roots = new Roots();
		for (int round = 0; round < 500; round++) {
			byte[] root = roots.root();
			byte[] junk = new byte[round % 64];
			new Random(SEED + round).nextBytes(junk);
			byte[] truncated = Arrays.copyOf(root, round % (root.length + 1));
			byte[] extended = Arrays.copyOf(root, root.length + 1 + round % 8);
			for (byte[] other : List.of(junk, truncated, extended, new byte[0], root)) {
				assertDoesNotThrow(() -> CanonicalBlocksMember.identical(other, root),
					"the walk threw on a pair in round " + round);
				assertDoesNotThrow(() -> CanonicalBlocksMember.identical(root, other),
					"the walk threw on a pair in round " + round);
			}
		}

		assertFalse(CanonicalBlocksMember.identical(new byte[0], new byte[0]),
			"an empty array carries no member, so it is declined rather than judged");
	}

	/** The decoder's answer to the question the walk answers, or null when the decoder refuses a root. */
	private static Boolean expectedAnswer(byte[] left, byte[] right) {
		try {
			ListTag leftMember = member(left);
			ListTag rightMember = member(right);
			if (leftMember == null || rightMember == null) return false;
			return leftMember.equals(rightMember);
		} catch (RuntimeException refused) {
			// The walk is not a decoder: a root the decoder refuses is one the caller decodes, and refuses there.
			return null;
		}
	}

	/** The root's {@code blocks} member as the decoder reads it, or null when the root carries no list there. */
	private static ListTag member(byte[] root) {
		Tag member = CanonicalReader.decodeRoot(root, LIMITS).get(BLOCKS);
		return member instanceof ListTag list ? list : null;
	}

	private record Case(String name, byte[] left, byte[] right, boolean expected) {
	}

	/** Roots the walk did not choose: every tag type, a decoy named blocks, and corruptions of the member itself. */
	private static final class Roots {
		private final Random random = new Random(SEED);

		/** A root of one to six members that always carries a real section list. */
		byte[] root() {
			return root(rows());
		}

		/** A root of one to six members carrying exactly these section rows. */
		byte[] root(List<CompoundTag> rows) {
			var writer = new CanonicalWriter().rootCompound();
			var keys = new ArrayList<>(KEYS);
			Collections.shuffle(keys, random);
			int members = 1 + random.nextInt(6);
			boolean written = false;
			for (int index = 0; index < members; index++) {
				String key = keys.get(index);
				if (key.equals(BLOCKS)) {
					blocks(writer, rows);
					written = true;
				} else if (key.equals("extra")) {
					decoy(writer, random.nextInt(3) * 16);
				} else {
					member(writer, key, 0);
				}
			}
			if (!written) blocks(writer, rows);
			return writer.end().toByteArray();
		}

		/** A root that is the section list and nothing else, so a corrupted byte of it is a byte of the member. */
		byte[] blocksOnly() {
			var writer = new CanonicalWriter().rootCompound();
			blocks(writer, rows());
			return writer.end().toByteArray();
		}

		/** Zero to three valid section rows, in ascending Y order. */
		List<CompoundTag> rows() {
			int count = random.nextInt(4);
			var rows = new ArrayList<CompoundTag>(count);
			for (int row = 0; row < count; row++) rows.add(section(row));
			return rows;
		}

		/**
		 * One corruption of a root: a flipped bit, a set byte, a shifted word, a dropped byte, an added byte, or a bit
		 * flipped inside the row's own last value, which the decoder still reads and the member therefore differs in.
		 */
		byte[] corrupt(byte[] root) {
			byte[] copy = root.clone();
			switch (random.nextInt(6)) {
				case 0 -> {
					if (copy.length > 0) {
						int at = random.nextInt(copy.length);
						copy[at] ^= (byte) (1 << random.nextInt(8));
					}
				}
				case 1 -> {
					if (copy.length > 0) copy[random.nextInt(copy.length)] = (byte) random.nextInt(256);
				}
				case 2 -> {
					if (copy.length > 4) {
						int at = random.nextInt(copy.length - 4);
						int value = ((copy[at] & 0xFF) << 24) | ((copy[at + 1] & 0xFF) << 16)
							| ((copy[at + 2] & 0xFF) << 8) | (copy[at + 3] & 0xFF);
						value += random.nextInt(3) - 1;
						copy[at] = (byte) (value >>> 24);
						copy[at + 1] = (byte) (value >>> 16);
						copy[at + 2] = (byte) (value >>> 8);
						copy[at + 3] = (byte) value;
					}
				}
				case 3 -> {
					if (copy.length > 1) {
						int at = random.nextInt(copy.length - 1);
						byte[] shorter = new byte[copy.length - 1];
						System.arraycopy(copy, 0, shorter, 0, at);
						System.arraycopy(copy, at + 1, shorter, at, copy.length - at - 1);
						return shorter;
					}
				}
				case 4 -> {
					int at = random.nextInt(copy.length + 1);
					byte[] longer = new byte[copy.length + 1];
					System.arraycopy(copy, 0, longer, 0, at);
					longer[at] = (byte) random.nextInt(256);
					System.arraycopy(copy, at, longer, at + 1, copy.length - at);
					return longer;
				}
				default -> {
					// The last four bytes are the trailing row's own Y, so a flip there stays decodable and lands
					// inside the member the walk compares.
					if (copy.length > 4) copy[copy.length - 1 - random.nextInt(4)] ^= (byte) (1 << random.nextInt(8));
				}
			}
			return copy;
		}

		private void blocks(CanonicalWriter writer, List<CompoundTag> rows) {
			writer.beginList(BLOCKS);
			for (CompoundTag row : rows) CanonicalNbt.add(row, writer);
			writer.end();
		}

		/** One section row whose palette is in canonical order and every entry of which a cell holds. */
		private CompoundTag section(int index) {
			var palette = new ArrayList<BlockSectionFormat.PaletteEntry>();
			int entries = 2 + random.nextInt(3);
			for (int entry = 0; entry < entries; entry++) {
				palette.add(new BlockSectionFormat.PaletteEntry(STATES.get(entry), new CompoundTag()));
			}
			int[] cells = new int[BlockSectionFormat.CELLS];
			for (int cell = 0; cell < cells.length; cell++) cells[cell] = random.nextInt(entries);
			for (int entry = 0; entry < entries; entry++) cells[entry] = entry;
			return BlockSectionFormat.encode(MIN_Y + index * 16, palette, cells);
		}

		/** One member of a generated root, of any tag type, nested up to four deep. */
		private void member(CanonicalWriter writer, String key, int depth) {
			switch (random.nextInt(depth > 3 ? 6 : 12)) {
				case 0 -> writer.putByte(key, (byte) random.nextInt());
				case 1 -> writer.putShort(key, (short) random.nextInt());
				case 2 -> writer.putInt(key, random.nextInt());
				case 3 -> writer.putLong(key, random.nextLong());
				case 4 -> writer.putString(key, strings());
				case 5 -> writer.putDouble(key, random.nextDouble());
				case 6 -> writer.putFloat(key, random.nextFloat());
				case 7 -> {
					byte[] bytes = new byte[random.nextInt(20)];
					random.nextBytes(bytes);
					writer.putByteArray(key, bytes);
				}
				case 8 -> {
					int[] values = new int[random.nextInt(6)];
					for (int index = 0; index < values.length; index++) values[index] = random.nextInt();
					writer.putIntArray(key, values);
				}
				case 9 -> {
					long[] values = new long[random.nextInt(6)];
					for (int index = 0; index < values.length; index++) values[index] = random.nextLong();
					writer.putLongArray(key, values);
				}
				case 10 -> {
					writer.beginList(key);
					int elements = random.nextInt(4);
					for (int index = 0; index < elements; index++) element(writer, depth + 1);
					writer.end();
				}
				default -> {
					writer.beginCompound(key);
					var keys = new ArrayList<>(KEYS);
					Collections.shuffle(keys, random);
					int members = random.nextInt(4);
					for (int index = 0; index < members; index++) member(writer, keys.get(index), depth + 1);
					writer.end();
				}
			}
		}

		private void element(CanonicalWriter writer, int depth) {
			switch (random.nextInt(depth > 3 ? 6 : 12)) {
				case 0 -> writer.addByte((byte) random.nextInt());
				case 1 -> writer.addShort((short) random.nextInt());
				case 2 -> writer.addInt(random.nextInt());
				case 3 -> writer.addLong(random.nextLong());
				case 4 -> writer.addString(strings());
				case 5 -> writer.addDouble(random.nextDouble());
				case 6 -> writer.addFloat(random.nextFloat());
				case 7 -> {
					byte[] bytes = new byte[random.nextInt(20)];
					random.nextBytes(bytes);
					writer.addByteArray(bytes);
				}
				case 8 -> {
					int[] values = new int[random.nextInt(6)];
					for (int index = 0; index < values.length; index++) values[index] = random.nextInt();
					writer.addIntArray(values);
				}
				case 9 -> {
					long[] values = new long[random.nextInt(6)];
					for (int index = 0; index < values.length; index++) values[index] = random.nextLong();
					writer.addLongArray(values);
				}
				case 10 -> {
					writer.addList();
					int elements = random.nextInt(3);
					for (int index = 0; index < elements; index++) element(writer, depth + 1);
					writer.end();
				}
				default -> {
					writer.addCompound();
					var keys = new ArrayList<>(KEYS);
					Collections.shuffle(keys, random);
					int members = random.nextInt(3);
					for (int index = 0; index < members; index++) member(writer, keys.get(index), depth + 1);
					writer.end();
				}
			}
		}

		private String strings() {
			String[] options = {"", "minecraft:stone", BLOCKS, "\u00f1\u00fa\u00e7", "\ud834\udd1e", "a".repeat(200),
				"minecraft:oak_log[axis=y]", "sub_tick_count"};
			return options[random.nextInt(options.length)];
		}
	}

	private static byte[] root(java.util.function.Consumer<CanonicalWriter> body) {
		var writer = new CanonicalWriter().rootCompound();
		body.accept(writer);
		return writer.end().toByteArray();
	}

	private static void blocks(CanonicalWriter writer, CompoundTag... rows) {
		writer.beginList(BLOCKS);
		for (CompoundTag row : rows) CanonicalNbt.add(row, writer);
		writer.end();
	}

	/** A member named blocks nested inside {@code extra}, which the walk must not mistake for the root's own. */
	private static void decoy(CanonicalWriter writer, int cell) {
		writer.beginCompound("extra");
		writer.beginList(BLOCKS);
		writer.addCompound();
		writer.putInt("y", cell);
		writer.end();
		writer.end();
		writer.putString("chunk_status", "minecraft:full");
		writer.end();
	}

	private static void otherList(CanonicalWriter writer, String key, int value) {
		writer.beginList(key);
		writer.addInt(value);
		writer.end();
	}

	/** Ten members of every scalar type, so the member under test sits behind a long stretch of values. */
	private static void manyMembers(CanonicalWriter writer) {
		writer.putInt("aaa", 1);
		writer.putString("aab", "x".repeat(30));
		writer.putLongArray("aac", new long[] {1, 2, 3});
		writer.putByteArray("aad", new byte[] {1, 2});
		writer.beginList("aae");
		writer.addInt(7);
		writer.addString(BLOCKS);
		writer.addCompound();
		writer.putString(BLOCKS, "decoy");
		writer.end();
		writer.end();
		writer.beginCompound("aaf");
		writer.putString(BLOCKS, "decoy");
		writer.putIntArray("x", new int[] {4, 5});
		writer.end();
		writer.putShort("aag", (short) 9);
		writer.putFloat("aah", 1.5f);
		writer.putDouble("aai", 2.5);
		writer.putByte("aaj", (byte) 3);
		writer.putLong("aak", 4L);
	}

	private static void deep(CanonicalWriter writer, String key, int depth) {
		writer.beginCompound(key);
		for (int index = 1; index < depth; index++) writer.beginCompound("n" + index);
		writer.putString("leaf", "v");
		for (int index = 1; index < depth; index++) writer.end();
		writer.end();
	}

	/** One section row whose first three cells hold the palette's entries in order, so every entry is used. */
	private static CompoundTag row(int index, String state) {
		var palette = List.of(new BlockSectionFormat.PaletteEntry("minecraft:air", new CompoundTag()),
			new BlockSectionFormat.PaletteEntry(state, new CompoundTag()));
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[0] = 1;
		return BlockSectionFormat.encode(MIN_Y + index * 16, palette, cells);
	}
}
