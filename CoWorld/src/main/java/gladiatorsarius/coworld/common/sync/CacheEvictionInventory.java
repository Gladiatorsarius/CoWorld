package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.attribute.BasicFileAttributeView;
import java.util.ArrayList;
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
		try (var directory = openRoot(root)) {
			return read(directory);
		}
	}

	/** The caller owns the returned handle; all path components are opened without following links. */
	static SecureDirectoryStream<Path> openRoot(Path root) throws IOException {
		if (!root.isAbsolute()) throw new IllegalArgumentException("cache root must be absolute");
		Path normalized = root.normalize();
		var opened = Files.newDirectoryStream(normalized.getRoot());
		if (!(opened instanceof SecureDirectoryStream<Path> directory)) {
			try (opened) {
				throw new IOException("cache inventory requires secure directory streams");
			}
		}
		try {
			for (Path component : normalized) {
				// Transfer ownership to the child before closing the parent.
				var child = directory.newDirectoryStream(component, LinkOption.NOFOLLOW_LINKS);
				try (var parent = directory) {
					directory = child;
				}
			}
			return directory;
		} catch (IOException | RuntimeException | Error failure) {
			try (var last = directory) {
				throw failure;
			}
		}
	}

	/** Consume the directory iterator but leave the caller's root handle open. */
	static List<SyncIdentity> read(SecureDirectoryStream<Path> directory) throws IOException {
		var inventory = new ArrayList<SyncIdentity>();
		try {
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
		} catch (DirectoryIteratorException exception) {
			throw exception.getCause();
		}
		return List.copyOf(inventory);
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
