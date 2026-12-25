package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
	void keepsWorldIdentityWhenInstallRecordIsMissing() throws Exception {
		SyncIdentity first = store().loadOrCreate();
		Files.delete(store().installRecord());

		SyncIdentity second = store().loadOrCreate();

		assertEquals(first.worldId(), second.worldId());
		assertNotEquals(first.serverId(), second.serverId());
	}

	@Test
	void keepsServerIdentityWhenWorldRecordIsMissing() throws Exception {
		SyncIdentity first = store().loadOrCreate();
		Files.delete(store().worldRecord());

		SyncIdentity second = store().loadOrCreate();

		assertEquals(first.serverId(), second.serverId());
		assertNotEquals(first.worldId(), second.worldId());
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
		assertEquals(List.of(IdentityStore.INSTALL_FILE), names);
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

	private IdentityStore store() {
		return new IdentityStore(temp.resolve("install"), temp.resolve("world"));
	}
}
