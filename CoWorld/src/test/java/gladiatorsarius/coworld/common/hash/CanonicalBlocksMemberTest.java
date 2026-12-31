package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The walk over a root's {@code blocks} member, fed one shape of bytes at a time: every answer here is about a root
 * the walk cannot read, which it declines rather than judging.
 */
class CanonicalBlocksMemberTest {
	private static final int TAG_BYTE = 1;
	private static final int TAG_INT = 3;
	private static final int TAG_STRING = 8;
	private static final int TAG_LIST = 9;
	private static final int TAG_COMPOUND = 10;
	private static final byte[] KEY = "blocks".getBytes(StandardCharsets.UTF_8);

	@Test
	void theSameSectionListIsTheSameMember() {
		byte[] root = root(value(TAG_LIST, listOfInts(1, 2, 3)));

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aMemberThatIsNotAListIsDeclined() {
		byte[] compound = compound(0);
		byte[] root = root(value(TAG_COMPOUND, compound));

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aScalarWithNoPayloadIsDeclined() {
		byte[] root = root(new byte[]{TAG_INT});

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aLengthLongerThanTheRootIsDeclined() {
		byte[] string = new byte[]{TAG_STRING, 0, 0, 0, 40, 'a'};
		byte[] root = root(string);

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aNegativeLengthIsDeclined() {
		byte[] string = new byte[]{TAG_STRING, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF};
		byte[] root = root(string);

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aCountLargerThanTheBytesThatAreLeftIsDeclined() {
		byte[] list = new byte[]{TAG_LIST, 0, 0, 0, 100, TAG_INT, 0, 0, 0, 1};
		byte[] root = root(list);

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aNestingDeeperThanTheWalkAllowsIsDeclined() {
		byte[] nested = value(TAG_LIST, listOfInts());
		for (int depth = 0; depth < 140; depth++) {
			nested = value(TAG_LIST, concat(intBytes(1), nested));
		}

		assertFalse(CanonicalBlocksMember.identical(root(nested), root(nested)));
	}

	@Test
	void aKeyLongerThanTheRootIsDeclined() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(TAG_COMPOUND);
		out.writeBytes(intBytes(1));
		out.writeBytes(intBytes(1000));
		out.writeBytes(KEY);

		assertFalse(CanonicalBlocksMember.identical(out.toByteArray(), out.toByteArray()));
	}

	private static byte[] root(byte[] memberValue) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(TAG_COMPOUND);
		out.writeBytes(intBytes(1));
		out.writeBytes(intBytes(KEY.length));
		out.writeBytes(KEY);
		out.writeBytes(memberValue);
		return out.toByteArray();
	}

	private static byte[] value(int tag, byte[] payload) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(tag);
		out.writeBytes(payload);
		return out.toByteArray();
	}

	private static byte[] compound(int members) {
		return intBytes(members);
	}

	private static byte[] listOfInts(int... values) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.writeBytes(intBytes(values.length));
		for (int value : values) {
			out.write(TAG_INT);
			out.writeBytes(intBytes(value));
		}
		return out.toByteArray();
	}

	private static byte[] intBytes(int value) {
		return new byte[]{(byte) (value >>> 24), (byte) (value >>> 16), (byte) (value >>> 8), (byte) value};
	}

	private static byte[] concat(byte[] left, byte[] right) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.writeBytes(left);
		out.writeBytes(right);
		return out.toByteArray();
	}

	@Test
	void aRootTooShortToHoldACompoundHeaderIsDeclined() {
		assertFalse(CanonicalBlocksMember.identical(new byte[]{TAG_COMPOUND, 0, 0, 0}, new byte[]{TAG_COMPOUND, 0, 0, 0}));
	}

	@Test
	void aNegativeMemberCountIsDeclined() {
		byte[] root = concat(new byte[]{TAG_COMPOUND}, intBytes(-1));

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aMemberKeyWithANegativeLengthIsDeclined() {
		byte[] root = concat(concat(new byte[]{TAG_COMPOUND}, intBytes(1)), intBytes(-1));

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aRootWithNoBlocksMemberIsDeclined() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(TAG_COMPOUND);
		out.writeBytes(intBytes(1));
		out.writeBytes(intBytes(7));
		out.writeBytes("blocked".getBytes(StandardCharsets.UTF_8));
		out.writeBytes(value(TAG_LIST, listOfInts(1)));

		assertFalse(CanonicalBlocksMember.identical(out.toByteArray(), out.toByteArray()));
	}

	@Test
	void theBlocksMemberIsFoundAfterAnotherMember() {
		byte[] root = withFirstMemberThenBlocks();

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void anEmptyByteArrayAtTheEndOfTheRootIsRead() {
		byte[] root = root(new byte[]{7, 0, 0, 0, 0});

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	private static byte[] withFirstMemberThenBlocks() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(TAG_COMPOUND);
		out.writeBytes(intBytes(2));
		out.writeBytes(intBytes(7));
		out.writeBytes("chunk_x".getBytes(StandardCharsets.UTF_8));
		out.write(TAG_INT);
		out.writeBytes(intBytes(4));
		out.writeBytes(intBytes(KEY.length));
		out.writeBytes(KEY);
		out.writeBytes(value(TAG_LIST, listOfInts(1, 2)));
		return out.toByteArray();
	}

	@Test
	void aNestingExactlyAtTheWalkDepthIsStillWalked() {
		// The bound is the depth the walk accepts, not one past it. Each level is a compound holding a list
		// holding the level below, and the innermost int is stepped over at exactly the depth the decoder allows.
		byte[] nested = value(TAG_LIST, concat(intBytes(1), value(TAG_INT, intBytes(7))));
		for (int level = 0; level < 63; level++) {
			byte[] compound = value(TAG_COMPOUND,
				concat(intBytes(1), concat(concat(intBytes(1), "k".getBytes(StandardCharsets.UTF_8)), nested)));
			nested = value(TAG_LIST, concat(intBytes(1), compound));
		}

		assertTrue(CanonicalBlocksMember.identical(root(nested), root(nested)));
	}

	@Test
	void aCompoundNestedDeeperThanTheWalkAllowsIsDeclined() {
		// The existing nesting test stacks lists, one frame per level. A compound inside a list descends two frames
		// per level, so it reaches the bound at half the nesting and has to be declined there too.
		byte[] deep = named("k", 1, new byte[]{1});
		for (int level = 0; level < 200; level++) {
			deep = named("k", 9, concat(intBytes(1), concat(new byte[]{10}, concat(intBytes(1), deep))));
		}
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), concat(new byte[]{10}, concat(intBytes(1), deep)))));

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aCompoundOfFixedWidthMembersIsWalkedByTheirWidths() {
		// A short, an int, a long, a float and a double are the members whose end comes from the tag alone. Each
		// width has to be added to the position the value starts at, or the next member is read from inside this one.
		byte[] element = concat(new byte[]{10}, concat(intBytes(5), concat(
			named("s", 2, new byte[]{0, 7}),
			concat(named("i", 3, new byte[]{0, 0, 0, 7}),
				concat(named("l", 4, new byte[]{0, 0, 0, 0, 0, 0, 0, 7}),
					concat(named("f", 5, new byte[4]), named("d", 6, new byte[8])))))));
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), element)));

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aCompoundInsideTheListIsWalkedMemberByMember() {
		// One compound element holding a byte, a string and a byte array: every one of them has to be
		// stepped over exactly, or the walk lands inside a member and the member is declined.
		byte[] element = concat(new byte[]{10}, concat(intBytes(3), concat(
			named("a", 1, new byte[]{1}),
			concat(named("bb", 8, concat(intBytes(3), "xyz".getBytes(StandardCharsets.UTF_8))),
				named("ccc", 7, concat(intBytes(2), new byte[]{1, 2}))))));
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), element)));

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	private static byte[] named(String key, int tag, byte[] payload) {
		byte[] name = key.getBytes(StandardCharsets.UTF_8);
		return concat(concat(intBytes(name.length), name), concat(new byte[]{(byte) tag}, payload));
	}

	@Test
	void anEmptyArrayWhoseLengthEndsTheRootIsComplete() {
		// The length field is the last four bytes and says zero: the value ends exactly with the array.
		byte[] element = concat(new byte[]{7}, intBytes(0));
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), element)));

		assertTrue(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aScalarThatEndsExactlyAtTheRootIsAScalar() {
		// Each tag's payload is the last bytes of the array: the value is complete, so the walk must accept it.
		int[][] scalars = {{1, 1}, {2, 2}, {3, 4}, {4, 8}};
		for (int[] scalar : scalars) {
			byte[] element = new byte[1 + scalar[1]];
			element[0] = (byte) scalar[0];
			byte[] root = root(value(TAG_LIST, concat(intBytes(1), element)));

			assertTrue(CanonicalBlocksMember.identical(root, root), "a scalar of tag " + scalar[0] + " ends the root");
		}
	}

	@Test
	void aBlocksMemberWhoseValueStartsAtTheEndIsDeclined() {
		// The value of the only member begins exactly where the array ends: there are no bytes to walk.
		byte[] root = concat(concat(new byte[]{TAG_COMPOUND}, intBytes(1)),
			concat(intBytes(KEY.length), KEY));

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void anEmptyByteArrayBeforeTheBlocksMemberIsRead() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(TAG_COMPOUND);
		out.writeBytes(intBytes(2));
		out.writeBytes(intBytes(7));
		out.writeBytes("chunk_x".getBytes(StandardCharsets.UTF_8));
		out.write(7);
		out.writeBytes(intBytes(0));
		out.writeBytes(intBytes(KEY.length));
		out.writeBytes(KEY);
		out.writeBytes(value(TAG_LIST, listOfInts(1, 2)));

		assertTrue(CanonicalBlocksMember.identical(out.toByteArray(), out.toByteArray()),
			"an empty byte array is a complete value and the walk continues past it");
	}

	@Test
	void aValueThatEndsExactlyAtTheRootIsRead() {
		for (byte[] element : List.of(
			value(TAG_BYTE, new byte[]{1}),
			value(2, new byte[]{0, 1}),
			value(TAG_INT, intBytes(1)),
			value(4, new byte[]{0, 0, 0, 0, 0, 0, 0, 1}),
			value(5, intBytes(1)),
			value(6, new byte[]{0, 0, 0, 0, 0, 0, 0, 1}),
			value(TAG_STRING, concat(intBytes(1), new byte[]{'a'})),
			value(7, concat(intBytes(1), new byte[]{'a'})),
			value(11, concat(intBytes(1), intBytes(7))),
			value(12, concat(intBytes(1), new byte[]{0, 0, 0, 0, 0, 0, 0, 1})),
			value(TAG_LIST, intBytes(0)),
			value(TAG_COMPOUND, intBytes(0)))) {
			byte[] root = root(value(TAG_LIST, concat(intBytes(1), element)));

			assertTrue(CanonicalBlocksMember.identical(root, root),
				"a section list whose value ends exactly at the root must still be read");
		}
	}

	@Test
	void aByteArrayLengthWithASetSecondByteIsDeclined() {
		// The length field's second byte is set, so it states 65536 bytes in a root of twenty-five. Read without
		// that byte, the walk would take the length for zero and accept a value that runs past the array.
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), value(7, intBytes(0x00010000)))));

		assertFalse(CanonicalBlocksMember.identical(root, root),
			"a byte array whose stated length has its second byte set cannot fit the root");
	}

	@Test
	void aByteArrayLengthWithASetThirdByteIsDeclined() {
		// The same field with its third byte set instead: 256 bytes stated in a root of twenty-five.
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), value(7, intBytes(0x00000100)))));

		assertFalse(CanonicalBlocksMember.identical(root, root),
			"a byte array whose stated length has its third byte set cannot fit the root");
	}

	@Test
	void aLengthWithAHighByteSetIsDeclined() {
		byte[] hugeByteArray = value(7, new byte[]{1, 0, 0, 0});
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), hugeByteArray)));

		assertFalse(CanonicalBlocksMember.identical(root, root),
			"a byte array whose stated length is millions of bytes cannot fit the root");
	}

	@Test
	void aListCountWithAHighByteSetIsDeclined() {
		byte[] hugeList = value(TAG_LIST, new byte[]{1, 0, 0, 0});
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), hugeList)));

		assertFalse(CanonicalBlocksMember.identical(root, root),
			"a list whose stated count is millions of elements cannot fit the root");
	}

	@Test
	void aCompoundCountWithAHighByteSetIsDeclined() {
		byte[] hugeCompound = value(TAG_COMPOUND, new byte[]{1, 0, 0, 0});
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), hugeCompound)));

		assertFalse(CanonicalBlocksMember.identical(root, root),
			"a compound whose stated member count is millions cannot fit the root");
	}

	@Test
	void anEmptyByteArrayAtTheEndOfAListIsRead() {
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), value(7, intBytes(0)))));

		assertTrue(CanonicalBlocksMember.identical(root, root),
			"a byte array of no bytes that ends exactly at the root is still a value");
	}

	@Test
	void aCompoundWithAnEmptyMemberKeyIsRead() {
		byte[] inner = concat(concat(intBytes(1), intBytes(0)), value(TAG_INT, intBytes(5)));
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), value(TAG_COMPOUND, inner))));

		assertTrue(CanonicalBlocksMember.identical(root, root),
			"an empty key is a key of no bytes, and the value after it still has to be walked");
	}

	@Test
	void aMemberCountEqualToTheBytesThatAreLeftIsDeclined() {
		byte[] inner = concat(intBytes(4), value(TAG_INT, intBytes(5)));
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), value(TAG_COMPOUND, inner))));

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}

	@Test
	void aListCountEqualToTheBytesThatAreLeftIsDeclined() {
		byte[] inner = concat(intBytes(6), value(TAG_INT, intBytes(5)));
		byte[] root = root(value(TAG_LIST, concat(intBytes(1), value(TAG_LIST, inner))));

		assertFalse(CanonicalBlocksMember.identical(root, root));
	}
}
