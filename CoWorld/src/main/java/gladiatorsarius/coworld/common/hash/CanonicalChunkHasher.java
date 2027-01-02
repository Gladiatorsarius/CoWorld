package gladiatorsarius.coworld.common.hash;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/** SHA-256 of a format-1 canonical value, per rejoin.md. */
public final class CanonicalChunkHasher {
	private static final HexFormat HEX = HexFormat.of();
	private static final int TAG_LONG = 4;
	private static final int TAG_COMPOUND = 10;
	private static final int TAG_LIST = 9;
	private static final byte[] ZERO_LONG = new byte[8];
	/** The compound member holding the fields a comparison leaves out, and the two fields it does. */
	private static final String COUNTER_PARENT = "extra";
	private static final String COUNTER = "sub_tick_count";
	private static final String INHABITED_TIME = "inhabited_time";
	/** The members of {@code extra} a comparison holds at zero, in the order the encoding carries them. */
	private static final List<String> HELD_AT_ZERO = List.of(INHABITED_TIME, COUNTER);

	private CanonicalChunkHasher() {
	}

	public static byte[] hash(byte[] canonical) {
		return digest().digest(canonical);
	}

	/**
	 * The digest a rejoin comparison is made with: the format-1 digest of the same canonical, with the values of
	 * {@code extra.sub_tick_count} and {@code extra.inhabited_time} held at zero.
	 *
	 * <p>{@code docs/rejoin.md} compares a cached copy against the server's completed-tick snapshot. Both of those
	 * fields advance with time rather than with the chunk, and both are counted by the format-1 digest, so two captures
	 * of one unchanged chunk never share that digest:
	 *
	 * <ul>
	 * <li>{@code sub_tick_count} is the level's own sub-tick counter, not content of the chunk: it advances with every
	 * capture's level and is carried only so an install can restore the level's counter (run 52950796741).</li>
	 * <li>{@code inhabited_time} is the chunk's own loaded time near a player: the real server adds to it on every tick
	 * the chunk is inhabited, so the copy a client kept is behind by exactly the ticks it was away. A rejoin's
	 * declared chunks are the ones in the player's active area, which is where a player stands, so with that field
	 * counted no declaration could ever be confirmed (run 52955600036: all 22 declared chunks answered
	 * {@code REPLACEMENT}).</li>
	 * </ul>
	 *
	 * <p>Both sides compare over this digest instead, and the canonical value itself keeps the real values: installs,
	 * sub-tick restoration and {@link ChunkSnapshotCapture#HASH_FORMAT} are untouched, so a reused chunk's copy is
	 * still replaced with the server's own values the moment it is installed.
	 *
	 * <p>A canonical with no such member is hashed as it stands, which is the same answer for both sides of a
	 * comparison that never had one to leave out.
	 */
	public static byte[] comparison(byte[] canonical) {
		List<int[]> held = heldSpans(canonical);
		MessageDigest digest = digest();
		if (held.isEmpty()) {
			digest.update(canonical);
			return digest.digest();
		}
		int from = 0;
		for (int[] span : held) {
			digest.update(canonical, from, span[0] - from);
			digest.update(ZERO_LONG);
			from = span[1];
		}
		digest.update(canonical, from, canonical.length - from);
		return digest.digest();
	}

	public static String hex(byte[] digest) {
		if (digest.length != 32) {
			throw new IllegalArgumentException("digest must be 32 bytes");
		}
		return HEX.formatHex(digest);
	}

