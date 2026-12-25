package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientSyncReceiverTest {
	@TempDir
	Path temp;

	@Test
	void verifiesExistingRevisionWithoutStagingOrAnotherReservation() throws Exception {
		SyncManifest manifest = cachedRevision();
		SyncAllowance allowance = new SyncAllowance(11, 11);
		ClientSyncReceiver receiver = new ClientSyncReceiver(publisher(), allowance);

		assertTrue(receiver.useCachedRevision(manifest));
		assertEquals(11, allowance.committed());
		assertEquals(0, allowance.reserved());
		assertFalse(Files.exists(publisher().stagingPath(manifest.revisionId())));
	}

	@Test
	void refusesARevisionWithTamperedCachedBytes() throws Exception {
		SyncManifest manifest = cachedRevision();
		Files.writeString(publisher().revisionPath(manifest.revisionId()).resolve("mods/a.jar"), "bad");
		ClientSyncReceiver receiver = new ClientSyncReceiver(publisher(), new SyncAllowance(100));

		SyncFailure failure = assertThrows(SyncFailure.class, () -> receiver.useCachedRevision(manifest));
		assertEquals(SyncPackets.REJECT_HASH_MISMATCH, failure.reason());
	}

	private SyncManifest cachedRevision() throws Exception {
		SyncManifest manifest = smallManifest();
		CachePublisher cache = publisher();
		byte[] revision = manifest.revisionId();
		cache.beginRevision(revision);
		Files.createDirectories(cache.entryPath(revision, manifest.manifest().getFirst()).getParent());
		Files.writeString(cache.entryPath(revision, manifest.manifest().getFirst()), "aaa");
		Files.createDirectories(cache.artifactPath(revision, manifest.runtimeArtifact()).getParent());
		Files.writeString(cache.artifactPath(revision, manifest.runtimeArtifact()), "artifact");
		cache.publish(revision, manifest.manifest(), manifest.runtimeArtifact());
		return manifest;
	}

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

		receiver.onManifest(manifest);
		admission.begin(manifest);
		SyncFilePart part;
		while ((part = admission.nextPart()) != null) {
			receiver.onPart(part);
		}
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
