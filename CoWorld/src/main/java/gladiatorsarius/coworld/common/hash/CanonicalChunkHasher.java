package gladiatorsarius.coworld.common.hash;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 of a format-1 canonical value, per rejoin.md. */
public final class CanonicalChunkHasher {
	private static final HexFormat HEX = HexFormat.of();

	private CanonicalChunkHasher() {
	}

	public static byte[] hash(byte[] canonical) {
		return digest().digest(canonical);
	}

	public static String hex(byte[] digest) {
		if (digest.length != 32) {
			throw new IllegalArgumentException("digest must be 32 bytes");
		}
		return HEX.formatHex(digest);
	}

	private static MessageDigest digest() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 unavailable", e);
		}
	}
}
