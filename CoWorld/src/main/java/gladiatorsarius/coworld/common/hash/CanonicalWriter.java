package gladiatorsarius.coworld.common.hash;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

/**
 * Writes one format-1 canonical value, per rejoin.md. Call {@link #rootCompound()}, add
 * members, then {@link #end()} and {@link #toByteArray()}.
 *
 * <p>The value is built in one growable buffer instead of one byte array per value: a value's bytes are written where
 * they are appended, a list keeps its elements in place, and a compound orders its members once, at close. That keeps
 * a whole chunk snapshot proportional to its bytes rather than to the number of values in it: a full-height chunk
 * writes 98,304 block compounds, and one allocation per value put the previous encoder at 31 ms per chunk on the
 * benchmark box, against 6 ms once the buffer, the encoded keys and the frame buffers are reused.
 *
 * <p>Snapshot-time allocation, not per-tick: one writer, one buffer, one encoded-key cache and one reused frame per
 * nesting level. A key is encoded once per distinct key string, carries the first eight bytes of its encoding as a
 * sort value so ordering costs a long comparison rather than a byte comparison, and a closed frame keeps its buffers
 * for the next value at that depth, so a chunk allocates nothing per block.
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

	/** A frame header is its tag and count, and a compound member's is its key length. */
	private static final int HEADER = 5;
	private static final int MEMBER_HEADER = 4;
	/** The first eight bytes of a key's encoding, which is all ordering needs for the keys that do not share them. */
	private static final int SORT_BYTES = 8;
	/** Past this many distinct keys a writer stops remembering them, so a pathological key set cannot grow without end. */
	private static final int KEY_CACHE_LIMIT = 4096;

	private final KeyCache keys = new KeyCache();
	private Frame[] stack = new Frame[8];
	private byte[] buffer = new byte[8 * 1024];
	private int size;
	private int depth;
	private int rootStart = -1;
	private int rootLength;
	private Frame pending;
	private Key pendingKey;

	public CanonicalWriter rootCompound() {
		if (depth != 0 || rootStart >= 0) {
			throw new IllegalStateException("root already started");
		}
		push(true, null);
		return this;
	}

	public CanonicalWriter beginCompound(String key) {
		requireCompoundParent();
		push(true, keyBytes(key));
		return this;
	}

	public CanonicalWriter addCompound() {
		requireListParent();
		push(true, null);
		return this;
	}

	public CanonicalWriter beginList(String key) {
		requireCompoundParent();
		push(false, keyBytes(key));
		return this;
	}

	public CanonicalWriter addList() {
		requireListParent();
		push(false, null);
		return this;
	}

	public CanonicalWriter end() {
		if (depth == 0) {
			throw new IllegalStateException("no open frame");
		}
		Frame frame = stack[--depth];
		int start;
		if (frame.compound) {
			start = closeCompound(frame);
		} else {
			writeInt(frame.start + 1, frame.members);
			start = frame.start;
		}
		int length = size - start;
		if (depth == 0) {
			rootStart = start;
			rootLength = length;
		} else {
			stack[depth - 1].add(frame.key, start, length);
		}
		return this;
	}

	public CanonicalWriter putByte(String key, byte value) {
		beginMember(key);
		int at = append(TAG_BYTE, 2);
		buffer[at + 1] = value;
		return commitMember(at, 2);
	}

	public CanonicalWriter addByte(byte value) {
		beginElement();
		int at = append(TAG_BYTE, 2);
		buffer[at + 1] = value;
		return commitElement();
	}

	public CanonicalWriter putShort(String key, short value) {
		beginMember(key);
		int at = append(TAG_SHORT, 3);
		buffer[at + 1] = (byte) (value >>> 8);
		buffer[at + 2] = (byte) value;
		return commitMember(at, 3);
	}

	public CanonicalWriter addShort(short value) {
		beginElement();
		int at = append(TAG_SHORT, 3);
		buffer[at + 1] = (byte) (value >>> 8);
		buffer[at + 2] = (byte) value;
		return commitElement();
	}

	public CanonicalWriter putInt(String key, int value) {
		beginMember(key);
		int at = append(TAG_INT, 5);
		writeInt(buffer, at + 1, value);
		return commitMember(at, 5);
	}

	public CanonicalWriter addInt(int value) {
		beginElement();
		int at = append(TAG_INT, 5);
		writeInt(buffer, at + 1, value);
		return commitElement();
	}

	public CanonicalWriter putLong(String key, long value) {
		beginMember(key);
		int at = append(TAG_LONG, 9);
		writeLong(buffer, at + 1, value);
		return commitMember(at, 9);
	}

	public CanonicalWriter addLong(long value) {
		beginElement();
		int at = append(TAG_LONG, 9);
		writeLong(buffer, at + 1, value);
		return commitElement();
	}

	public CanonicalWriter putFloat(String key, float value) {
		beginMember(key);
		int at = append(TAG_FLOAT, 5);
		writeInt(buffer, at + 1, Float.floatToRawIntBits(value));
		return commitMember(at, 5);
	}

	public CanonicalWriter addFloat(float value) {
		beginElement();
		int at = append(TAG_FLOAT, 5);
		writeInt(buffer, at + 1, Float.floatToRawIntBits(value));
		return commitElement();
	}

	public CanonicalWriter putDouble(String key, double value) {
		beginMember(key);
		int at = append(TAG_DOUBLE, 9);
		writeLong(buffer, at + 1, Double.doubleToRawLongBits(value));
		return commitMember(at, 9);
	}

	public CanonicalWriter addDouble(double value) {
		beginElement();
		int at = append(TAG_DOUBLE, 9);
		writeLong(buffer, at + 1, Double.doubleToRawLongBits(value));
		return commitElement();
	}

	public CanonicalWriter putString(String key, String value) {
		byte[] utf8 = utf8(value);
		beginMember(key);
		int at = append(TAG_STRING, HEADER + utf8.length);
		writeInt(buffer, at + 1, utf8.length);
		System.arraycopy(utf8, 0, buffer, at + HEADER, utf8.length);
		return commitMember(at, HEADER + utf8.length);
	}

	public CanonicalWriter addString(String value) {
		byte[] utf8 = utf8(value);
		beginElement();
		int at = append(TAG_STRING, HEADER + utf8.length);
		writeInt(buffer, at + 1, utf8.length);
		System.arraycopy(utf8, 0, buffer, at + HEADER, utf8.length);
		return commitElement();
	}

	public CanonicalWriter putByteArray(String key, byte[] value) {
		beginMember(key);
		int at = append(TAG_BYTE_ARRAY, HEADER + value.length);
		writeInt(buffer, at + 1, value.length);
		System.arraycopy(value, 0, buffer, at + HEADER, value.length);
		return commitMember(at, HEADER + value.length);
	}

	public CanonicalWriter addByteArray(byte[] value) {
		beginElement();
		int at = append(TAG_BYTE_ARRAY, HEADER + value.length);
		writeInt(buffer, at + 1, value.length);
		System.arraycopy(value, 0, buffer, at + HEADER, value.length);
		return commitElement();
	}

	public CanonicalWriter putIntArray(String key, int[] value) {
		beginMember(key);
		int length = HEADER + value.length * Integer.BYTES;
		int at = append(TAG_INT_ARRAY, length);
		writeInt(buffer, at + 1, value.length);
		for (int index = 0; index < value.length; index++) {
			writeInt(buffer, at + HEADER + index * Integer.BYTES, value[index]);
		}
		return commitMember(at, length);
	}

	public CanonicalWriter addIntArray(int[] value) {
		beginElement();
		int length = HEADER + value.length * Integer.BYTES;
		int at = append(TAG_INT_ARRAY, length);
		writeInt(buffer, at + 1, value.length);
		for (int index = 0; index < value.length; index++) {
			writeInt(buffer, at + HEADER + index * Integer.BYTES, value[index]);
		}
		return commitElement();
	}

	public CanonicalWriter putLongArray(String key, long[] value) {
		beginMember(key);
		int length = HEADER + value.length * Long.BYTES;
		int at = append(TAG_LONG_ARRAY, length);
		writeInt(buffer, at + 1, value.length);
		for (int index = 0; index < value.length; index++) {
			writeLong(buffer, at + HEADER + index * Long.BYTES, value[index]);
		}
		return commitMember(at, length);
	}

	public CanonicalWriter addLongArray(long[] value) {
		beginElement();
		int length = HEADER + value.length * Long.BYTES;
		int at = append(TAG_LONG_ARRAY, length);
		writeInt(buffer, at + 1, value.length);
		for (int index = 0; index < value.length; index++) {
			writeLong(buffer, at + HEADER + index * Long.BYTES, value[index]);
		}
		return commitElement();
	}

	public CanonicalWriter putUuid(String key, UUID value) {
		beginMember(key);
		int at = append(TAG_BYTE_ARRAY, HEADER + 16);
		writeInt(buffer, at + 1, 16);
		writeLong(buffer, at + HEADER, value.getMostSignificantBits());
		writeLong(buffer, at + HEADER + Long.BYTES, value.getLeastSignificantBits());
		return commitMember(at, HEADER + 16);
	}

	/**
	 * Appends a list element whose canonical bytes are already written, which is what a capture uses for the values it
	 * writes thousands of times: the element is one copy instead of one encoder call per member. The caller owns the
	 * bytes' canonical form; {@code BlockCapture} builds them from {@link #putInt} and friends for the same state, so
	 * the fast path and the per-value path produce the same value.
	 */
	void addEntry(byte[] encoded, int length) {
		beginElement();
		if (length < 1 || length > encoded.length) {
			throw new IllegalArgumentException("invalid element length");
		}
		int at = append(0, length);
		System.arraycopy(encoded, 0, buffer, at, length);
		commitElement();
	}

	public byte[] toByteArray() {
		if (depth != 0) {
			throw new IllegalStateException("unclosed frame");
		}
		if (rootStart < 0) {
			throw new IllegalStateException("root not started");
		}
		return Arrays.copyOfRange(buffer, rootStart, rootStart + rootLength);
	}

	/**
	 * Validates that a member's parent is a compound and that its key is new there, and remembers where the value is
	 * about to be written. A refused key leaves the writer exactly as it was, so the member that was already there
	 * survives the refusal.
	 */
	private void beginMember(String key) {
		Frame parent = depth == 0 ? null : stack[depth - 1];
		if (parent == null || !parent.compound) {
			throw new IllegalStateException("not in a compound");
		}
		Key encoded = keyBytes(key);
		Key[] taken = parent.memberKeys;
		for (int index = 0; index < parent.members; index++) {
			if (taken[index] == encoded || Arrays.equals(taken[index].bytes, encoded.bytes)) {
				throw new IllegalArgumentException("duplicate compound key");
			}
		}
		pending = parent;
		pendingKey = encoded;
	}

	/** Validates that an element's parent is a list. */
	private void beginElement() {
		if (depth == 0 || stack[depth - 1].compound) {
			throw new IllegalStateException("not in a list");
		}
	}

	private CanonicalWriter commitMember(int start, int length) {
		pending.add(pendingKey, start, length);
		return this;
	}

	private CanonicalWriter commitElement() {
		stack[depth - 1].members++;
		return this;
	}

	/**
	 * Closes one compound: orders its members by unsigned UTF-8 key and leaves them contiguous, with the compound's
	 * header in front of them.
	 *
	 * <p>An empty compound is its header alone. A compound with one member already holds exactly its member's bytes,
	 * so the header is opened by moving those bytes up by the header's length. Otherwise the ordered members are
	 * written above them and moved down over the originals; every source is below that space, so the move never reads
	 * what it has already written. The root is the one frame nothing follows, so it stays where it was written.
	 *
	 * @return where the closed compound's value starts
	 */
	private int closeCompound(Frame frame) {
		int count = frame.members;
		int start = frame.start;
		if (count == 0) {
			reserve(HEADER);
			writeEmptyCompound(start);
			return start;
		}
		Key[] memberKeys = frame.memberKeys;
		int total = HEADER;
		for (int index = 0; index < count; index++) {
			total = Math.addExact(total, MEMBER_HEADER + memberKeys[index].bytes.length + frame.memberLengths[index]);
		}
		if (count == 1) {
			byte[] key = memberKeys[0].bytes;
			int shift = HEADER + MEMBER_HEADER + key.length;
			int length = size - start;
			reserve(shift);
			byte[] out = buffer;
			System.arraycopy(out, start, out, start + shift, length);
			out[start] = TAG_COMPOUND;
			writeInt(out, start + 1, 1);
			writeInt(out, start + HEADER, key.length);
			System.arraycopy(key, 0, out, start + HEADER + MEMBER_HEADER, key.length);
			return start;
		}
		order(frame.order, count, memberKeys);
		int base = reserve(total);
		byte[] out = buffer;
		out[base] = TAG_COMPOUND;
		writeInt(out, base + 1, count);
		int at = base + HEADER;
		for (int position = 0; position < count; position++) {
			int member = frame.order[position];
			byte[] key = memberKeys[member].bytes;
			writeInt(out, at, key.length);
			at += MEMBER_HEADER;
			System.arraycopy(key, 0, out, at, key.length);
			at += key.length;
			int length = frame.memberLengths[member];
			System.arraycopy(out, frame.memberStarts[member], out, at, length);
			at += length;
		}
		if (depth == 0) {
			// The root's members are the only bytes below it and nothing follows it, so it can stay where it is.
			return base;
		}
		System.arraycopy(out, base, out, start, total);
		size = start + total;
		return start;
	}

	/** Sorts member indexes by unsigned UTF-8 key, in place, without allocating. */
	private static void order(int[] order, int count, Key[] keys) {
		for (int index = 0; index < count; index++) {
			order[index] = index;
		}
		for (int index = 1; index < count; index++) {
			int moving = order[index];
			long movingSort = keys[moving].sort;
			int low = 0;
			int high = index;
			while (low < high) {
				int middle = (low + high) >>> 1;
				if (compare(keys[order[middle]], keys[moving], movingSort) <= 0) {
					low = middle + 1;
				} else {
					high = middle;
				}
			}
			System.arraycopy(order, low, order, low + 1, index - low);
			order[low] = moving;
		}
	}

	private static int compare(Key left, Key right, long rightSort) {
		int sort = Long.compareUnsigned(left.sort, rightSort);
		if (sort != 0) return sort;
		return Arrays.compareUnsigned(left.bytes, right.bytes);
	}

	/** Reserves {@code length} bytes at the end of the buffer and returns where they start. */
	private int append(int tag, int length) {
		int start = reserve(length);
		buffer[start] = (byte) tag;
		return start;
	}

	private int reserve(int length) {
		int start = size;
		int end = Math.addExact(start, length);
		ensureCapacity(end);
		size = end;
		return start;
	}

	/** The empty compound's header, which is its tag and a count of zero. */
	private void writeEmptyCompound(int start) {
		byte[] out = buffer;
		out[start] = TAG_COMPOUND;
		writeInt(out, start + 1, 0);
	}

	/**
	 * Makes room for {@code end} bytes. Only the array's capacity changes: it is private, nothing reads past the value
	 * being written, and a capacity that already holds {@code end} bytes is left alone, so how the capacity gets there
	 * is invisible to the bytes written. Closing a compound moves its bytes down and rewinds the write position, so
	 * the bytes a later value lands on may be anything; capacity says nothing about them.
	 */
	private void ensureCapacity(int end) {
		if (end <= buffer.length) {
			return;
		}
		int capacity = buffer.length;
		while (capacity < end) {
			capacity = capacity > Integer.MAX_VALUE / 2 ? Integer.MAX_VALUE : capacity * 2;
		}
		buffer = Arrays.copyOf(buffer, capacity);
	}

	private void push(boolean compound, Key key) {
		if (depth == stack.length) {
			stack = Arrays.copyOf(stack, depth * 2);
		}
		Frame frame = stack[depth];
		if (frame == null) {
			frame = new Frame();
			stack[depth] = frame;
		}
		frame.reset(compound, key);
		frame.start = size;
		if (!compound) {
			frame.start = append(TAG_LIST, HEADER);
		}
		depth++;
	}

	private void requireCompoundParent() {
		if (depth == 0 || !stack[depth - 1].compound) {
			throw new IllegalStateException("not in a compound");
		}
	}

	private void requireListParent() {
		if (depth == 0 || stack[depth - 1].compound) {
			throw new IllegalStateException("not in a list");
		}
	}

	private void writeInt(int offset, int value) {
		writeInt(buffer, offset, value);
	}

	/** One nesting level's open state, reused across values so a chunk's 98,304 compounds allocate nothing. */
	private static final class Frame {
		private boolean compound;
		private Key key;
		private int start;
		private int members;
		private Key[] memberKeys = new Key[8];
		private int[] memberStarts = new int[8];
		private int[] memberLengths = new int[8];
		private int[] order = new int[8];

		private void reset(boolean compound, Key key) {
			this.compound = compound;
			this.key = key;
			this.members = 0;
		}

		private void add(Key memberKey, int memberStart, int memberLength) {
			// An element of a list counts in `members` without passing through here, so a list that already holds
			// more members than the array was sized for arrives with `members` past its length.
			if (members >= memberKeys.length) {
				// Doubling always covers the member about to be written: a compound adds one at a time, and a list
				// arrives with `members` already past the length, where doubling is still the larger of the two.
				int capacity = members * 2;
				memberKeys = Arrays.copyOf(memberKeys, capacity);
				memberStarts = Arrays.copyOf(memberStarts, capacity);
				memberLengths = Arrays.copyOf(memberLengths, capacity);
				order = Arrays.copyOf(order, capacity);
			}
			memberKeys[members] = memberKey;
			memberStarts[members] = memberStart;
			memberLengths[members] = memberLength;
			members++;
		}
	}

	/** One encoded compound key: its UTF-8 bytes, and the first eight of them as the order it sorts in. */
	private static final class Key {
		private final byte[] bytes;
		private final long sort;

		private Key(byte[] bytes) {
			this.bytes = bytes;
			long prefix = 0;
			for (byte next : Arrays.copyOf(bytes, SORT_BYTES)) {
				prefix = prefix * 256 + Byte.toUnsignedInt(next);
			}
			this.sort = prefix;
		}
	}

	private Key keyBytes(String key) {
		if (key == null) {
			throw new IllegalArgumentException("null key");
		}
		Key cached = keys.get(key);
		if (cached != null) return cached;
		Key encoded = new Key(utf8(key));
		keys.put(key, encoded);
		return encoded;
	}

	/**
	 * The encoded-key cache: one key per distinct key string, remembered only until the cache is full, so a
	 * pathological key set cannot grow the writer without end. A key past the limit is simply not remembered - it is
	 * rebuilt on its next use, with the same bytes and the same sort value, so nothing a value is written as changes.
	 */
	private static final class KeyCache {
		private final Map<String, Key> keys = new java.util.IdentityHashMap<>();

		private Key get(String key) {
			return keys.get(key);
		}

		/** Remembers the key unless the cache is full, and answers the key it replaced, as a map's put does. */
		private Key put(String key, Key value) {
			if (keys.size() >= KEY_CACHE_LIMIT) {
				return null;
			}
			return keys.put(key, value);
		}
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
}
