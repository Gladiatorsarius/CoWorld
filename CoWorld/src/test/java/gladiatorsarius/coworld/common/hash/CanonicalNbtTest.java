package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.EndTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.util.HexFormat;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CanonicalNbtTest {
	private static byte[] encode(Consumer<CanonicalWriter> body) {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		body.accept(writer);
		writer.end();
		return writer.toByteArray();
	}

	private static byte[] put(Tag tag) {
		return encode(writer -> CanonicalNbt.put("v", tag, writer));
	}

	private static byte[] hex(String value) {
		return HexFormat.of().parseHex(value);
	}

	@Test
	void putsByteTag() {
		assertArrayEquals(hex("0a000000010000000176017f"), put(ByteTag.valueOf((byte) 0x7f)));
	}

	@Test
	void putsShortTag() {
		assertArrayEquals(hex("0a00000001000000017602fffe"), put(ShortTag.valueOf((short) -2)));
	}

	@Test
	void putsIntTag() {
		assertArrayEquals(hex("0a0000000100000001760301020304"), put(IntTag.valueOf(0x01020304)));
	}

	@Test
	void putsLongTag() {
		assertArrayEquals(hex("0a000000010000000176040102030405060708"),
			put(LongTag.valueOf(0x0102030405060708L)));
	}

	@Test
	void putsFloatTagPreservingNanPayload() {
		assertArrayEquals(hex("0a000000010000000176057fc00001"),
			put(FloatTag.valueOf(Float.intBitsToFloat(0x7fc00001))));
	}

	@Test
	void putsDoubleTagPreservingNanPayload() {
		assertArrayEquals(hex("0a000000010000000176067ff8000000000001"),
			put(DoubleTag.valueOf(Double.longBitsToDouble(0x7ff8000000000001L))));
	}

	@Test
	void putsStringTag() {
		assertArrayEquals(hex("0a0000000100000001760800000002c3a9"), put(StringTag.valueOf("é")));
	}

	@Test
	void putsByteArrayTag() {
		assertArrayEquals(hex("0a0000000100000001760700000003010203"),
			put(new ByteArrayTag(new byte[] {1, 2, 3})));
	}

	@Test
	void putsIntArrayTag() {
		assertArrayEquals(hex("0a0000000100000001760b0000000200000001ffffffff"),
			put(new IntArrayTag(new int[] {1, -1})));
	}

	@Test
	void putsLongArrayTag() {
		assertArrayEquals(hex("0a0000000100000001760c000000010000000000000001"),
			put(new LongArrayTag(new long[] {1})));
	}

	@Test
	void putsNestedCompoundSortedByKey() {
		CompoundTag compound = new CompoundTag();
		compound.putInt("b", 1);
		compound.putInt("a", 2);

		assertArrayEquals(hex("0a0000000100000001760a00000002"
				+ "0000000161030000000200000001620300000001"),
			put(compound));
	}

	@Test
	void putsCompoundListPreservingOrder() {
		ListTag list = new ListTag();
		CompoundTag first = new CompoundTag();
		first.putInt("x", 1);
		CompoundTag second = new CompoundTag();
		second.putInt("x", 2);
		list.add(first);
		list.add(second);

		assertArrayEquals(hex("0a0000000100000001760900000002"
				+ "0a0000000100000001780300000001"
				+ "0a0000000100000001780300000002"),
			put(list));
	}

	@Test
	void putsAListOfListsThroughTheRecursiveAdd() {
		ListTag inner = new ListTag();
		inner.add(IntTag.valueOf(1));
		inner.add(IntTag.valueOf(2));
		ListTag outer = new ListTag();
		outer.add(inner);

		var decoded = CanonicalReader.decodeRoot(put(outer), new CanonicalReader.Limits(1 << 20, 32, 64));
		var read = decoded.getList("v").orElseThrow().getList(0).orElseThrow();

		assertEquals(2, read.size(), "the inner list keeps both of its own entries");
		assertEquals(1, read.getInt(0).orElseThrow());
		assertEquals(2, read.getInt(1).orElseThrow());
	}

	@Test
	void putsEmptyList() {
		assertArrayEquals(hex("0a0000000100000001760900000000"), put(new ListTag()));
	}

	@Test
	void putsEmptyCompound() {
		assertArrayEquals(hex("0a0000000100000001760a00000000"), put(new CompoundTag()));
	}

	@Test
	void putsAllCompoundMembersAtRoot() {
		CompoundTag compound = new CompoundTag();
		compound.putInt("z", 1);
		compound.putInt("a", 2);

		assertArrayEquals(hex("0a0000000200000001610300000002000000017a0300000001"),
			encode(writer -> CanonicalNbt.putAll(compound, writer)));
	}

	@Test
	void rejectsEndTag() {
		assertThrows(IllegalArgumentException.class, () -> put(EndTag.INSTANCE));
	}
}
