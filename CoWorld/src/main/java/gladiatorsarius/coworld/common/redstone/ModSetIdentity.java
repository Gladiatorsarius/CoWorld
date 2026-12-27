package gladiatorsarius.coworld.common.redstone;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.ExecutionSnapshot;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * The dependency-rule registry's mod-set identity: a SHA-256 over the execution manifest's
 * {@code mods} entries in the manifest's own order, as root kind, normalized relative path, stored
 * byte length and content SHA-256 of each entry.
 *
 * <p>The manifest is the artifact the child actually runs and {@code ManifestBuilder} already hashes
 * every selected file, so this reuses the one hashing path instead of a second description of the same
 * mod set. It never reads a JAR name, a folder listing, a loader mod list or a config file. {@code config}
 * is deliberately outside it: a config, runtime or mods revision already invalidates the
 * execution-environment match and hands back affected ownership, so folding it in would refuse every
 * boundary on a cosmetic config edit.
 *
 * <p>The {@code mods} entries must be in canonical manifest order and free of duplicates; a manifest
 * that is not is refused rather than silently sorted, because sorting would hide a builder bug behind a
 * comparable identity. A manifest with no {@code mods} entries has one well-defined identity. The
 * encoding is a compatibility format: changing it requires a new salt, which is a compatibility break.
 */
public final class ModSetIdentity {
	public static final int DIGEST_BYTES = 32;
	public static final int HEX_CHARS = 2 * DIGEST_BYTES;
	private static final byte[] SALT = "coworld-redstone-modset-1".getBytes(StandardCharsets.UTF_8);

	private ModSetIdentity() {
	}

	/** The identity of the manifest the server built or the client received and stored. */
	public static String of(ExecutionSnapshot snapshot) {
		Objects.requireNonNull(snapshot);
		return of(snapshot.manifest());
	}

	public static String of(List<ManifestEntry> manifest) {
		Objects.requireNonNull(manifest);
		var bytes = new ByteArrayOutputStream(manifest.size() * 72);
		try (var out = new DataOutputStream(bytes)) {
			byte[] previous = null;
			for (ManifestEntry entry : manifest) {
				Objects.requireNonNull(entry);
				if (entry.rootKind() != ExecutionRoot.MODS) continue;
				byte[] path = entry.path().getBytes(StandardCharsets.UTF_8);
				if (previous != null && Arrays.compareUnsigned(previous, path) >= 0) {
					throw new IllegalArgumentException("mods entries are not in canonical manifest order");
				}
				previous = path;
				out.writeByte(entry.rootKind());
				out.writeInt(path.length);
				out.write(path);
				out.writeLong(entry.storedLength());
				out.write(entry.sha256());
			}
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
		MessageDigest digest = sha256();
		digest.update(SALT);
		digest.update(bytes.toByteArray());
		return HexFormat.of().formatHex(digest.digest());
	}

	private static MessageDigest sha256() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
	}
}
