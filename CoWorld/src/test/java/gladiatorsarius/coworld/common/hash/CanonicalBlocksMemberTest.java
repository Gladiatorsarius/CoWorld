package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The byte comparison a per-tick chunk delta answers from, and the decode a chunk that moved still owes.
 *
 * <p>{@link CanonicalChunkDelta#between(LevelHeightAccessor, ChunkPos, byte[], byte[], Identifier,
 * CanonicalReader.Limits)} reads the two {@code blocks} members out of the encoded roots instead of decoding them,
 * because a chunk that did not move is captured to the same section bytes twice. These pin both halves of that: a
 * capture whose section member equals the other's answers no slots without a decode, and a capture the walk cannot
 * read - no member, a member that is not a list, a root that stops in the middle of a value - is handed to the decoder
 * and refused by it, never judged here.
 */
class CanonicalBlocksMemberTest {
	/** The overworld: lowest section at -64, so a negative Y is ordinary here. */
	private static final LevelHeightAccessor LEVEL = LevelHeightAccessor.create(-64, 384);
	private static final ChunkPos CHUNK = new ChunkPos(-2, 3);
	private static final Identifier DIMENSION = Identifier.parse("minecraft:overworld");
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/** In canonical key order, which the format validates: air, andesite, stone. */
	private static final List<BlockSectionFormat.PaletteEntry> PALETTE = List.of(
		new BlockSectionFormat.PaletteEntry("minecraft:air", new CompoundTag()),
		new BlockSectionFormat.PaletteEntry("minecraft:andesite", new CompoundTag()),
		new BlockSectionFormat.PaletteEntry("minecraft:stone", new CompoundTag()));
	private static final int ANDESITE = 1;
	private static final int STONE = 2;

	@Test
	void twoCapturesOfAChunkThatDidNotMoveAnswerNoSlots() {
		var capture = encode(envelope(blocks(section(5, STONE))));

		assertEquals(List.of(), CanonicalChunkDelta.between(LEVEL, CHUNK, capture, capture, DIMENSION, LIMITS));
	}

	@Test
	void aCaptureWhoseOnlyOtherFieldMovedStillAnswersNoSlots() {
		// The sub-tick counter is level-global and advances on a chunk that did not move, so the two captures are not
		// the same bytes even when every cell of theirs is: what is compared is the section member, not the root.
		var before = envelope(blocks(section(5, STONE)));
		var after = envelope(blocks(section(5, STONE)));
		after.getCompound("extra").orElseThrow().putLong("sub_tick_count", 8L);

		assertEquals(List.of(), CanonicalChunkDelta.between(LEVEL, CHUNK, encode(before), encode(after), DIMENSION,
			LIMITS));
	}

	@Test
	void aChunkThatMovedIsDecodedAndAnsweredWithBothStates() {
		var before = encode(envelope(blocks(section(5, STONE))));
		var after = encode(envelope(blocks(section(5, ANDESITE))));

		var slots = CanonicalChunkDelta.between(LEVEL, CHUNK, before, after, DIMENSION, LIMITS);

		assertEquals(1, slots.size());
		assertEquals("minecraft:stone", slots.getFirst().before().id());
		assertEquals("minecraft:andesite", slots.getFirst().after().id());
	}

	@Test
	void aRootWithoutABlockMemberIsDecodedAndRefused() {
		var root = encode(new CompoundTag());

		assertFalse(CanonicalBlocksMember.identical(root, root), "a root the walk cannot read is not compared here");
		assertThrows(IllegalArgumentException.class,
			() -> CanonicalChunkDelta.between(LEVEL, CHUNK, root, root, DIMENSION, LIMITS));
	}

	@Test
	void aBlockMemberThatIsNotAListIsDecodedAndRefused() {
		var root = envelope(blocks(section(5, STONE)));
		root.putString("blocks", "minecraft:stone");
		var capture = encode(root);

		assertFalse(CanonicalBlocksMember.identical(capture, capture), "a member that is not a list is not compared here");
		assertThrows(IllegalArgumentException.class,
			() -> CanonicalChunkDelta.between(LEVEL, CHUNK, capture, capture, DIMENSION, LIMITS));
	}

	@Test
	void aRootThatStopsInsideAValueIsDecodedAndRefused() {
		var capture = encode(envelope(blocks(section(5, STONE))));
		var truncated = Arrays.copyOf(capture, capture.length / 2);

		assertFalse(CanonicalBlocksMember.identical(truncated, truncated));
		assertThrows(IllegalArgumentException.class,
			() -> CanonicalChunkDelta.between(LEVEL, CHUNK, truncated, truncated, DIMENSION, LIMITS));
	}

