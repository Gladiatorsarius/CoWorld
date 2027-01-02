package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientSyncReceiverTest {
	@TempDir
	Path temp;

	@Test
	void transfersAndPublishesOneRevision() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		String large = "x".repeat(SyncPackets.MAX_PART_BYTES + 100);
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		Fixtures.write(roots.root(1).base(), "sub/b.jar", large);
		Fixtures.write(roots.root(2).base(), "x.txt", "x");
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		SyncAllowance allowance = new SyncAllowance(manifest.runtimeArtifact().storedLength()
			+ manifest.manifest().stream().mapToLong(entry -> entry.storedLength()).sum());
		ClientSyncReceiver receiver = new ClientSyncReceiver(publisher(), allowance);
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(),
			new ExecutionSource(roots));

		assertNull(receiver.manifest(), "no manifest is held before one arrives");
		assertFalse(receiver.isComplete(), "and nothing is complete before one arrives");
		receiver.onManifest(manifest);
		assertEquals(manifest, receiver.manifest());
		assertFalse(receiver.isComplete(), "a manifest alone does not complete the transfer");
		admission.begin(manifest);
		SyncFilePart part;
		while ((part = admission.nextPart()) != null) {
			receiver.onPart(part);
		}
		assertTrue(receiver.isComplete(), "every part has arrived");
		Path published = receiver.finish();

		assertTrue(admission.sendingComplete());
		assertEquals("aaa", Files.readString(published.resolve("mods/a.jar")));
		assertEquals(large, Files.readString(published.resolve("mods/sub/b.jar")));
		assertEquals("x", Files.readString(published.resolve("config/x.txt")));
		assertEquals("artifact", Files.readString(published.resolve("runtime/server.jar")));
		assertEquals(allowance.capacity(), allowance.committed());
		assertEquals(0, allowance.reserved());
	}

	@Test
	void publishesZeroLengthFiles() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "empty.jar", "");
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		ClientSyncReceiver receiver = new ClientSyncReceiver(publisher(), new SyncAllowance(10_000));
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots));

		receiver.onManifest(manifest);
		admission.begin(manifest);
		SyncFilePart part;
		while ((part = admission.nextPart()) != null) {
			receiver.onPart(part);
		}
		Path published = receiver.finish();

		assertEquals(0, Files.size(published.resolve("mods/empty.jar")));
		assertEquals("aaa", Files.readString(published.resolve("mods/a.jar")));
	}

	@Test
	void rejectsManifestThatDoesNotFitTheAllowance() throws Exception {
		SyncManifest manifest = smallManifest();
		ClientSyncReceiver receiver = new ClientSyncReceiver(publisher(), new SyncAllowance(1));

		SyncFailure failure = assertThrows(SyncFailure.class, () -> receiver.onManifest(manifest));
		assertEquals(SyncPackets.REJECT_INSUFFICIENT_ALLOWANCE, failure.reason());
	}

	@Test
	void rejectsPartFromAnotherSession() throws Exception {
		SyncManifest manifest = smallManifest();
		ClientSyncReceiver receiver = receiverFor(manifest);

		SyncFilePart foreign = new SyncFilePart(UUID.randomUUID(), manifest.revisionId(), 0, 0,
			manifest.manifest().getFirst().storedLength(), "aaa".getBytes(StandardCharsets.UTF_8));
		SyncFailure failure = assertThrows(SyncFailure.class, () -> receiver.onPart(foreign));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void rejectsOutOfOrderPart() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "big.jar", "y".repeat(SyncPackets.MAX_PART_BYTES + 10));
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		ClientSyncReceiver receiver = receiverFor(manifest);
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots));
		admission.begin(manifest);
		SyncFilePart first = admission.nextPart();
		SyncFilePart second = admission.nextPart();

		receiver.onPart(first);
		SyncFailure replay = assertThrows(SyncFailure.class, () -> receiver.onPart(first));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, replay.reason());
		receiver.onPart(second);
		SyncFailure skipped = assertThrows(SyncFailure.class, () -> receiver.onPart(second));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, skipped.reason());
	}

	@Test
	void refusesModsBeforeTheRuntimeArtifact() throws Exception {
		SyncManifest manifest = smallManifest();
		ClientSyncReceiver receiver = receiverFor(manifest);
		SyncFilePart mod = new SyncFilePart(manifest.sessionId(), manifest.revisionId(), 0, 0, 3,
			"aaa".getBytes(StandardCharsets.UTF_8));

		SyncFailure failure = assertThrows(SyncFailure.class, () -> receiver.onPart(mod));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void rejectsWrongDeclaredLength() throws Exception {
		SyncManifest manifest = smallManifest();
		ClientSyncReceiver receiver = receiverFor(manifest);

		SyncFilePart part = new SyncFilePart(manifest.sessionId(), manifest.revisionId(), 0, 0,
			manifest.manifest().getFirst().storedLength() + 1, "aaa".getBytes(StandardCharsets.UTF_8));
		SyncFailure failure = assertThrows(SyncFailure.class, () -> receiver.onPart(part));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void rejectsHashMismatchOnFinalPart() throws Exception {
		SyncManifest manifest = smallManifest();
		ClientSyncReceiver receiver = receiverFor(manifest);

		SyncFilePart part = new SyncFilePart(manifest.sessionId(), manifest.revisionId(), 1, 0,
			manifest.runtimeArtifact().storedLength(), "badbytes".getBytes(StandardCharsets.UTF_8));
		SyncFailure failure = assertThrows(SyncFailure.class, () -> receiver.onPart(part));
		assertEquals(SyncPackets.REJECT_HASH_MISMATCH, failure.reason());
	}

	@Test
	void rejectsDuplicateManifest() throws Exception {
		SyncManifest manifest = smallManifest();
		ClientSyncReceiver receiver = receiverFor(manifest);

		SyncFailure failure = assertThrows(SyncFailure.class, () -> receiver.onManifest(manifest));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void rejectsPartBeforeManifest() throws Exception {
		ClientSyncReceiver receiver = new ClientSyncReceiver(publisher(), new SyncAllowance(1000));
		SyncFilePart part = new SyncFilePart(UUID.randomUUID(), new byte[32], 0, 0, 1, new byte[]{1});

		SyncFailure failure = assertThrows(SyncFailure.class, () -> receiver.onPart(part));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void rejectsIncompleteRevision() throws Exception {
		SyncManifest manifest = smallManifest();
		ClientSyncReceiver receiver = receiverFor(manifest);

		SyncFailure failure = assertThrows(SyncFailure.class, receiver::finish);
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void abortsAndReleasesTheAllowance() throws Exception {
		SyncManifest manifest = smallManifest();
		SyncAllowance allowance = new SyncAllowance(10_000);
		ClientSyncReceiver receiver = new ClientSyncReceiver(publisher(), allowance);
		receiver.onManifest(manifest);

		receiver.abort();

		assertEquals(0, allowance.used());
		assertFalse(Files.exists(publisher().stagingPath(manifest.revisionId())));
	}

	/** A manifest that cannot be staged must not leave its reservation behind. */
	@Test
	void aManifestThatCannotBeStagedReleasesItsReservation() throws Exception {
		SyncManifest manifest = smallManifest();
		CachePublisher publisher = publisher();
		Files.createDirectories(publisher.cacheRoot());
		Files.writeString(publisher.stagingRoot(), "not a directory");
		SyncAllowance allowance = new SyncAllowance(10_000);
		ClientSyncReceiver receiver = new ClientSyncReceiver(publisher, allowance);

		assertThrows(IOException.class, () -> receiver.onManifest(manifest));

		assertEquals(0, allowance.used(), "the reservation is released when the staging cannot be opened");
	}

	/**
	 * Aborting releases the entry it had open. A receiver that keeps one descriptor per abort runs the process out
	 * of them, so the count must not grow with the number of aborts.
	 */
	@Test
	void abortingReleasesTheOpenEntryChannel() throws Exception {
		var operatingSystem = java.lang.management.ManagementFactory.getOperatingSystemMXBean();
		org.junit.jupiter.api.Assumptions.assumeTrue(
			operatingSystem instanceof com.sun.management.UnixOperatingSystemMXBean,
			"descriptor counting needs a unix operating system");
		var unix = (com.sun.management.UnixOperatingSystemMXBean) operatingSystem;
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots));
		admission.begin(manifest);
		SyncFilePart whole = admission.nextPart();
		SyncFilePart first = new SyncFilePart(whole.sessionId(), whole.revisionId(), whole.entryIndex(), 0,
			whole.totalLength(), new byte[]{whole.data()[0]});
		CachePublisher publisher = publisher();
		new ClientSyncReceiver(publisher, new SyncAllowance(10_000)).onManifest(manifest);
		ClientSyncReceiver warm = new ClientSyncReceiver(publisher, new SyncAllowance(10_000));
		warm.onManifest(manifest);
		warm.onPart(first);
		warm.abort();
		long before = unix.getOpenFileDescriptorCount();

		for (int attempt = 0; attempt < 200; attempt++) {
			ClientSyncReceiver receiver = new ClientSyncReceiver(publisher, new SyncAllowance(10_000));
			receiver.onManifest(manifest);
			receiver.onPart(first);
			receiver.abort();
		}

		long growth = unix.getOpenFileDescriptorCount() - before;
		assertTrue(growth < 20, "one abort kept its entry channel: grew by " + growth);
	}

	/**
	 * The empty entry is written by the receiver itself, so its bytes are checked against the manifest the same way a
	 * part's are: a manifest that names the wrong hash for it is refused rather than published.
	 */
	@Test
	void anEmptyEntryWithTheWrongHashIsRefused() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "empty.jar", "");
		SyncManifest honest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		var empty = honest.manifest().getFirst();
		var tampered = new gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry(
			empty.rootKind(), empty.path(), 0, new byte[32]);
		SyncManifest manifest = new SyncManifest(honest.sessionId(), honest.serverUuid(), honest.worldUuid(),
			honest.coworldVersion(), honest.minecraftVersion(), honest.cacheFormatVersion(),
			honest.hashFormatVersion(), honest.schemaId(), honest.schemaVersion(), honest.runtimeArtifact(),
			List.of(tampered));
		ClientSyncReceiver receiver = new ClientSyncReceiver(publisher(), new SyncAllowance(10_000));
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots));
		receiver.onManifest(manifest);
		admission.begin(manifest);

		SyncFilePart part;
		SyncFailure failure = null;
		while (failure == null && (part = admission.nextPart()) != null) {
			try {
				receiver.onPart(part);
			} catch (SyncFailure refused) {
				failure = refused;
			}
		}

		assertEquals(SyncPackets.REJECT_HASH_MISMATCH, failure == null ? -1 : failure.reason(),
			"the empty entry's bytes are checked against the manifest that named them");
	}

	@Test
	void keepsStagedBytesInsideTheCache() throws Exception {
		SyncManifest manifest = smallManifest();
		ClientSyncReceiver receiver = receiverFor(manifest);
		SyncFilePart part = new SyncFilePart(manifest.sessionId(), manifest.revisionId(), 0, 0, 3,
			"aaa".getBytes(StandardCharsets.UTF_8));

		receiver.onPart(new SyncFilePart(manifest.sessionId(), manifest.revisionId(), 1, 0, 8,
			"artifact".getBytes(StandardCharsets.UTF_8)));
		receiver.onPart(part);

		assertTrue(Files.exists(publisher().stagingPath(manifest.revisionId()).resolve("mods/a.jar")));
		assertFalse(Files.exists(temp.resolve("mods")));
	}

	private SyncManifest smallManifest() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		return Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
	}

	private ClientSyncReceiver receiverFor(SyncManifest manifest) throws Exception {
		ClientSyncReceiver receiver = new ClientSyncReceiver(publisher(), new SyncAllowance(1_000_000));
		receiver.onManifest(manifest);
		return receiver;
	}

	private CachePublisher publisher() throws IOException {
		return new CachePublisher(temp.resolve("cache"));
	}
}
