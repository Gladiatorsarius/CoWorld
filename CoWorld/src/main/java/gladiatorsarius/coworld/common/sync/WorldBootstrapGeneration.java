package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.List;
import java.util.Objects;

/**
 * A save generation computed from the selected files themselves, so a capture can tell whether the save moved under it.
 *
 * <p>{@link WorldBootstrapStaging} asks for a completed save generation before and after it copies, and refuses a copy
 * whose generation changed. Nothing on this Minecraft version exposes that boundary, so it is computed here from what
 * the capture actually reads: for every selected entry, its normalized path, its length and its last write time, folded
 * into one SHA-256 value. A file that is written, truncated or replaced during the copy changes the value and the
 * capture is refused, which is the property the staging needs.
 *
 * <p>What it cannot see: a write that leaves both length and write time unchanged, or one that lands and completes
 * between two walks without moving either. A caller that needs more than that must quiesce the save, and this class
 * does not do it.
 *
 * <p>A missing or unreadable entry is an error, not a generation: an incomplete walk cannot describe a boundary.
 */
public final class WorldBootstrapGeneration implements WorldBootstrapStaging.SaveGeneration {
	private final WorldRoots roots;

	public WorldBootstrapGeneration(WorldRoots roots) {
		this.roots = Objects.requireNonNull(roots, "roots");
	}

	/** The generation of these roots as they are now. */
	@Override
	public long completed() throws IOException {
		MessageDigest digest = ManifestBuilder.digest();
		for (WorldRoot root : roots.roots()) {
			Path base = root.base();
			if (!Files.isDirectory(base, LinkOption.NOFOLLOW_LINKS)) {
				field(digest, ("absent:" + root.rootKind()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
				continue;
			}
			field(digest, ("present:" + root.rootKind()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
			List<String> selected = root.selectedEntries();
			if (selected.isEmpty()) {
				walk(base, base, digest);
			} else {
				for (String entry : selected) {
					Path start = base.resolve(entry);
					if (Files.isDirectory(start, LinkOption.NOFOLLOW_LINKS)) {
						walk(start, base, digest);
					} else {
						record(start, base, digest);
					}
				}
			}
		}
		byte[] hash = digest.digest();
		long generation = 0;
		for (int index = 0; index < Long.BYTES; index++) {
			generation = (generation << 8) | (hash[index] & 0xffL);
		}
		// The staging reads a negative generation as "a save is in progress", and half of all digests are negative
		// as a signed long, so the value is kept in the non-negative half.
		return generation & Long.MAX_VALUE;
	}

	private static void walk(Path start, Path base, MessageDigest digest) throws IOException {
		Files.walkFileTree(start, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
				if (attributes.isRegularFile()) record(file, base, digest);
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFileFailed(Path file, IOException failure) throws IOException {
				throw failure;
			}
		});
	}

	private static void record(Path file, Path base, MessageDigest digest) throws IOException {
		if (Files.isSymbolicLink(file) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("world bootstrap entry is not a plain file: " + file);
		}
		BasicFileAttributes attributes =
			Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
		String relative = base.relativize(file).toString().replace('\\', '/');
		// Each field carries its own length, so no two different entries can fold to the same bytes.
		field(digest, relative.getBytes(java.nio.charset.StandardCharsets.UTF_8));
		field(digest, Long.toString(attributes.size()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
		field(digest, Long.toString(attributes.lastModifiedTime().toMillis())
			.getBytes(java.nio.charset.StandardCharsets.UTF_8));
	}

	/** One length-prefixed field, so the fold is unambiguous. */
	private static void field(MessageDigest digest, byte[] value) {
		digest.update(java.nio.ByteBuffer.allocate(Integer.BYTES).putInt(value.length).array());
		digest.update(value);
	}
}