	@Test
	void aRootThatIsNotACompoundIsDecodedAndRefused() {
		// A list tag where a root has to start with a compound, followed by nothing it could hold.
		var notARoot = new byte[] {(byte) 9, 0, 0, 0, 0};

		assertFalse(CanonicalBlocksMember.identical(notARoot, notARoot));
		assertThrows(IllegalArgumentException.class,
			() -> CanonicalChunkDelta.between(LEVEL, CHUNK, notARoot, notARoot, DIMENSION, LIMITS));
	}

	/**
	 * The walk skips values by their own tag and length, so a member of every tag type ahead of the one it compares
	 * must not shift it: the same section list under a decorated root compares equal to the plain one.
	 */
	@Test
	void everyTagTypeAheadOfTheMemberIsSkipped() {
		var decorated = envelope(blocks(section(5, STONE)));
		decorated.putByte("a1", (byte) 1);
		decorated.putShort("a2", (short) 2);
		decorated.putInt("a3", 3);
		decorated.putLong("a4", 4L);
		decorated.putFloat("a5", 5f);
		decorated.putDouble("a6", 6d);
		decorated.putByteArray("a7", new byte[]{1, 2});
		decorated.putString("a8", "text");
		decorated.putIntArray("a9", new int[]{3});
		decorated.putLongArray("b0", new long[]{4L});
		decorated.put("b1", new ListTag());
		decorated.put("b2", new CompoundTag());
		var plain = envelope(blocks(section(5, STONE)));

		assertTrue(CanonicalBlocksMember.identical(encode(decorated), encode(plain)),
			"the walk skips every tag type before the member it compares");
	}

	/** A value nested deeper than the reader's own limit is not walked, so nothing is claimed for it. */
	@Test
	void aValueNestedPastTheWalkLimitIsNotCompared() {
		var deep = new CompoundTag();
		var current = deep;
		for (int level = 0; level < 130; level++) {
			var next = new CompoundTag();
			current.put("n", next);
			current = next;
		}
		var decorated = envelope(blocks(section(5, STONE)));
		decorated.put("a0", deep);
		byte[] encoded = encode(decorated);

		assertFalse(CanonicalBlocksMember.identical(encoded, encoded),
			"a member this walk cannot skip is reported as unknown");
	}

