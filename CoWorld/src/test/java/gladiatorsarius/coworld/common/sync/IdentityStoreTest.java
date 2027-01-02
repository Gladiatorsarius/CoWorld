package gladiatorsarius.coworld.common.sync;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IdentityStoreTest {
	@TempDir
	Path temp;

	@Test
	void createsVersion4IdentitiesOnEmptyRoots() throws Exception {
		SyncIdentity identity = store().loadOrCreate();

		assertEquals(4, identity.serverId().version());
		assertEquals(4, identity.worldId().version());
		assertNotEquals(identity.serverId(), identity.worldId());
	}

	@Test
	void reusesPersistedIdentities() throws Exception {
		SyncIdentity first = store().loadOrCreate();
		SyncIdentity second = store().loadOrCreate();

		assertEquals(first, second);
	}

	@Test
	void aDeletedWorldRecordIsRepairedToTheSameIdentity() throws Exception {
		SyncIdentity first = store().loadOrCreate();
		Files.delete(store().worldRecord());

		SyncIdentity second = store().loadOrCreate();

		// docs/sync.md, "Storage and identity": a record that is missing while its marker remains is repaired to that
		// same identity rather than reidentified, because a second identity would make the same world look like
		// another one to every client that cached it.
		assertEquals(first, second, "a deleted world record was reidentified instead of repaired");
	}

	@Test
	void aDeletedInstallRecordIsRepairedAndNeverReidentified() throws Exception {
		SyncIdentity first = store().loadOrCreate();
		Files.delete(store().installRecord());

		SyncIdentity second = store().loadOrCreate();

		assertEquals(first, second, "a deleted install record minted a second identity");
		assertTrue(Files.exists(store().installRecord(), LinkOption.NOFOLLOW_LINKS),
			"the repair did not write the record back");
		assertEquals(first.worldId().toString(), Files.readString(store().worldRecord()).trim(),
			"the load moved the world identity");
	}

	@Test
	void aMarkerThatCarriesNoIdentityStillFailsClosed() throws IOException {
		Files.createDirectories(temp.resolve("install"));
		Files.writeString(temp.resolve("install").resolve("initialized-server-id"), "initialized");

		SyncFailure failure = assertThrows(SyncFailure.class, () -> store().loadOrCreate());

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason(),
			"a marker that does not name an identity can repair nothing and must refuse");
		assertFalse(Files.exists(store().installRecord(), LinkOption.NOFOLLOW_LINKS),
			"the refused load wrote a record nothing named");
	}

	@Test
	void recreatesOnlyWhenEveryRecordIsRemoved() throws Exception {
		SyncIdentity first = store().loadOrCreate();
		try (var files = Files.list(temp.resolve("install"))) {
			for (Path path : files.toList()) {
				Files.delete(path);
			}
		}

		SyncIdentity second = store().loadOrCreate();

		assertNotEquals(first.serverId(), second.serverId());
	}

	@Test
	void rejectsCorruptRecord() throws IOException {
		Files.createDirectories(temp.resolve("install"));
		Files.writeString(store().installRecord(), "not-a-uuid");

		SyncFailure failure = assertThrows(SyncFailure.class, () -> store().loadOrCreate());
		assertEquals(gladiatorsarius.coworld.common.protocol.SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsRecordThatIsNotVersion4() throws IOException {
		Files.createDirectories(temp.resolve("install"));
		Files.writeString(store().installRecord(), new UUID(0L, 5L).toString());

		assertThrows(SyncFailure.class, () -> store().loadOrCreate());
	}

	@Test
	void rejectsRecordThatIsNotARegularFile() throws IOException {
		Path dir = Files.createDirectories(temp.resolve("install").resolve(IdentityStore.INSTALL_FILE));

		SyncFailure failure = assertThrows(SyncFailure.class, () -> store().loadOrCreate());
		assertEquals(gladiatorsarius.coworld.common.protocol.SyncPackets.REJECT_UNSUPPORTED, failure.reason());
		Files.delete(dir);
	}

	@Test
	void leavesNoTemporaryFilesBehind() throws Exception {
		store().loadOrCreate();

		List<String> names = new ArrayList<>();
		try (var stream = Files.list(temp.resolve("install"))) {
			stream.forEach(path -> names.add(path.getFileName().toString()));
		}
		assertEquals(2, names.size());
		assertTrue(names.contains(IdentityStore.INSTALL_FILE));
	}

	@Test
	void concurrentCreationYieldsOneIdentity() throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(4);
		try {
			List<Callable<SyncIdentity>> tasks = new ArrayList<>();
			for (int i = 0; i < 8; i++) {
				tasks.add(() -> store().loadOrCreate());
			}
			List<Future<SyncIdentity>> results = executor.invokeAll(tasks);
			SyncIdentity expected = results.getFirst().get();
			for (Future<SyncIdentity> result : results) {
				assertEquals(expected, result.get());
			}
		} finally {
			executor.shutdownNow();
		}
	}

	/**
	 * Two readers of one save in one process are given one identity. This is the shape of run 52887795903: the manifest
	 * a joining client was given named 019a16bc and the admission that admitted it named 7baf65d8, for one save, so the
	 * client was told the world it had just installed was another world's and replaced it - dropping the child's chunk
	 * partitions and the identity record beside them.
	 */
	@Test
	void oneProcessAndOneSaveGiveEveryReaderTheSameIdentity() throws Exception {
		Path install = temp.resolve("install");
		Path world = temp.resolve("world");

		SyncIdentity admitted = IdentityStore.shared(install, world);
		SyncIdentity manifest = IdentityStore.shared(install, world);

		assertEquals(admitted, manifest);
	}

	/** A record that goes missing while the process runs does not make the world new to that process. */
	@Test
	void aRecordRemovedWhileTheProcessRunsKeepsTheIdentityItAlreadyHad() throws Exception {
		Path install = temp.resolve("install");
		Path world = temp.resolve("world");
		SyncIdentity first = IdentityStore.shared(install, world);

		// The directory is recreated under the server, which is what a level created after the identity was minted
		// does: the record and the marker that names it both go.
		Files.delete(world.resolve(IdentityStore.WORLD_FILE));
		Files.delete(world.resolve("initialized-" + IdentityStore.WORLD_FILE));

		SyncIdentity again = IdentityStore.shared(install, world);

		assertEquals(first, again);
		assertEquals(first.worldId().toString(),
			Files.readString(world.resolve(IdentityStore.WORLD_FILE)).trim());
		assertTrue(Files.exists(world.resolve("initialized-" + IdentityStore.WORLD_FILE)),
			"the marker is written back beside the record it names");
	}

	/** The other half of the pair: an install record that goes missing is written back with the same identity. */
	@Test
	void anInstallRecordRemovedWhileTheProcessRunsIsWrittenBack() throws Exception {
		Path install = temp.resolve("install");
		Path world = temp.resolve("world");
		SyncIdentity first = IdentityStore.shared(install, world);

		Files.delete(install.resolve(IdentityStore.INSTALL_FILE));

		SyncIdentity again = IdentityStore.shared(install, world);

		assertEquals(first, again);
		assertEquals(first.serverId().toString(),
			Files.readString(install.resolve(IdentityStore.INSTALL_FILE)).trim());
		assertTrue(Files.exists(install.resolve("initialized-" + IdentityStore.INSTALL_FILE)),
			"the install marker is written back too");
	}

	/** A record that keeps its identity but lost its marker gains one on the next load. */
	@Test
	void aRecordWithoutItsMarkerGainsOneOnTheNextLoad() throws Exception {
		Path install = temp.resolve("install");
		Path world = temp.resolve("world");
		SyncIdentity first = new IdentityStore(install, world).loadOrCreate();
		Path marker = world.resolve("initialized-" + IdentityStore.WORLD_FILE);
		Files.delete(marker);

		SyncIdentity second = new IdentityStore(install, world).loadOrCreate();

		assertEquals(first, second);
		assertTrue(Files.exists(marker), "the marker is written again beside the record it names");
	}

	/** The description the log line prints names each of the three files by what it is. */
	@Test
	void describeNamesEachFileByWhatItIs() throws Exception {
		Path dir = temp.resolve("world");
		Files.createDirectories(dir);
		Path record = dir.resolve(IdentityStore.WORLD_FILE);
		Path marker = dir.resolve("initialized-" + IdentityStore.WORLD_FILE);
		Files.writeString(record, UUID.randomUUID().toString());
		Files.writeString(marker, "initialized");
		long recordStamp = Files.getLastModifiedTime(record).toMillis();
		long markerStamp = Files.getLastModifiedTime(marker).toMillis();

		assertEquals("record=written@" + recordStamp + " marker=written@" + markerStamp + " level=absent",
			IdentityStore.describe(dir));
	}

	/** A record whose link points at nothing cannot be stamped, and the description says so. */
	@Test
	void describeNamesADanglingRecordAsUnreadable() throws Exception {
		Path dir = temp.resolve("dangling");
		Files.createDirectories(dir);
		Files.createSymbolicLink(dir.resolve(IdentityStore.WORLD_FILE), dir.resolve("gone"));

		assertEquals("record=unreadable marker=absent level=absent", IdentityStore.describe(dir));
	}

	/** A directory with nothing in it says so, which is what a recreated save looks like. */
	@Test
	void describeNamesAnEmptyDirectoryAsAbsent() throws Exception {
		Path dir = temp.resolve("empty");
		Files.createDirectories(dir);

		assertEquals("record=absent marker=absent level=absent", IdentityStore.describe(dir));
	}

	private IdentityStore store() {
		return new IdentityStore(temp.resolve("install"), temp.resolve("world"));
	}
}
