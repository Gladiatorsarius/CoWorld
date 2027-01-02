package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Objects;

/**
 * What a client already holds of a world manifest, as the entry indexes whose bytes on disk are unchanged.
 *
 * <p>This is the reuse a relaunch relies on: a world file is only claimed as held when it is a regular file at the
 * place the manifest puts it, of the recorded length, whose SHA-256 is the recorded hash. A file that is missing, is
 * a link, changed length or changed content is not held, so it is asked for again instead of being reused. Nothing
 * here writes, deletes or repairs anything.
 *
 * <p>The answer is ascending by construction, because the manifest is walked in order, and it is what a client sends
 * back as its have-list. Reading the files is the caller's to schedule off the tick path.
 */
public final class WorldHaveList {
	private static final int BUFFER_BYTES = 64 * 1024;

	private WorldHaveList() {
	}

	/**
	 * The entry indexes of {@code manifest} that {@code levelDirectory} already holds unchanged.
	 *
	 * @return ascending entry indexes; empty when the directory holds nothing of the manifest
	 */
	public static int[] compute(WorldManifest manifest, Path levelDirectory) {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(levelDirectory, "level directory");
		int[] held = new int[manifest.entryCount()];
		int count = 0;
		for (int index = 0; index < manifest.entryCount(); index++) {
			if (holds(manifest.entries().get(index), levelDirectory)) {
				held[count++] = index;
			}
		}
		return Arrays.copyOf(held, count);
	}

	/** Whether one entry's bytes are on disk unchanged, at the place the manifest puts it. */
	public static boolean holds(WorldManifestEntry entry, Path levelDirectory) {
		Objects.requireNonNull(entry, "entry");
		boolean held = false;
		try {
			Path destination = WorldBootstrapInstall.destination(levelDirectory, entry);
			held = Files.isRegularFile(destination, LinkOption.NOFOLLOW_LINKS)
				&& Files.size(destination) == entry.storedLength()
				&& Arrays.equals(sha256(destination), entry.sha256());
		} catch (SyncFailure | IOException unreadable) {
			// An entry that would escape its directory, or a file this client cannot read, is one it does not hold.
			held = false;
		}
		return held;
	}

	private static byte[] sha256(Path file) throws IOException {
		MessageDigest digest;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException("SHA-256 is required", impossible);
		}
		byte[] buffer = new byte[BUFFER_BYTES];
		try (InputStream in = Files.newInputStream(file)) {
			int read;
			while (moreBytes(read = in.read(buffer))) {
				digest.update(buffer, 0, read);
			}
		}
		return digest.digest();
	}

	/**
	 * Whether a read returned bytes to hash. The buffer is fixed-size and nonzero, so a file stream answers -1 at the
	 * end or a positive count: a zero read, which would distinguish this from a non-strict form, cannot occur here.
	 */
	private static boolean moreBytes(int read) {
		return read > 0;
	}
}
