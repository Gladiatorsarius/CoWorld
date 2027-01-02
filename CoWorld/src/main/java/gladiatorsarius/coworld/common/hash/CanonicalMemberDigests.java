package gladiatorsarius.coworld.common.hash;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One digest per member of a canonical root, so two sides of a rejoin comparison can name the member that differs
 * instead of only the fact that the whole value does.
 *
 * <p>{@code docs/rejoin.md} compares one digest, so a chunk answered {@code REPLACEMENT} says nothing about why: a
 * random tick that changed a block, an entity that moved, a scheduled tick that came due and a field a comparison
 * should have held out all read the same from the outside. The client's child holds the cached chunk and the real
 * server holds the capture, and neither can read the other's bytes, so each side reports the same per-member digests
 * for the same chunk and the two lines are compared in the log. This is a diagnostic, not a second hash format: the
 * verdict a rejoin is answered with is still the one digest of {@link CanonicalChunkHasher#comparison}.
 *
 * <p>It walks the encoding the way the comparison digest does and allocates nothing but the digests it returns. A
 * canonical that does not walk cleanly answers the members it reached, because a diagnostic that refuses is worse than
 * one that is incomplete: it would hide the very difference it exists to name.
 */
public final class CanonicalMemberDigests {
	private static final HexFormat HEX = HexFormat.of();
	private static final int TAG_COMPOUND = 10;
	private static final String EXTRA = "extra";
	/** How many hex characters of each member digest are reported: four bytes is enough to tell two apart. */
	private static final int REPORTED_BYTES = 4;

	private CanonicalMemberDigests() {
	}

	/**
	 * Every root member's own digest, and {@code extra}'s members beside it under {@code extra.} names.
	 *
	 * @return member name to the first four bytes of its SHA-256, in encoding order
	 */
	public static Map<String, String> of(byte[] canonical) {
		Map<String, String> digests = new LinkedHashMap<>();
		walk(canonical, 0, digests, "");
		return digests;
	}

	/** One line's worth of {@code name=hex} pairs, in encoding order, for a log line that names a chunk. */
	public static String line(byte[] canonical) {
		StringBuilder line = new StringBuilder();
		of(canonical).forEach((name, digest) -> {
			if (!line.isEmpty()) line.append(',');
			line.append(name).append('=').append(digest);
		});
		return line.toString();
	}

	/** The members of the compound whose tag byte sits at {@code at}, and of {@code extra} one level in. */
	private static void walk(byte[] canonical, int at, Map<String, String> digests, String prefix) {
		if (!hasCompoundRoom(canonical, at) || canonical[at] != TAG_COMPOUND) return;
		var buffer = ByteBuffer.wrap(canonical);
		buffer.position(at + 1);
		try {
			int members = buffer.getInt();
			for (int member = 0; member < members; member++) {
				int keyLength = buffer.getInt();
				if (!fits(keyLength, buffer)) return;
				int keyStart = buffer.position();
				String key = new String(canonical, keyStart, keyLength, StandardCharsets.UTF_8);
				buffer.position(keyStart + keyLength);
				int tagStart = buffer.position();
				int tag = buffer.get() & 0xFF;
				skip(buffer, tag);
				digests.put(prefix + key, digest(canonical, tagStart, buffer.position()));
				if (tag == TAG_COMPOUND && EXTRA.equals(key) && prefix.isEmpty()) {
					walk(canonical, tagStart, digests, EXTRA + ".");
				}
			}
		} catch (BufferUnderflowException | IllegalArgumentException malformed) {
			// Whatever the walk reached is still worth reporting; the caller's failure message says the value did not
			// walk, so an incomplete answer is not mistaken for a matching one.
		}
	}

	/**
	 * Whether a count read from the buffer can fit in what is left of it: a non-negative count no longer than the
	 * bytes remaining. A count that exactly equals the bytes left is accepted, which is why only the counts that cannot
	 * end a value come here: a member count and a key length both have their tag and that tag's value behind them, so
	 * equality there is a malformed value whose next read underflows and the walk answers the same map either way. A
	 * string or a list length can end the value, so its guard stays in the walk where the boundary is a real case.
	 */
	private static boolean fits(int count, ByteBuffer buffer) {
		return count >= 0 && count <= buffer.remaining();
	}

	/**
	 * Whether the compound tag at {@code at} has the five bytes a tag and its member count need. Fewer can only be a
	 * compound with no members, which the walk answers identically either way, and a recursive walk is only entered for
	 * a compound {@code skip} has already stepped over, so the shorter form is unreachable there.
	 */
	private static boolean hasCompoundRoom(byte[] canonical, int at) {
		return canonical.length - at >= 5;
	}

	/** The first four bytes of the SHA-256 of the bytes from {@code from} to {@code to}. */
	private static String digest(byte[] canonical, int from, int to) {
		MessageDigest digest;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException missing) {
			throw new IllegalStateException("SHA-256 unavailable", missing);
		}
		digest.update(canonical, from, to - from);
		byte[] whole = digest.digest();
		byte[] head = new byte[REPORTED_BYTES];
		System.arraycopy(whole, 0, head, 0, REPORTED_BYTES);
		return HEX.formatHex(head);
	}

	/** Steps over one complete tagged value whose tag has already been read. */
	private static void skip(ByteBuffer buffer, int tag) {
		switch (tag) {
			case 1 -> buffer.position(buffer.position() + Byte.BYTES);
			case 2 -> buffer.position(buffer.position() + Short.BYTES);
			case 3, 5 -> buffer.position(buffer.position() + Integer.BYTES);
			case 4, 6 -> buffer.position(buffer.position() + Long.BYTES);
			case 7 -> skipArray(buffer, Byte.BYTES);
			case 8 -> {
				int length = buffer.getInt();
				if (length < 0 || length > buffer.remaining()) throw new IllegalArgumentException("string");
				buffer.position(buffer.position() + length);
			}
			case 9 -> {
				int elements = buffer.getInt();
				if (elements < 0 || elements > buffer.remaining()) throw new IllegalArgumentException("list");
				for (int element = 0; element < elements; element++) {
					skip(buffer, buffer.get() & 0xFF);
				}
			}
			case TAG_COMPOUND -> {
				int members = buffer.getInt();
				if (!fits(members, buffer)) throw new IllegalArgumentException("compound");
				for (int member = 0; member < members; member++) {
					int keyLength = buffer.getInt();
					if (!fits(keyLength, buffer)) throw new IllegalArgumentException("key");
					buffer.position(buffer.position() + keyLength);
					skip(buffer, buffer.get() & 0xFF);
				}
			}
			case 11 -> skipArray(buffer, Integer.BYTES);
			case 12 -> skipArray(buffer, Long.BYTES);
			default -> throw new IllegalArgumentException("unknown tag " + tag);
		}
	}

	/** Steps over a counted array of fixed-width elements. */
	private static void skipArray(ByteBuffer buffer, int elementBytes) {
		int elements = buffer.getInt();
		long bytes = (long) elements * elementBytes;
		if (elements < 0 || bytes > buffer.remaining()) throw new IllegalArgumentException("array");
		buffer.position(buffer.position() + (int) bytes);
	}
}