	/** A root that carries the member beside another member still compares: the walk steps over the first one. */
	@Test
	void aRootWithAnotherMemberBesideItCompares() {
		byte[] root = hex("0a000000020000000161030000000100000006626c6f636b7309000000010a00000000");

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	/** Bytes after the last member are not this walk's business: the count says where the root ends. */
	@Test
	void bytesAfterTheLastMemberAreIgnored() {
		byte[] root = hex("0a0000000100000006626c6f636b7309000000010a0000000000");

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	/** A root whose member is not a list is declined, whatever its bytes say. */
	@Test
	void aMemberThatIsNotAListIsNotCompared() {
		byte[] root = hex("0a0000000100000006626c6f636b730300000001");

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	/** A root that does not carry the member at all is declined. */
	@Test
	void aRootWithoutTheMemberIsNotCompared() {
		byte[] root = hex("0a0000000100000001610300000001");

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	/** A root too short to hold a header, or not a compound, is declined before anything is read. */
	@Test
	void aRootWithoutACompoundHeaderIsNotCompared() {
		assertFalse(CanonicalBlocksMember.identical(hex("0a"), hex("0a")));
		assertFalse(CanonicalBlocksMember.identical(hex("0a000000"), hex("0a000000")));
		assertFalse(CanonicalBlocksMember.identical(hex("0300000001"), hex("0300000001")));
	}

	/** A member count that is negative or longer than the root is declined. */
	@Test
	void aMemberCountTheBytesCannotHoldIsNotCompared() {
		assertFalse(CanonicalBlocksMember.identical(hex("0affffffff"), hex("0affffffff")));
		assertFalse(CanonicalBlocksMember.identical(hex("0a00000009" + "00000001610300000001"),
			hex("0a00000009" + "00000001610300000001")));
	}

	/** A member header that does not fit, or a key length that is negative or runs past the root, is declined. */
	@Test
	void aMemberKeyTheBytesCannotHoldIsNotCompared() {
		assertFalse(CanonicalBlocksMember.identical(hex("0a000000010000"), hex("0a000000010000")));
		assertFalse(CanonicalBlocksMember.identical(hex("0a00000001ffffffff"),
			hex("0a00000001ffffffff")));
		assertFalse(CanonicalBlocksMember.identical(hex("0a0000000100000009626c6f636b73"),
			hex("0a0000000100000009626c6f636b73")));
	}

	/** A value that ends before its own tag says it does is declined, whatever type it claims to be. */
	@Test
	void aTruncatedValueBeforeTheMemberIsNotCompared() {
		for (int tag = 1; tag <= 12; tag++) {
			byte[] root = blocksRoot("0000000161" + String.format("%02x", tag));
			assertFalse(CanonicalBlocksMember.identical(root, root), "truncated tag " + tag);
		}
	}

	/** A count or length the bytes cannot hold, on a value the walk has to step over, is declined. */
	@Test
	void aCountTheBytesCannotHoldBeforeTheMemberIsNotCompared() {
		for (String tag : new String[] {"07", "08", "0b", "0c"}) {
			byte[] sized = blocksRoot("0000000161" + tag + "ffffffff");
			assertFalse(CanonicalBlocksMember.identical(sized, sized), "negative length, tag " + tag);
			byte[] tooLong = blocksRoot("0000000161" + tag + "00000005" + "0102");
			assertFalse(CanonicalBlocksMember.identical(tooLong, tooLong), "length past the root, tag " + tag);
		}
		for (String tag : new String[] {"09", "0a"}) {
			byte[] negative = blocksRoot("0000000161" + tag + "ffffffff");
			assertFalse(CanonicalBlocksMember.identical(negative, negative), "negative count, tag " + tag);
			byte[] tooMany = blocksRoot("0000000161" + tag + "00000005" + "0300000001");
			assertFalse(CanonicalBlocksMember.identical(tooMany, tooMany), "count past the root, tag " + tag);
		}
	}

	/** A compound the walk steps over has its own member keys checked like the root's. */
	@Test
	void aCompoundMemberKeyTheBytesCannotHoldIsNotCompared() {
		byte[] negative = blocksRoot("0000000161" + "0a" + "00000001" + "ffffffff");
		assertFalse(CanonicalBlocksMember.identical(negative, negative));
		byte[] tooLong = blocksRoot("0000000161" + "0a" + "00000001" + "00000009" + "62");
		assertFalse(CanonicalBlocksMember.identical(tooLong, tooLong));
	}

	/** The member's own list is walked to its end, and one element short is a root this walk declines. */
	@Test
	void aListElementThatDoesNotFitIsNotCompared() {
		byte[] root = hex("0a0000000100000006626c6f636b7309000000020a00000000");

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	/** A fixed-width value ending at the root's last byte is complete, and the member behind it is still found. */
	@Test
	void aFixedWidthValueEndingAtTheRootsLastByteCompares() {
		byte[] root = hex("0a00000001" + "00000006626c6f636b73" + "09" + "00000002"
			+ "0a00000000" + "03" + "00000001");

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	/** A value that ends exactly at the root's last byte is a complete value, not one that runs past it. */
	@Test
	void aValueEndingAtTheRootsLastByteCompares() {
		byte[] root = hex("0a00000001" + "00000006626c6f636b73" + "09" + "00000002"
			+ "0a00000000" + "07" + "00000002" + "0102");

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	/** A root whose only member is the one compared still finds it. */
	@Test
	void aRootWithOnlyTheMemberCompares() {
		byte[] root = hex("0a00000001" + "00000006626c6f636b73" + "09" + "00000001" + "0a00000000");

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	/** A root that is not a compound is declined, and the member inside it is never claimed as the one compared. */
	@Test
	void aRootThatIsAListIsNotCompared() {
		byte[] root = hex("09" + "00000001" + "00000006626c6f636b73" + "09" + "00000001" + "0a00000000");

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	/** An empty key is a key like any other: it is compared against the member's name and stepped over. */
	@Test
	void anEmptyKeyBeforeTheMemberStillCompares() {
		byte[] root = hex("0a00000002" + "00000000" + "0300000001" + "00000006626c6f636b73"
			+ "0900000001" + "0a00000000");

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	/** A value nested exactly as deep as the reader allows is still walked over. */
	@Test
	void aValueNestedAtTheWalkLimitIsSkipped() {
		byte[] root = blocksRoot("0000000161" + nestedCompound(127));

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	/** One level past that is not walked, so the member behind it is not claimed. */
	@Test
	void aValueNestedPastTheWalkLimitIsRefused() {
		byte[] root = blocksRoot("0000000161" + nestedCompound(128));

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	/** A member that ends exactly at the root's last byte has no value, so there is nothing to compare. */
	@Test
	void aMemberThatEndsAtTheRootIsNotCompared() {
		byte[] root = hex("0a00000001" + "00000000");

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	/** A value cut inside its own four-byte header, with nothing behind it, is declined rather than read. */
	@Test
	void aValueCutInsideItsHeaderIsNotCompared() {
		for (String tag : new String[] {"07", "09", "0a"}) {
			byte[] root = blocksRoot("0000000161" + tag + "0000");
			assertFalse(CanonicalBlocksMember.identical(root, root), "cut header, tag " + tag);
		}
	}

	/** A zero length is a value of no bytes, not a value that is missing. */
	@Test
	void aZeroLengthValueBeforeTheMemberIsSkipped() {
		byte[] root = blocksRoot("0000000161" + "07" + "00000000");

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	/** A length past the end of the root is declined even when it is the largest one there is. */
	@Test
	void aLengthPastTheRootIsNotCompared() {
		byte[] root = blocksRoot("0000000161" + "07" + "7fffffff");

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	/** A tag the format does not define ends the walk. */
	@Test
	void anUndefinedTagBeforeTheMemberIsNotCompared() {
		for (String tag : new String[] {"00", "0d"}) {
			byte[] root = blocksRoot("0000000161" + tag + "00000000");
			assertFalse(CanonicalBlocksMember.identical(root, root), "undefined tag " + tag);
		}
	}

	/** A member count the bytes cannot hold is declined however its four bytes are made up. */
	@Test
	void aMemberCountWithANonZeroHighByteIsNotCompared() {
		byte[] root = hex("0a" + "00010001" + "00000006626c6f636b73" + "09" + "00000001" + "0a00000000");

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	/** A key length the bytes cannot hold is declined, not read as the zero a truncated read would give. */
	@Test
	void aKeyLengthPastTheRootIsNotCompared() {
		byte[] root = hex("0a00000002" + "01000000" + "0300000001"
			+ "00000006626c6f636b73" + "0900000001" + "0a00000000");

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	/** Two roots whose blocks lists differ by one row are not the same member. */
	@Test
	void blocksListsOfDifferentLengthsAreNotEqual() {
		byte[] one = hex("0a00000001" + "00000006626c6f636b73" + "09" + "00000001" + "0a00000000");
		byte[] two = hex("0a00000001" + "00000006626c6f636b73" + "09" + "00000002" + "0a00000000" + "0a00000000");

		assertFalse(CanonicalBlocksMember.identical(one, two));
		assertFalse(CanonicalBlocksMember.identical(two, one));
	}

	/** A value that is {@code levels} compounds deep, each holding one member called n. */
	private static String nestedCompound(int levels) {
		StringBuilder value = new StringBuilder("0a00000000");
		for (int level = 0; level < levels; level++) {
			value.insert(0, "0a00000001" + "00000001" + "6e");
		}
		return value.toString();
	}

	private static byte[] hex(String value) {
		return HexFormat.of().parseHex(value);
	}

	private static byte[] blocksRoot(String precedingMember) {
		return hex("0a00000002" + precedingMember + "00000006626c6f636b7309000000010a00000000");
	}

	private static ListTag blocks(CompoundTag... sections) {
		var list = new ListTag();
		for (var section : sections) {
			list.add(section);
		}
		return list;
	}

	/**
	 * One section row whose first three cells hold the palette's three entries in order, so the row passes the format's
	 * "every entry is held by a cell" rule whatever the first cell holds.
	 */
	private static CompoundTag section(int sectionIndex, int firstCell) {
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[0] = firstCell;
		cells[1] = ANDESITE;
		cells[2] = STONE;
		return BlockSectionFormat.encode(LEVEL.getMinY() + sectionIndex * 16, PALETTE, cells);
	}

	/** The format-1 root the adapter accepts, carrying one block section list and nothing else that moves. */
	private static CompoundTag envelope(ListTag blocks) {
		var root = new CompoundTag();
		root.putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT);
		root.putString("dimension", DIMENSION.toString());
		root.putInt("chunk_x", CHUNK.x());
		root.putInt("chunk_z", CHUNK.z());
		root.put("blocks", blocks);
		root.put("block_entities", new ListTag());
		root.put("entities", new ListTag());
		root.put("block_ticks", new ListTag());
		root.put("fluid_ticks", new ListTag());
		root.put("redstone", new CompoundTag());
		root.put("mod_data", new CompoundTag());
		var random = new CompoundTag();
		random.putString("kind", RngCapture.State.LEGACY);
		random.putLong("seed", 42L);
		random.putByte("have_next_next_gaussian", (byte) 0);
		random.putDouble("next_next_gaussian", 0.0);
		random.putInt("position_state", 0);
		root.put("random", random);
		var extra = new CompoundTag();
		extra.putString("chunk_status", "minecraft:full");
		extra.putLong("inhabited_time", 0L);
		extra.putByte("light_correct", (byte) 1);
		extra.putLong("sub_tick_count", 7L);
		extra.put("block_events", new ListTag());
		extra.put("biomes", new ListTag());
		extra.put("heightmaps", new ListTag());
		extra.put("light", new ListTag());
		root.put("extra", extra);
		return root;
	}

	private static byte[] encode(CompoundTag root) {
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, writer);
		return writer.end().toByteArray();
	}
}
