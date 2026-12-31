package gladiatorsarius.coworld.common.hash;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 of a format-1 canonical value, per rejoin.md. */
public final class CanonicalChunkHasher {
	private static final HexFormat HEX = HexFormat.of();
	private static final int TAG_LONG = 4;
	private static final int TAG_COMPOUND = 10;
	private static final int TAG_LIST = 9;
	private static final byte[] ZERO_LONG = new byte[8];
	/** The compound member holding the level-global counter the comparison digest leaves out, and where it lives. */
	private static final String COUNTER_PARENT = "extra";
	private static final String COUNTER = "sub_tick_count";

	private CanonicalChunkHasher() {
	}

	public static byte[] hash(byte[] canonical) {
		return digest().digest(canonical);
	}

	/**
	 * The digest a rejoin comparison is made with: the format-1 digest of the same canonical, with the value of
	 * {@code extra.sub_tick_count} held at zero.
	 *
	 * <p>{@code docs/rejoin.md} compares a cached copy against the server's completed-tick snapshot. That counter is
	 * the level's own sub-tick counter, not content of the chunk: it advances with every capture's level and is
	 * carried only so an install can restore the level's counter. Two captures of one unchanged chunk therefore never
	 * share a format-1 digest, and every declared chunk answered {@code REPLACEMENT} (run 52950796741). Both sides
	 * compare over this digest instead, and the canonical value itself keeps the real counter: installs, sub-tick
	 * restoration and {@link ChunkSnapshotCapture#HASH_FORMAT} are untouched.
	 *
	 * <p>A canonical with no such member is hashed as it stands, which is the same answer for both sides of a
	 * comparison that never had a counter to leave out.
	 */
	public static byte[] comparison(byte[] canonical) {
		int[] counter = counterValue(canonical);
		MessageDigest digest = digest();
		if (counter == null) {
			digest.update(canonical);
			return digest.digest();
		}
		digest.update(canonical, 0, counter[0]);
		digest.update(ZERO_LONG);
		digest.update(canonical, counter[1], canonical.length - counter[1]);
		return digest.digest();
	}

	public static String hex(byte[] digest) {
		if (digest.length != 32) {
			throw new IllegalArgumentException("digest must be 32 bytes");
		}
		return HEX.formatHex(digest);
	}

	/**
	 * Where the {@code extra.sub_tick_count} value's eight bytes sit, as {@code {start, end}}, or null when the
	 * canonical holds no such member.
	 *
	 * <p>It walks the encoding instead of decoding it: the walk allocates nothing beyond the buffer view, and it
	 * reads only the members on the way to the one field, so it costs a fraction of the hash it feeds. A canonical
	 * that does not walk cleanly answers null, which hashes it as it stands - a comparison that cannot leave the
	 * counter out then differs and the server sends the chunk, which is the safe direction.
	 */
	private static int[] counterValue(byte[] canonical) {
		if (canonical.length < 5 || canonical[0] != TAG_COMPOUND) return null;
		var buffer = ByteBuffer.wrap(canonical);
		buffer.position(1);
		try {
			int members = buffer.getInt();
			for (int member = 0; member < members; member++) {
				int keyStart = skipKey(buffer);
				int tag = buffer.get() & 0xFF;
				if (tag == TAG_COMPOUND && isKey(canonical, keyStart, COUNTER_PARENT)) {
					return counterIn(canonical, buffer);
				}
				skipValue(buffer, tag);
			}
		} catch (BufferUnderflowException | IllegalArgumentException malformed) {
			return null;
		}
		return null;
	}

	/** The counter inside the compound whose member count is next in the buffer. */
	private static int[] counterIn(byte[] canonical, ByteBuffer buffer) {
		int members = buffer.getInt();
		for (int member = 0; member < members; member++) {
			int keyStart = skipKey(buffer);
			int tag = buffer.get() & 0xFF;
			if (tag == TAG_LONG && isKey(canonical, keyStart, COUNTER)) {
				int start = buffer.position();
				buffer.position(start + Long.BYTES);
				return new int[] {start, start + Long.BYTES};
			}
			skipValue(buffer, tag);
		}
		return null;
	}

	/** Reads one member's key length and key, leaving the buffer on that member's tag. Returns where the key started. */
	private static int skipKey(ByteBuffer buffer) {
		int length = buffer.getInt();
		if (length < 0 || length > buffer.remaining()) throw new IllegalArgumentException("invalid key length");
		int start = buffer.position();
		buffer.position(start + length);
		return start;
	}

	/** Whether the key at that position is exactly {@code key}, in the UTF-8 bytes the encoding carries. */
	private static boolean isKey(byte[] canonical, int start, String key) {
		byte[] wanted = key.getBytes(StandardCharsets.UTF_8);
		if (canonical.length - start < wanted.length) return false;
		for (int index = 0; index < wanted.length; index++) {
			if (canonical[start + index] != wanted[index]) return false;
		}
		return true;
	}

	/** Steps over one complete tagged value whose tag has already been read. */
	private static void skipValue(ByteBuffer buffer, int tag) {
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
			case TAG_LIST -> {
				int elements = buffer.getInt();
				if (elements < 0 || elements > buffer.remaining()) throw new IllegalArgumentException("list");
				for (int element = 0; element < elements; element++) {
					skipValue(buffer, buffer.get() & 0xFF);
				}
			}
			case TAG_COMPOUND -> {
				int members = buffer.getInt();
				if (members < 0 || members > buffer.remaining()) throw new IllegalArgumentException("compound");
				for (int member = 0; member < members; member++) {
					skipKey(buffer);
					skipValue(buffer, buffer.get() & 0xFF);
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

	private static MessageDigest digest() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 unavailable", e);
		}
	}
}
