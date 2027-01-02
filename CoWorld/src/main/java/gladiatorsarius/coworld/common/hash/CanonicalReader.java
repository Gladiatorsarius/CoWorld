package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Reads one uncompressed format-1 compound. Mixed-tag lists are canonical input, not a promise
 * of vanilla NBT serialization compatibility. It does not validate or install chunk state.
 */
public final class CanonicalReader {
	private static final int MAX_RECURSIVE_DEPTH = 128;

	/**
	 * Per-input decode budget. The root counts as one value and starts at depth one; the reader's
	 * hard depth ceiling is 128. Validate the local policy at setup, outside bad-snapshot handling.
	 */
	public record Limits(int bytes, int depth, int values) {
		public Limits {
			if (bytes < 1 || depth < 1 || depth > MAX_RECURSIVE_DEPTH || values < 1) {
				throw new IllegalArgumentException("invalid canonical decode limits");
			}
		}
	}

	/**
	 * The one decode budget a snapshot root is read under: one packet's snapshot, the reader's nesting ceiling, and
	 * enough values for a chunk root. The server, the relayed-snapshot agent and every proof read a root through this
	 * constant, so a limit change reaches all of them.
	 */
	public static final Limits SNAPSHOT_LIMITS =
		new Limits(SnapshotPackets.SNAPSHOT_LIMIT, 32, 4_000_000);

	private final byte[] encoded;
	private final ByteBuffer buffer;
	private final CharsetDecoder utf8 = StandardCharsets.UTF_8.newDecoder();
	private final int maxDepth;
	private int valuesLeft;

	private CanonicalReader(byte[] encoded, Limits limits) {
		this.encoded = encoded;
		this.buffer = ByteBuffer.wrap(encoded);
		this.maxDepth = limits.depth();
		this.valuesLeft = limits.values();
	}

	/**
	 * The caller owns stable input bytes and separately bounds decompression and all in-flight inputs.
	 * Canonical writer output outside these limits is declined. Float/double bits are read directly
	 * into JVM primitives without text conversion; signaling NaNs are subject to JVM representation.
	 */
	public static CompoundTag decodeRoot(byte[] encoded, Limits limits) {
		if (encoded.length == 0 || encoded.length > limits.bytes() || encoded[0] != Tag.TAG_COMPOUND) {
			throw new IllegalArgumentException("invalid canonical root tag or length");
		}
		var reader = new CanonicalReader(encoded, limits);
		try {
			var root = (CompoundTag) reader.value(1);
			if (reader.buffer.hasRemaining()) throw reader.invalid("trailing bytes");
			return root;
		} catch (BufferUnderflowException truncated) {
			throw reader.invalid("truncated value");
		}
	}

	@SuppressWarnings("removal") // DoubleTag/FloatTag factories can fold negative zero.
	private Tag value(int depth) {
		if (depth > maxDepth || valuesLeft == 0) throw invalid("decode budget");
		valuesLeft--;
		return switch (buffer.get()) {
			case Tag.TAG_BYTE -> ByteTag.valueOf(buffer.get());
			case Tag.TAG_SHORT -> ShortTag.valueOf(buffer.getShort());
			case Tag.TAG_INT -> IntTag.valueOf(buffer.getInt());
			case Tag.TAG_LONG -> LongTag.valueOf(buffer.getLong());
			case Tag.TAG_FLOAT -> new FloatTag(Float.intBitsToFloat(buffer.getInt()));
			case Tag.TAG_DOUBLE -> new DoubleTag(Double.longBitsToDouble(buffer.getLong()));
			case Tag.TAG_BYTE_ARRAY -> readByteArray();
			case Tag.TAG_STRING -> StringTag.valueOf(text(count(1)));
			case Tag.TAG_LIST -> readList(depth);
			case Tag.TAG_COMPOUND -> readCompound(depth);
			case Tag.TAG_INT_ARRAY -> readIntArray();
			case Tag.TAG_LONG_ARRAY -> readLongArray();
			default -> throw invalid("unknown tag");
		};
	}

	private ListTag readList(int depth) {
		int size = collectionSize(2); // At least a tag and one payload byte per element.
		var list = new ListTag();
		for (int i = 0; i < size; i++) list.add(value(depth + 1));
		return list;
	}

	private CompoundTag readCompound(int depth) {
		int size = collectionSize(6); // Key length, a tag and at least one payload byte.
		var compound = new CompoundTag();
		int prevStart = -1;
		int prevEnd = -1;
		for (int i = 0; i < size; i++) {
			int length = count(1);
			int start = buffer.position();
			int end = start + length;
			// The first key has nothing before it to be compared with; every later one does.
			if (i > 0 && Arrays.compareUnsigned(encoded, prevStart, prevEnd, encoded, start, end) >= 0) {
				throw invalid("duplicate or unordered key");
			}
			String key = text(length);
			compound.put(key, value(depth + 1));
			prevStart = start;
			prevEnd = end;
		}
		return compound;
	}

	private int collectionSize(int minimumElementBytes) {
		int size = count(minimumElementBytes);
		if (size > valuesLeft) throw invalid("decode budget");
		return size;
	}

	private ByteArrayTag readByteArray() {
		byte[] data = new byte[count(1)];
		buffer.get(data);
		return new ByteArrayTag(data);
	}

	private IntArrayTag readIntArray() {
		int[] data = new int[count(Integer.BYTES)];
		for (int i = 0; i < data.length; i++) data[i] = buffer.getInt();
		return new IntArrayTag(data);
	}

	private LongArrayTag readLongArray() {
		long[] data = new long[count(Long.BYTES)];
		for (int i = 0; i < data.length; i++) data[i] = buffer.getLong();
		return new LongArrayTag(data);
	}

	private int count(int minimumElementBytes) {
		int size = buffer.getInt();
		// Larger unsigned values cannot fit in a Java byte array. Divide before comparing to avoid overflow.
		if (size < 0 || size > buffer.remaining() / minimumElementBytes) throw invalid("invalid count");
		return size;
	}

	private String text(int length) {
		int start = buffer.position();
		try {
			String text = utf8.decode(ByteBuffer.wrap(encoded, start, length)).toString();
			buffer.position(start + length);
			return text;
		} catch (CharacterCodingException malformed) {
			throw invalid("invalid UTF-8");
		}
	}

	private IllegalArgumentException invalid(String reason) {
		return new IllegalArgumentException("invalid canonical compound at byte " + buffer.position() + ": " + reason);
	}
}
