package gladiatorsarius.coworld.server.sync;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;

import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.WorldManifestEntry;
import gladiatorsarius.coworld.common.sync.WorldRoot;
import gladiatorsarius.coworld.common.sync.WorldRoots;

/**
 * Where a world manifest entry's bytes are on the server: its root's base directory plus the entry's relative path.
 *
 * <p>The manifest records a root kind and a path relative to that root, so the file is resolved the same way the
 * capture walked it, with the same two refusals: a path that would leave its root is rejected, and so is a link, which
 * the capture never records and which must not be followed now. A missing file is an ordinary read failure for the
 * caller, because a save can move under a transfer and the client's hash check is what catches it.
 */
public final class WorldPartSource {
	private WorldPartSource() {
	}

	/** The file one entry's bytes are in. */
	public static Path file(WorldRoots roots, WorldManifestEntry entry) throws SyncFailure {
		Objects.requireNonNull(roots, "roots");
		Objects.requireNonNull(entry, "entry");
		WorldRoot root;
		try {
			root = roots.root(entry.rootKind());
		} catch (IllegalArgumentException absent) {
			throw SyncFailure.unsupported("no selected root for entry " + entry.path());
		}
		Path base = root.base().toAbsolutePath().normalize();
		Path resolved = base;
		for (String segment : entry.path().split("/")) {
			resolved = resolved.resolve(segment);
		}
		Path file = resolved.normalize();
		if (!file.startsWith(base)) {
			throw SyncFailure.unsupported("world entry escapes its root: " + entry.path());
		}
		if (Files.isSymbolicLink(file)) {
			throw SyncFailure.unsupported("world entry is a link: " + entry.path());
		}
		return file;
	}

	/** A source the part sender can read from, over this server's selected world roots. */
	public static WorldPartSender.Source of(WorldRoots roots) {
		Objects.requireNonNull(roots, "roots");
		return entry -> {
			try {
				return open(file(roots, entry));
			} catch (SyncFailure refused) {
				// A refused entry stops the send the same way an unreadable one does, rather than skipping it.
				throw new IOException(refused.getMessage(), refused);
			}
		};
	}

	private static InputStream open(Path file) throws IOException {
		return Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS);
	}
}
