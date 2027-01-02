package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.ByteBuffer;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CacheUseIndexTest {
	static final SyncIdentity FIRST = identity("00000000-0000-4000-8000-000000000001");
	static final SyncIdentity SECOND = identity("00000000-0000-4000-8000-000000000002");

	@TempDir Path root;
	private final SyncAllowance allowance = new SyncAllowance(512);

	@Test
	void recordsIncreasingUsesAcrossWorldsAndReopen() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		index.recordUse(FIRST, allowance);
		index.recordUse(SECOND, allowance);

		var reopened = new CacheUseIndex(root);
		long counter = reopened.recordUse(FIRST, allowance);

		assertEquals(3, counter);
		assertEquals(3L, reopened.readUses().get(FIRST).longValue());
		assertEquals(2L, reopened.readUses().get(SECOND).longValue());
	}

	@Test
	void explicitInitializationDoesNotResetExistingUses() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		index.recordUse(FIRST, allowance);

		assertThrows(IOException.class, () -> new CacheUseIndex(root).initialize(allowance));
		assertEquals(1L, index.readUses().get(FIRST).longValue());
	}

	@Test
	void refusesToRecordUseAfterIndexIsLost() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		index.recordUse(FIRST, allowance);
		Files.delete(root.resolve(CacheUseIndex.FILE));

		assertThrows(IOException.class, () -> index.recordUse(SECOND, allowance));
	}

	@Test
	void rejectsTruncatedIndexAfterAnOtherwiseValidHeader() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		byte[] empty = Files.readAllBytes(root.resolve(CacheUseIndex.FILE));
		index.recordUse(FIRST, allowance);
		Path file = root.resolve(CacheUseIndex.FILE);
		byte[] withUse = Files.readAllBytes(file);
		Files.write(file, Arrays.copyOf(withUse, empty.length));

		assertThrows(IOException.class, index::readUses);
	}

	@Test
	void unfinishedFirstPublicationIsNotAnEmptyIndex() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		Files.writeString(root.resolve(CacheUseIndex.PENDING), "unfinished first publication");

		assertThrows(IOException.class, () -> index.initialize(allowance));
		assertThrows(IOException.class, index::readUses);
		assertThrows(IOException.class, () -> new CacheUseIndex(root).recordUse(FIRST, allowance));
	}

	@Test
	void unresolvedPublicationBlocksReadsAndWritesAfterReopen() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		index.recordUse(FIRST, allowance);
		Files.writeString(root.resolve(CacheUseIndex.PENDING), "unfinished");

		var reopened = new CacheUseIndex(root);

		assertThrows(IOException.class, () -> reopened.recordUse(SECOND, allowance));
		assertThrows(IOException.class, reopened::readUses);
	}

	@Test
	void rejectsInitialIndexWhenWholeHeaderDoesNotFit() throws IOException {
		var index = new CacheUseIndex(root);
		var small = new SyncAllowance(15);

		assertThrows(SyncFailure.class, () -> index.initialize(small));

		assertEquals(0, small.used());
		assertEquals(0, CacheUsage.committedBytes(root));
		assertFalse(Files.exists(root.resolve(CacheUseIndex.PENDING)));
	}

	@Test
	void countsOldIndexAndFullReplacementTogether() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		var small = new SyncAllowance(71);
		index.initialize(small);

		assertThrows(SyncFailure.class, () -> index.recordUse(FIRST, small));

		assertEquals(16, small.committed());
		assertEquals(0, small.reserved());
		assertEquals(0, index.readUses().size());
		assertFalse(Files.exists(root.resolve(CacheUseIndex.PENDING)));
	}

	@Test
	void confirmedReplacementCreditsOldBytesWithoutChangingOtherReservations() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		var exact = new SyncAllowance(91, 12);
		exact.reserve(7);
		index.initialize(exact);

		index.recordUse(FIRST, exact);

		assertEquals(56, CacheUsage.committedBytes(root));
		assertEquals(68, exact.committed());
		assertEquals(7, exact.reserved());
		assertEquals(16, exact.remaining());
	}

	@Test
	void rejectsReplacementWhenOldLengthIsNotCommitted() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		var unseeded = new SyncAllowance(512);

		assertThrows(IllegalArgumentException.class, () -> index.recordUse(FIRST, unseeded));

		assertEquals(0, unseeded.used());
		assertEquals(0, index.readUses().size());
		assertFalse(Files.exists(root.resolve(CacheUseIndex.PENDING)));
	}

	@Test
	void rechecksUsableSpaceForFullPendingLengthBeforeOpeningIt() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		var scarce = new CacheUseIndex(root, path -> {
			assertEquals(56, allowance.reserved());
			return 55;
		}, Files::move);

		assertThrows(SyncFailure.class, () -> scarce.recordUse(FIRST, allowance));

		assertEquals(16, allowance.committed());
		assertEquals(0, allowance.reserved());
		assertEquals(0, scarce.readUses().size());
		assertFalse(Files.exists(root.resolve(CacheUseIndex.PENDING)));
	}

	@Test
	void failedSpaceCheckReleasesReservationWithoutCreatingPendingFile() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		var inaccessible = new CacheUseIndex(root, path -> {
			throw new IOException("space probe failed");
		}, Files::move);

		assertThrows(IOException.class, () -> inaccessible.recordUse(FIRST, allowance));

		assertEquals(16, allowance.committed());
		assertEquals(0, allowance.reserved());
		assertEquals(0, inaccessible.readUses().size());
		assertFalse(Files.exists(root.resolve(CacheUseIndex.PENDING)));
	}

	@Test
	void failedMoveLeavesBothFilesAndTheirFullCharge() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		Path file = root.resolve(CacheUseIndex.FILE);
		byte[] old = Files.readAllBytes(file);
		var blocked = new CacheUseIndex(root, path -> Long.MAX_VALUE, (source, target, options) -> {
			assertEquals(56, allowance.reserved());
			assertEquals(16, allowance.committed());
			throw new IOException("move failed");
		});

		assertThrows(IOException.class, () -> blocked.recordUse(FIRST, allowance));

		assertArrayEquals(old, Files.readAllBytes(file));
		assertEquals(56, Files.size(root.resolve(CacheUseIndex.PENDING)));
		assertEquals(16, allowance.committed());
		assertEquals(56, allowance.reserved());
		assertThrows(IOException.class, blocked::readUses);
		assertThrows(IOException.class, new CacheUseIndex(root)::readUses);
	}

	@Test
	void unconfirmedMoveKeepsFullChargeEvenWhenPendingIsGone() throws IOException, SyncFailure {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		var uncertain = new CacheUseIndex(root, path -> Long.MAX_VALUE, (source, target, options) -> {
			Files.move(source, target, options);
			throw new IOException("move completion unknown");
		});

		assertThrows(IOException.class, () -> uncertain.recordUse(FIRST, allowance));

		assertFalse(Files.exists(root.resolve(CacheUseIndex.PENDING)));
		assertEquals(56, Files.size(root.resolve(CacheUseIndex.FILE)));
		assertEquals(16, allowance.committed());
		assertEquals(56, allowance.reserved());
		assertThrows(IOException.class, uncertain::readUses);
	}

	@Test
	void initializeRefusesAMissingRoot() {
		var index = new CacheUseIndex(root.resolve("gone"));

		var failure = assertThrows(IOException.class, () -> index.initialize(allowance));

		assertEquals("cache root component is missing or not a directory", failure.getMessage());
	}

	@Test
	void initializeRefusesALeftoverPublication() throws Exception {
		Files.createDirectories(root);
		Files.writeString(root.resolve(CacheUseIndex.PENDING), "half written");
		var index = new CacheUseIndex(root);

		var failure = assertThrows(IOException.class, () -> index.initialize(allowance));

		assertEquals("cache use index has an unresolved publication", failure.getMessage());
	}

	@Test
	void recordingAUseRefusesAMissingRoot() {
		var index = new CacheUseIndex(root.resolve("gone"));

		var failure = assertThrows(IOException.class, () -> index.recordUse(FIRST, allowance));

		assertEquals("cache root component is missing or not a directory", failure.getMessage());
	}

	@Test
	void aFilesystemWithExactlyEnoughSpaceAcceptsTheFirstPublication() throws Exception {
		var index = new CacheUseIndex(root, path -> 16, Files::move);

		index.initialize(allowance);

		assertTrue(Files.isRegularFile(root.resolve(CacheUseIndex.FILE)));
		assertEquals(16, allowance.committed());
	}

	@Test
	void theFirstPublicationMovesAndAReplacementReplaces() throws Exception {
		var recorded = new ArrayList<List<StandardCopyOption>>();
		var index = new CacheUseIndex(root, path -> Long.MAX_VALUE, (source, target, options) -> {
			recorded.add(List.of(options));
			Files.move(source, target, options);
		});

		index.initialize(allowance);
		index.recordUse(FIRST, allowance);

		assertEquals(List.of(StandardCopyOption.ATOMIC_MOVE), recorded.getFirst(),
			"a first publication creates the file and replaces nothing");
		assertEquals(List.of(StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING),
			recorded.get(1), "a later publication replaces the file it already has");
	}

	@Test
	void aZeroUseIsNotAValidRecord() throws Exception {
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		index.recordUse(FIRST, allowance);
		index.recordUse(SECOND, allowance);
		Path file = root.resolve(CacheUseIndex.FILE);
		byte[] bytes = Files.readAllBytes(file);
		for (int entry = 0; entry < 2; entry++) {
			int offset = 16 + entry * 40 + 32;
			if (ByteBuffer.wrap(bytes, offset, 8).getLong() == 1L) {
				Arrays.fill(bytes, offset, offset + 8, (byte) 0);
			}
		}
		Files.write(file, bytes);

		assertThrows(IOException.class, () -> index.readUses(),
			"a use of zero is not a record, even when the largest use still matches the counter");
	}

	private static SyncIdentity identity(String world) {
		return new SyncIdentity(UUID.fromString("00000000-0000-4000-8000-000000000000"),
			UUID.fromString(world));
	}
}
