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
	 * Sums every published revision under the given root, at any depth, so a top-level cache folder
	 * and one server/world cache both work. Staging and temporary files never count.
	 */
	public static long committedBytes(Path cacheRoot) throws IOException {
		if (!Files.isDirectory(cacheRoot, LinkOption.NOFOLLOW_LINKS)) {
			return 0;
		}
		long[] total = {0};
		Files.walkFileTree(cacheRoot, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes) throws IOException {
				if (!dir.equals(cacheRoot) && dir.getFileName().toString().equals(CachePublisher.REVISIONS)) {
					countTree(dir, total);
					return FileVisitResult.SKIP_SUBTREE;
				}
				return FileVisitResult.CONTINUE;
			}
		});
		return total[0];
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