	/**
	 * Where the values a comparison holds at zero sit, as {@code {start, end}} spans in encoding order, or an empty
	 * list when the canonical holds none.
	 *
	 * <p>It walks the encoding instead of decoding it: the walk allocates nothing beyond the buffer view and one span
	 * per held field, and it reads only the members on the way to {@code extra}, so it costs a fraction of the hash it
	 * feeds. A canonical that does not walk cleanly answers no spans, which hashes it as it stands - a comparison that
	 * cannot leave those fields out then differs and the server sends the chunk, which is the safe direction.
	 */
	private static List<int[]> heldSpans(byte[] canonical) {
		if (!hasRootRoom(canonical) || canonical[0] != TAG_COMPOUND) return List.of();
		var buffer = ByteBuffer.wrap(canonical);
		buffer.position(1);
		try {
			int members = buffer.getInt();
			for (int member = 0; member < members; member++) {
				int keyStart = skipKey(buffer);
				int tag = buffer.get() & 0xFF;
				if (tag == TAG_COMPOUND && isKey(canonical, keyStart, COUNTER_PARENT)) {
					return spansIn(canonical, buffer);
				}
				skipValue(buffer, tag);
			}
		} catch (BufferUnderflowException | IllegalArgumentException malformed) {
			return List.of();
		}
		return List.of();
	}

	/** The spans of the held members inside the compound whose member count is next in the buffer. */
	private static List<int[]> spansIn(byte[] canonical, ByteBuffer buffer) {
		int members = buffer.getInt();
		List<int[]> spans = new ArrayList<>(HELD_AT_ZERO.size());
		for (int member = 0; member < members; member++) {
			int keyStart = skipKey(buffer);
			int tag = buffer.get() & 0xFF;
			if (tag != TAG_LONG) {
				skipValue(buffer, tag);
				continue;
			}
			int start = buffer.position();
			buffer.position(start + Long.BYTES);
			for (String name : HELD_AT_ZERO) {
				if (isKey(canonical, keyStart, name)) {
					spans.add(new int[] {start, start + Long.BYTES});
					break;
				}
			}
		}
		return spans;
	}

	/** Reads one member's key length and key, leaving the buffer on that member's tag. Returns where the key started. */
	private static int skipKey(ByteBuffer buffer) {
		int length = buffer.getInt();
		if (!fits(length, buffer)) throw new IllegalArgumentException("invalid key length");
		int start = buffer.position();
		buffer.position(start + length);
		return start;
	}

	/** Whether the key at that position is exactly {@code key}, in the UTF-8 bytes the encoding carries. */
	private static boolean isKey(byte[] canonical, int start, String key) {
		byte[] wanted = key.getBytes(StandardCharsets.UTF_8);
		for (int index = 0; index < wanted.length; index++) {
			if (canonical[start + index] != wanted[index]) return false;
		}
		return true;
	}

	/**
	 * Whether the buffer can hold a compound tag and its member count. Fewer than five bytes cannot, and a five-byte
	 * root can only be a compound with no members, which answers no held spans either way.
	 */
	private static boolean hasRootRoom(byte[] canonical) {
		return canonical.length >= 5;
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
				if (elements < 0 || pastEnd(elements, buffer)) throw new IllegalArgumentException("list");
				for (int element = 0; element < elements; element++) {
					skipValue(buffer, buffer.get() & 0xFF);
				}
			}
			case TAG_COMPOUND -> {
				int members = buffer.getInt();
				if (!fits(members, buffer)) throw new IllegalArgumentException("compound");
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

	/**
	 * Whether a count read from the buffer can fit in what is left of it: a non-negative count no longer than the
	 * bytes remaining. A count that exactly equals the bytes left is accepted, which is why only the counts that cannot
	 * end a value come here: a member count and a key length both have their tag and that tag's value behind them, so
	 * equality there is a malformed value whose next read underflows and the walk answers the same map either way. A
	 * string, a list or an array can end the value, so those guards stay in the walk where the boundary is a real case.
	 */
	private static boolean fits(long count, ByteBuffer buffer) {
		return count >= 0 && count <= buffer.remaining();
	}

	/**
	 * Whether a count runs past the bytes left in the buffer. Equality cannot be reached on a list this walk can step
	 * over: it reads a tag byte for every element and then that tag's value, so each element costs at least two bytes
	 * and a count equal to the bytes left is always a truncated list whose next read underflows, which the walk's own
	 * catch answers with the same map an early throw does.
	 */
	private static boolean pastEnd(int count, ByteBuffer buffer) {
		return count > buffer.remaining();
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
