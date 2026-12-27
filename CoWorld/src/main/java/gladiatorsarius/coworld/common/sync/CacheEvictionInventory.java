package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.attribute.BasicFileAttributeView;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/** Read-only inventory of whole cache directories, not a reservation or permission to delete. */
final class CacheEvictionInventory {
	private CacheEvictionInventory() {
	}

	/**
	 * Returns the identities to supply to {@link CacheEvictionOrder}, in no specified order.
	 * An unavailable root, unsafe traversal provider, or read failure yields no inventory.
	 * The scan is not a snapshot; any future deleter must revalidate against current state.
	 */
	static List<SyncIdentity> read(Path root) throws IOException {
		if (!root.isAbsolute()) throw new IllegalArgumentException("cache root must be absolute");
		Path normalized = root.normalize();
		var inventory = new ArrayList<SyncIdentity>();
		try (var opened = Files.newDirectoryStream(normalized.getRoot())) {
			if (!(opened instanceof SecureDirectoryStream<Path> secureRoot)) {
				throw new IOException("cache inventory requires secure directory streams");
			}
			readRoot(secureRoot, normalized.iterator(), inventory);
		} catch (DirectoryIteratorException exception) {
			throw exception.getCause();
		}
		return List.copyOf(inventory);
	}

	private static void readRoot(SecureDirectoryStream<Path> directory, Iterator<Path> components,
			List<SyncIdentity> inventory) throws IOException {
		if (components.hasNext()) {
			// Open each component relative to its parent, so even a concurrent symlink replacement
			// cannot redirect lookup. Never reopen a checked directory by its absolute path.
			try (var child = directory.newDirectoryStream(components.next(), LinkOption.NOFOLLOW_LINKS)) {
				readRoot(child, components, inventory);
			}
			return;
		}
		for (Path entry : directory) {
			Path name = entry.getFileName();
			UUID serverId = canonicalId(name);
			if (serverId == null || !isDirectory(directory, name)) continue;
			try (var server = directory.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS)) {
				for (Path worldEntry : server) {
					Path worldName = worldEntry.getFileName();
					UUID worldId = canonicalId(worldName);
					if (worldId != null && isDirectory(server, worldName)) {
						inventory.add(new SyncIdentity(serverId, worldId));
					}
				}
			}
		}
	}

	private static boolean isDirectory(SecureDirectoryStream<Path> parent, Path name) throws IOException {
		var attributes = parent.getFileAttributeView(name, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
		if (attributes == null) throw new IOException("cache directory attributes are unsupported");
		return attributes.readAttributes().isDirectory();
	}

	private static UUID canonicalId(Path name) {
		String text = name.toString();
		if (text.length() != 36) return null;
		try {
			UUID id = UUID.fromString(text);
			return id.version() == 4 && id.toString().equals(text) ? id : null;
		} catch (IllegalArgumentException exception) {
			return null;
		}
	}
}
