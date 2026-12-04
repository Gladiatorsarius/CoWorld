package gladiatorsarius.coworld.common.hash;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Writes one format-1 canonical value, per rejoin.md. Call {@link #rootCompound()}, add
 * members, then {@link #end()} and {@link #toByteArray()}.
 *
 * <p>Each value is buffered as bytes so compound keys can be sorted at close. This is
 * snapshot-time allocation, not per-tick; measure before changing the strategy.
 */
public final class CanonicalWriter {
	private static final int TAG_BYTE = 1;
	private static final int TAG_SHORT = 2;
	private static final int TAG_INT = 3;
	private static final int TAG_LONG = 4;
	private static final int TAG_FLOAT = 5;
	private static final int TAG_DOUBLE = 6;
	private static final int TAG_BYTE_ARRAY = 7;
	private static final int TAG_STRING = 8;
	private static final int TAG_LIST = 9;
	private static final int TAG_COMPOUND = 10;
	private static final int TAG_INT_ARRAY = 11;
	private static final int TAG_LONG_ARRAY = 12;

	private final Deque<Frame> frames = new ArrayDeque<>();
	private byte[] root;

	public CanonicalWriter rootCompound() {
		if (!frames.isEmpty() || root != null) {
			throw new IllegalStateException("root already started");
		}
		frames.push(new CompoundFrame(null));
		return this;
	}

	public CanonicalWriter beginCompound(String key) {
		requireCompoundParent();
		frames.push(new CompoundFrame(keyBytes(key)));
		return this;
	}

	public CanonicalWriter addCompound() {
		requireListParent();
		frames.push(new CompoundFrame(null));
		return this;
	}

	public CanonicalWriter beginList(String key) {
		requireCompoundParent();
		frames.push(new ListFrame(keyBytes(key)));
		return this;
	}

	public CanonicalWriter end() {
		Frame frame = frames.poll();
		if (frame == null) {
			throw new IllegalStateException("no open frame");
		}
		byte[] encoded = frame.encode();
		Frame parent = frames.peek();
		if (parent == null) {
			root = encoded;
		} else if (parent instanceof CompoundFrame compound) {
			compound.put(frame.key(), encoded);
		} else {
			((ListFrame) parent).add(encoded);
		}
		return this;
	}

	public CanonicalWriter putByte(String key, byte value) {
		return put(key, encodeByte(value));
	}

	public CanonicalWriter addByte(byte value) {
		return add(encodeByte(value));
	}

	public CanonicalWriter putShort(String key, short value) {
		return put(key, encodeShort(value));
	}

	public CanonicalWriter addShort(short value) {
		return add(encodeShort(value));
	}

	public CanonicalWriter putInt(String key, int value) {
		return put(key, encodeInt(value));
	}

	public CanonicalWriter addInt(int value) {
		return add(encodeInt(value));
	}

	public CanonicalWriter putLong(String key, long value) {
		return put(key, encodeLong(value));
	}

	public CanonicalWriter addLong(long value) {
		return add(encodeLong(value));
	}

	public CanonicalWriter putFloat(String key, float value) {
		return put(key, encodeFloat(value));
	}

	public CanonicalWriter addFloat(float value) {
		return add(encodeFloat(value));
	}

	public CanonicalWriter putDouble(String key, double value) {
		return put(key, encodeDouble(value));
	}

	public CanonicalWriter addDouble(double value) {
		return add(encodeDouble(value));
	}

	public CanonicalWriter putString(String key, String value) {
		return put(key, encodeString(value));
	}

	public CanonicalWriter putByteArray(String key, byte[] value) {
		return put(key, encodeByteArray(value));
	}

	public CanonicalWriter addByteArray(byte[] value) {
		return add(encodeByteArray(value));
	}

	public CanonicalWriter putIntArray(String key, int[] value) {
		return put(key, encodeIntArray(value));
	}

	public CanonicalWriter addIntArray(int[] value) {
		return add(encodeIntArray(value));
	}

	public CanonicalWriter putLongArray(String key, long[] value) {
		return put(key, encodeLongArray(value));
	}

	public CanonicalWriter addLongArray(long[] value) {
		return add(encodeLongArray(value));
	}

	public CanonicalWriter putUuid(String key, UUID value) {
		byte[] out = new byte[21];
		out[0] = TAG_BYTE_ARRAY;
		writeInt(out, 1, 16);
		writeLong(out, 5, value.getMostSignificantBits());
		writeLong(out, 13, value.getLeastSignificantBits());
		return put(key, out);
	}

	public CanonicalWriter addString(String value) {
		return add(encodeString(value));
	}

	public CanonicalWriter addList() {
		requireListParent();
		frames.push(new ListFrame(null));
		return this;
	}

	public byte[] toByteArray() {
		if (!frames.isEmpty()) {
			throw new IllegalStateException("unclosed frame");
		}
		if (root == null) {
			throw new IllegalStateException("root not started");
		}
		return root.clone();
	}

	private CanonicalWriter put(String key, byte[] encoded) {
		requireCompoundParent();
		((CompoundFrame) frames.peek()).put(keyBytes(key), encoded);
		return this;
	}

	private CanonicalWriter add(byte[] encoded) {
		requireListParent();
		((ListFrame) frames.peek()).add(encoded);
		return this;
	}

	private void requireCompoundParent() {
		if (!(frames.peek() instanceof CompoundFrame)) {
			throw new IllegalStateException("not in a compound");
		}
	}

	private void requireListParent() {
		if (!(frames.peek() instanceof ListFrame)) {
			throw new IllegalStateException("not in a list");
		}
	}

	private static byte[] encodeString(String value) {
		byte[] utf8 = utf8(value);
		byte[] out = new byte[5 + utf8.length];
		out[0] = TAG_STRING;
		writeInt(out, 1, utf8.length);
		System.arraycopy(utf8, 0, out, 5, utf8.length);
		return out;
	}

	private static byte[] encodeByte(byte value) {
		return new byte[] {TAG_BYTE, value};
	}

	private static byte[] encodeShort(short value) {
		return new byte[] {TAG_SHORT, (byte) (value >>> 8), (byte) value};
	}

	private static byte[] encodeInt(int value) {
		byte[] out = new byte[5];
		out[0] = TAG_INT;
		writeInt(out, 1, value);
		return out;
	}

	private static byte[] encodeLong(long value) {
		byte[] out = new byte[9];
		out[0] = TAG_LONG;
		writeLong(out, 1, value);
		return out;
	}

	private static byte[] encodeFloat(float value) {
		byte[] out = new byte[5];
		out[0] = TAG_FLOAT;
		writeInt(out, 1, Float.floatToRawIntBits(value));
		return out;
	}

	private static byte[] encodeDouble(double value) {
		byte[] out = new byte[9];
		out[0] = TAG_DOUBLE;
		writeLong(out, 1, Double.doubleToRawLongBits(value));
		return out;
	}

	private static byte[] encodeByteArray(byte[] value) {
		byte[] out = new byte[5 + value.length];
		out[0] = TAG_BYTE_ARRAY;
		writeInt(out, 1, value.length);
		System.arraycopy(value, 0, out, 5, value.length);
		return out;
	}

	private static byte[] encodeIntArray(int[] value) {
		byte[] out = new byte[5 + value.length * 4];
		out[0] = TAG_INT_ARRAY;
		writeInt(out, 1, value.length);
		for (int i = 0; i < value.length; i++) {
			writeInt(out, 5 + i * 4, value[i]);
		}
		return out;
	}

	private static byte[] encodeLongArray(long[] value) {
		byte[] out = new byte[5 + value.length * 8];
		out[0] = TAG_LONG_ARRAY;
		writeInt(out, 1, value.length);
		for (int i = 0; i < value.length; i++) {
			writeLong(out, 5 + i * 8, value[i]);
		}
		return out;
	}

	private static byte[] keyBytes(String key) {
		if (key == null) {
			throw new IllegalArgumentException("null key");
		}
		return utf8(key);
	}

	private static byte[] utf8(String value) {
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (Character.isHighSurrogate(c)) {
				if (i + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(i + 1))) {
					throw new IllegalArgumentException("unpaired high surrogate");
				}
				i++;
			} else if (Character.isLowSurrogate(c)) {
				throw new IllegalArgumentException("unpaired low surrogate");
			}
		}
		return value.getBytes(StandardCharsets.UTF_8);
	}

	private static void writeInt(byte[] out, int offset, int value) {
		out[offset] = (byte) (value >>> 24);
		out[offset + 1] = (byte) (value >>> 16);
		out[offset + 2] = (byte) (value >>> 8);
		out[offset + 3] = (byte) value;
	}

	private static void writeLong(byte[] out, int offset, long value) {
		out[offset] = (byte) (value >>> 56);
		out[offset + 1] = (byte) (value >>> 48);
		out[offset + 2] = (byte) (value >>> 40);
		out[offset + 3] = (byte) (value >>> 32);
		out[offset + 4] = (byte) (value >>> 24);
		out[offset + 5] = (byte) (value >>> 16);
		out[offset + 6] = (byte) (value >>> 8);
		out[offset + 7] = (byte) value;
	}

	private sealed interface Frame permits CompoundFrame, ListFrame {
		byte[] key();

		byte[] encode();
	}

	private static final class CompoundFrame implements Frame {
		private final byte[] key;
		private final TreeMap<byte[], byte[]> entries = new TreeMap<>(Arrays::compareUnsigned);

		private CompoundFrame(byte[] key) {
			this.key = key;
		}

		@Override
		public byte[] key() {
			return key;
		}

		private void put(byte[] memberKey, byte[] value) {
			if (entries.containsKey(memberKey)) {
				throw new IllegalArgumentException("duplicate compound key");
			}
			entries.put(memberKey, value);
		}

		@Override
		public byte[] encode() {
			long size = 5;
			for (var entry : entries.entrySet()) {
				size += 4 + entry.getKey().length + entry.getValue().length;
			}
			if (size > Integer.MAX_VALUE) {
				throw new IllegalStateException("compound too large");
			}
			byte[] out = new byte[(int) size];
			out[0] = TAG_COMPOUND;
			writeInt(out, 1, entries.size());
			int offset = 5;
			for (var entry : entries.entrySet()) {
				byte[] memberKey = entry.getKey();
				byte[] value = entry.getValue();
				writeInt(out, offset, memberKey.length);
				offset += 4;
				System.arraycopy(memberKey, 0, out, offset, memberKey.length);
				offset += memberKey.length;
				System.arraycopy(value, 0, out, offset, value.length);
				offset += value.length;
			}
			return out;
		}
	}

	private static final class ListFrame implements Frame {
		private final byte[] key;
		private final ByteArrayOutputStream elements = new ByteArrayOutputStream();
		private int count;

		private ListFrame(byte[] key) {
			this.key = key;
		}

		@Override
		public byte[] key() {
			return key;
		}

		private void add(byte[] value) {
			if (count == Integer.MAX_VALUE) {
				throw new IllegalStateException("list too large");
			}
			elements.write(value, 0, value.length);
			count++;
		}

		@Override
		public byte[] encode() {
			byte[] body = elements.toByteArray();
			if (body.length > Integer.MAX_VALUE - 5) {
				throw new IllegalStateException("list too large");
			}
			byte[] out = new byte[5 + body.length];
			out[0] = TAG_LIST;
			writeInt(out, 1, count);
			System.arraycopy(body, 0, out, 5, body.length);
			return out;
		}
	}
}
