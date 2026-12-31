package gladiatorsarius.coworld.common.hash;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * The {@code blocks} member of one canonical chunk root, compared where it sits in the root's own bytes.
 *
 * <p>A per-tick delta mostly runs on a chunk that did not move, and a chunk that did not move is captured to the same
 * section bytes twice. {@link CanonicalChunkDelta} answered that by decoding both roots - every section row of both,
 * on every completed tick, for every tracked chunk - only to find that the two section lists are equal. A member the
 * two captures carry identically holds the same rows on both sides, so no cell of it can differ and none of it has to
 * be decoded: the two members are compared as bytes, where they sit.
 *
 * <p>The walk below locates a member and skips values by their own tag and length. It builds no tag and no string, and
 * one call allocates the span of the member it was asked for. It is not a decoder and checks no rule of the format: a
 * root it cannot walk is one it reports as unknown, and the caller falls back to the decode it would have done anyway,
 * so a root is still refused by the decoder's own rules and never by a second copy of them.
 */
final class CanonicalBlocksMember {
	/** The root member a chunk delta compares. */
	private static final String BLOCKS = "blocks";
	/** The same key encoded, which is what a walk compares against. */
	private static final byte[] BLOCKS_KEY = BLOCKS.getBytes(StandardCharsets.UTF_8);
	/** The tag each value starts with, in the format-1 encoding. */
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
	/** The nesting {@link CanonicalReader} accepts, which bounds a walk the same way the decode is bounded. */
	private static final int MAX_DEPTH = 128;

	/** Where one member's value sits in the root it was found in, its own tag byte included. */
	private record Span(int start, int end) {
	}

	private CanonicalBlocksMember() {
	}

	/**
	 * True when both roots carry the same {@code blocks} member, byte for byte.
	 *
	 * <p>False when either root does not carry a list this walk can find, which sends the caller back to the decode:
	 * the answer here is "the same section list", never "the same chunk", so a root the walk cannot read is one it
	 * declines rather than one it judges.
	 */
	static boolean identical(byte[] left, byte[] right) {
		Span leftSpan = span(left);
		if (leftSpan == null) return false;
		Span rightSpan = span(right);
		if (rightSpan == null) return false;
		// Both spans start at their value's tag byte: a member that is not a list is not a section list, so the caller
		// decodes it and lets the decoder say why.
		if ((left[leftSpan.start()] & 0xFF) != TAG_LIST) return false;
		return Arrays.equals(left, leftSpan.start(), leftSpan.end(), right, rightSpan.start(), rightSpan.end());
	}

	/** The span of the {@code blocks} member's value in one root, or null when this walk cannot find it. */
	private static Span span(byte[] root) {
		if (root.length < 5 || (root[0] & 0xFF) != TAG_COMPOUND) return null;
		int members = intAt(root, 1);
		if (members < 0 || members > root.length) return null;
		int at = 5;
		for (int member = 0; member < members; member++) {
			if (at + 4 > root.length) return null;
			int keyLength = intAt(root, at);
			if (keyLength < 0 || at + 4L + keyLength > root.length) return null;
			int keyStart = at + 4;
			int valueStart = keyStart + keyLength;
			int end = skip(root, valueStart, 1);
			if (end < 0) return null;
			if (keyLength == BLOCKS_KEY.length
				&& Arrays.equals(root, keyStart, valueStart, BLOCKS_KEY, 0, BLOCKS_KEY.length)) {
				return new Span(valueStart, end);
			}
			at = end;
		}
		return null;
	}

	/**
	 * Where the value at {@code at} ends, its tag byte included, or -1 when the bytes do not hold one complete value.
	 *
	 * <p>Every length is checked against the bytes that are left before it is used, so a count that a malformed root
	 * states cannot walk past the end of the array.
	 */
	private static int skip(byte[] bytes, int at, int depth) {
		if (depth > MAX_DEPTH || at < 0 || at >= bytes.length) return -1;
		int type = bytes[at] & 0xFF;
		int payload = at + 1;
		return switch (type) {
			case TAG_BYTE -> payload + 1 <= bytes.length ? payload + 1 : -1;
			case TAG_SHORT -> payload + 2 <= bytes.length ? payload + 2 : -1;
			case TAG_INT, TAG_FLOAT -> payload + 4 <= bytes.length ? payload + 4 : -1;
			case TAG_LONG, TAG_DOUBLE -> payload + 8 <= bytes.length ? payload + 8 : -1;
			case TAG_BYTE_ARRAY, TAG_STRING -> sized(bytes, payload, 1);
			case TAG_INT_ARRAY -> sized(bytes, payload, Integer.BYTES);
			case TAG_LONG_ARRAY -> sized(bytes, payload, Long.BYTES);
			case TAG_LIST -> list(bytes, payload, depth);
			case TAG_COMPOUND -> compound(bytes, payload, depth);
			default -> -1;
		};
	}

	/** The end of a value that is one length and then that many elements of a fixed width. */
	private static int sized(byte[] bytes, int payload, int width) {
		if (payload + 4 > bytes.length) return -1;
		int length = intAt(bytes, payload);
		if (length < 0) return -1;
		long end = payload + 4L + (long) width * length;
		return end <= bytes.length ? (int) end : -1;
	}

	private static int list(byte[] bytes, int payload, int depth) {
		if (payload + 4 > bytes.length) return -1;
		int elements = intAt(bytes, payload);
		if (elements < 0 || elements > bytes.length) return -1;
		int at = payload + 4;
		for (int element = 0; element < elements; element++) {
			at = skip(bytes, at, depth + 1);
			if (at < 0) return -1;
		}
		return at;
	}

	private static int compound(byte[] bytes, int payload, int depth) {
		if (payload + 4 > bytes.length) return -1;
		int members = intAt(bytes, payload);
		if (members < 0 || members > bytes.length) return -1;
		int at = payload + 4;
		for (int member = 0; member < members; member++) {
			if (at + 4 > bytes.length) return -1;
			int keyLength = intAt(bytes, at);
			if (keyLength < 0 || at + 4L + keyLength > bytes.length) return -1;
			at = skip(bytes, at + 4 + keyLength, depth + 1);
			if (at < 0) return -1;
		}
		return at;
	}

	private static int intAt(byte[] bytes, int at) {
		return ((bytes[at] & 0xFF) << 24) | ((bytes[at + 1] & 0xFF) << 16) | ((bytes[at + 2] & 0xFF) << 8)
			| (bytes[at + 3] & 0xFF);
	}
}
