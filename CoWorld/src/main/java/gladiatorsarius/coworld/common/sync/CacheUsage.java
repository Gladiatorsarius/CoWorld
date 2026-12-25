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

	public static long committedBytes(Path cacheRoot) throws IOException {
		Path revisions = cacheRoot.resolve(CachePublisher.REVISIONS);
		if (!Files.isDirectory(revisions, LinkOption.NOFOLLOW_LINKS)) {
			return 0;
		}
		long[] total = {0};
		Files.walkFileTree(revisions, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
				if (attributes.isRegularFile()) {
					total[0] += attributes.size();
				}
				return FileVisitResult.CONTINUE;
			}
		});
		return total[0];
	}
}
