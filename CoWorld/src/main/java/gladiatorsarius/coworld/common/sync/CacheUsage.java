package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;

/** Counts the bytes already stored in cache revisions and shared use-index files. */
public final class CacheUsage {
	private CacheUsage() {
	}

	/**
	 * Sums published revisions, abandoned staging, and both exact shared use-index paths.
	 * Interrupted writes still occupy disk. Revision and staging stores count only at cache depths.
	 */
	public static long committedBytes(Path cacheRoot) throws IOException {
		Path root = cacheRoot.toAbsolutePath().normalize();
		if (!cacheDirectoryExists(root)) {
			return 0;
		}
		long[] total = {0};
		addBytes(total, useIndexBytes(root.resolve(CacheUseIndex.FILE)));
		addBytes(total, useIndexBytes(root.resolve(CacheUseIndex.PENDING)));
		Files.walkFileTree(root, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes) throws IOException {
				if (isCacheStore(root, dir)) {
					countTree(dir, total);
					return FileVisitResult.SKIP_SUBTREE;
				}
				if (isWorldDirectory(root, dir)) {
					countRecord(dir, total);
				}
				return FileVisitResult.CONTINUE;
			}
		});
		return total[0];
	}

	private static boolean cacheDirectoryExists(Path root) throws IOException {
		Path current = root.getRoot();
		for (Path component : root) {
			current = current.resolve(component);
			try {
				if (!Files.readAttributes(current, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).isDirectory()) {
					throw new IOException("cache root component is not a directory: " + current);
				}
			} catch (NoSuchFileException missing) {
				return false;
			}
		}
		return true;
	}

	private static long useIndexBytes(Path path) throws IOException {
		try {
			BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
			if (!attributes.isRegularFile()) {
				throw new IOException("cache use index path is not a regular file: " + path);
			}
			return attributes.size();
		} catch (NoSuchFileException missing) {
			return 0;
		}
	}

	private static void addBytes(long[] total, long bytes) throws IOException {
		try {
			total[0] = Math.addExact(total[0], bytes);
		} catch (ArithmeticException overflow) {
			throw new IOException("cache usage exceeds the supported byte count", overflow);
		}
	}

	/**
	 * Usable bytes on the filesystem that holds the cache, so an admission can be refused before a
	 * revision that cannot fit starts writing. A missing cache root is created first, because the
	 * check has to look at the filesystem the writes will land on.
	 */
	public static long usableBytes(Path cacheRoot) throws IOException {
		if (cacheRoot == null || !cacheRoot.isAbsolute()) {
			throw new IllegalArgumentException("cache root must be absolute");
		}
		Files.createDirectories(cacheRoot);
		return Files.getFileStore(cacheRoot).getUsableSpace();
	}

	/** A world directory is two levels down; its compatibility record is charged to the ledger. */
	private static boolean isWorldDirectory(Path cacheRoot, Path dir) {
		return cacheRoot.relativize(dir).getNameCount() == 2;
	}

	/** The compatibility record and any interrupted publication of it still occupy disk. */
	private static void countRecord(Path world, long[] total) throws IOException {
		addBytes(total, useIndexBytes(world.resolve(CachePublisher.RECORD)));
		addBytes(total, useIndexBytes(world.resolve(CachePublisher.RECORD_PENDING)));
	}

	/**
	 * A store counts only where the cache layout puts it: directly under the cache root, or under one
	 * server UUID and world UUID pair. Staging counts because abandoned bytes still occupy disk.
	 */
	private static boolean isCacheStore(Path cacheRoot, Path dir) {
		String name = dir.getFileName().toString();
		if (!name.equals(CachePublisher.REVISIONS) && !name.equals(CachePublisher.STAGING)) {
			return false;
		}
		int depth = cacheRoot.relativize(dir).getNameCount();
		return depth == 1 || depth == 3;
	}

	private static void countTree(Path revisions, long[] total) throws IOException {
		Files.walkFileTree(revisions, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
				if (attributes.isRegularFile()) {
					addBytes(total, attributes.size());
				}
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
