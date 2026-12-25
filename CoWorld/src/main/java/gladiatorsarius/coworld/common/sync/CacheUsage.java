package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;

/** Counts the bytes already stored in published cache revisions, so a ledger can include them. */
public final class CacheUsage {
	private CacheUsage() {
	}

	/**
	 * Sums every cache store under the given root: published revisions and abandoned staging, because
	 * bytes left behind by an interrupted revision still occupy disk. Only the two real cache depths
	 * count, so an unrelated directory that happens to be named revisions is ignored.
	 */
	public static long committedBytes(Path cacheRoot) throws IOException {
		if (!Files.isDirectory(cacheRoot, LinkOption.NOFOLLOW_LINKS)) {
			return 0;
		}
		long[] total = {0};
		Files.walkFileTree(cacheRoot, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes) throws IOException {
				if (isCacheStore(cacheRoot, dir)) {
					countTree(dir, total);
					return FileVisitResult.SKIP_SUBTREE;
				}
				return FileVisitResult.CONTINUE;
			}
		});
		return total[0];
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
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
				if (attributes.isRegularFile()) {
					total[0] += attributes.size();
				}
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
