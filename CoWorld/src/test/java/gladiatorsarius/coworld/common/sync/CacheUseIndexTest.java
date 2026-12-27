package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CacheUseIndexTest {
	static final SyncIdentity FIRST = identity("00000000-0000-4000-8000-000000000001");
	static final SyncIdentity SECOND = identity("00000000-0000-4000-8000-000000000002");

	@TempDir Path root;

	@Test
	void recordsIncreasingUsesAcrossWorldsAndReopen() throws IOException {
		var index = new CacheUseIndex(root);
		index.initialize();
		index.recordUse(FIRST);
		index.recordUse(SECOND);

		var reopened = new CacheUseIndex(root);
		long counter = reopened.recordUse(FIRST);

		assertEquals(3, counter);
		assertEquals(3L, reopened.readUses().get(FIRST).longValue());
		assertEquals(2L, reopened.readUses().get(SECOND).longValue());
	}

	@Test
	void explicitInitializationDoesNotResetExistingUses() throws IOException {
		var index = new CacheUseIndex(root);
		index.initialize();
		index.recordUse(FIRST);

		assertThrows(IOException.class, () -> new CacheUseIndex(root).initialize());
		assertEquals(1L, index.readUses().get(FIRST).longValue());
	}

	@Test
	void refusesToRecordUseAfterIndexIsLost() throws IOException {
		var index = new CacheUseIndex(root);
		index.initialize();
		index.recordUse(FIRST);
		Files.delete(root.resolve(CacheUseIndex.FILE));

		assertThrows(IOException.class, () -> index.recordUse(SECOND));
	}

	@Test
	void rejectsTruncatedIndexAfterAnOtherwiseValidHeader() throws IOException {
		var index = new CacheUseIndex(root);
		index.initialize();
		byte[] empty = Files.readAllBytes(root.resolve(CacheUseIndex.FILE));
		index.recordUse(FIRST);
		Path file = root.resolve(CacheUseIndex.FILE);
		byte[] withUse = Files.readAllBytes(file);
		Files.write(file, Arrays.copyOf(withUse, empty.length));

		assertThrows(IOException.class, index::readUses);
	}

	@Test
	void unfinishedFirstPublicationIsNotAnEmptyIndex() throws IOException {
		var index = new CacheUseIndex(root);
		Files.writeString(root.resolve(CacheUseIndex.PENDING), "unfinished first publication");

		assertThrows(IOException.class, index::initialize);
		assertThrows(IOException.class, index::readUses);
		assertThrows(IOException.class, () -> new CacheUseIndex(root).recordUse(FIRST));
	}

	@Test
	void unresolvedPublicationBlocksReadsAndWritesAfterReopen() throws IOException {
		var index = new CacheUseIndex(root);
		index.initialize();
		index.recordUse(FIRST);
		Files.writeString(root.resolve(CacheUseIndex.PENDING), "unfinished");

		var reopened = new CacheUseIndex(root);

		assertThrows(IOException.class, () -> reopened.recordUse(SECOND));
		assertThrows(IOException.class, reopened::readUses);
	}

	private static SyncIdentity identity(String world) {
		return new SyncIdentity(UUID.fromString("00000000-0000-4000-8000-000000000000"),
			UUID.fromString(world));
	}
}
