package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutionSourceTest {
	@TempDir
	Path temp;

	@Test
	void freezesTheWholeRevisionBeforeAnyPartIsRead() throws Exception {
		Setup setup = setup();
		SyncManifest manifest = setup.manifest();
		try (FrozenExecutionSource frozen = FrozenExecutionSource.capture(setup.roots(), manifest)) {
			Files.writeString(setup.roots().root(1).base().resolve("a.jar"), "bbb");
			Files.delete(setup.roots().runtimeArtifact());

			assertEquals("aaa", new String(frozen.read(manifest, 0, 0, 3), StandardCharsets.UTF_8));
			assertEquals("artifact", new String(frozen.read(manifest, 1, 0, 8), StandardCharsets.UTF_8));
		}
	}

	@Test
	void refusesToFreezeBytesThatNoLongerMatchTheOffer() throws Exception {
		Setup setup = setup();
		Files.writeString(setup.roots().root(1).base().resolve("a.jar"), "bbb");

		SyncFailure refusal = assertThrows(SyncFailure.class,
			() -> FrozenExecutionSource.capture(setup.roots(), setup.manifest()));
		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, refusal.reason());
	}

	@Test
	void readsTheDeclaredRange() throws Exception {
		Setup setup = setup();

		byte[] data = setup.source().read(setup.manifest(), 0, 1, 2);

		assertEquals("aa", new String(data, StandardCharsets.UTF_8));
	}

	@Test
	void rejectsReadPastTheDeclaredLength() throws Exception {
		Setup setup = setup();

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(setup.manifest(), 0, 2, 5));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void rejectsSymlinkIntroducedAfterTheManifest() throws Exception {
		Setup setup = setup();
		Path target = temp.resolve("outside.jar");
		Files.writeString(target, "aaa");
		Path entry = setup.roots().root(1).base().resolve("a.jar");
		Files.delete(entry);
		Files.createSymbolicLink(entry, target);

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(setup.manifest(), 0, 0, 1));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void namesTheSymlinkItRefuses() throws Exception {
		Setup setup = setup();
		Path target = temp.resolve("outside.jar");
		Files.writeString(target, "aaa");
		Path entry = setup.roots().root(1).base().resolve("a.jar");
		Files.delete(entry);
		Files.createSymbolicLink(entry, target);

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(setup.manifest(), 0, 0, 1));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
		assertTrue(failure.getMessage().contains("symlink in selected path"),
			"a symlink is refused as a symlink, not as an unreadable file: " + failure.getMessage());
	}

	/** A completed entry lets go of its channel, so the next read sees the path as it is now. */
	@Test
	void aCompletedEntryLetsGoOfItsChannel() throws Exception {
		Setup setup = setup();
		assertEquals("aaa", new String(setup.source().read(setup.manifest(), 0, 0, 3), StandardCharsets.UTF_8));
		Path entry = setup.roots().root(1).base().resolve("a.jar");
		Files.delete(entry);
		Files.writeString(entry, "bbb");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(setup.manifest(), 0, 0, 3));

		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
	}

	/** Closing the source lets go of the entry it froze, so the next read sees the path as it is now. */
	@Test
	void closingTheSourceLetsGoOfItsChannel() throws Exception {
		Setup setup = setup();
		ExecutionSource source = setup.source();
		assertEquals("a", new String(source.read(setup.manifest(), 0, 0, 1), StandardCharsets.UTF_8));
		source.close();
		Path entry = setup.roots().root(1).base().resolve("a.jar");
		Files.delete(entry);
		Files.writeString(entry, "bbb");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> source.read(setup.manifest(), 0, 0, 3));

		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
	}

	/** An entry that ends before its declared length is a revision change, not a short read. */
	@Test
	void anEntryThatEndsEarlyIsARevisionChange() throws Exception {
		Setup setup = setup();
		ExecutionSource source = setup.source();
		Path entry = setup.roots().root(1).base().resolve("a.jar");
		assertEquals("a", new String(source.read(setup.manifest(), 0, 0, 1), StandardCharsets.UTF_8));
		try (var truncating = java.nio.channels.FileChannel.open(entry, java.nio.file.StandardOpenOption.WRITE)) {
			truncating.truncate(1);
		}

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> source.read(setup.manifest(), 0, 1, 2));

		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
		assertTrue(failure.getMessage().contains("source file ended early"), failure.getMessage());
	}

	/**
	 * Every entry switch releases the entry before it. A source that keeps one descriptor per switch runs the process
	 * out of descriptors a thousand entries in, so the count must not grow with the number of entries read.
	 */
	@Test
	void switchingEntriesDoesNotLeakDescriptors() throws Exception {
		var operatingSystem = java.lang.management.ManagementFactory.getOperatingSystemMXBean();
		org.junit.jupiter.api.Assumptions.assumeTrue(
			operatingSystem instanceof com.sun.management.UnixOperatingSystemMXBean,
			"descriptor counting needs a unix operating system");
		var unix = (com.sun.management.UnixOperatingSystemMXBean) operatingSystem;
		SelectedRoots roots = Fixtures.roots(temp.resolve("many"));
		for (int index = 0; index < 200; index++) {
			Fixtures.write(roots.root(1).base(), "m" + index + ".jar", "aaa");
		}
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		ExecutionSource source = new ExecutionSource(roots);
		source.read(manifest, 0, 0, 1);
		long before = unix.getOpenFileDescriptorCount();

		for (int index = 1; index < manifest.manifest().size(); index++) {
			source.read(manifest, index, 0, 1);
		}

		long growth = unix.getOpenFileDescriptorCount() - before;
		assertTrue(growth < 20, "one entry switch kept a descriptor: grew by " + growth);
	}

	@Test
	void rejectsLengthChangeAfterTheManifest() throws Exception {
		Setup setup = setup();
		Files.writeString(setup.roots().root(1).base().resolve("a.jar"), "aaaa");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(setup.manifest(), 0, 0, 1));
		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
	}

	@Test
	void rejectsContentChangeOnTheFinalPart() throws Exception {
		Setup setup = setup();
		Files.writeString(setup.roots().root(1).base().resolve("a.jar"), "bbb");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(setup.manifest(), 0, 0, 3));
		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
	}

	@Test
	void keepsSendingTheOriginalBytesWhenThePathIsReplaced() throws Exception {
		Setup setup = setup();
		Path file = setup.roots().root(1).base().resolve("a.jar");
		setup.source().read(setup.manifest(), 0, 0, 1);

		Files.delete(file);
		Files.writeString(file, "bbb");

		byte[] rest = setup.source().read(setup.manifest(), 0, 1, 2);
		assertEquals("aa", new String(rest, StandardCharsets.UTF_8));
	}

	@Test
	void rejectsAnInPlaceOverwriteWhileTheEntryIsOpen() throws Exception {
		Setup setup = setup();
		Path file = setup.roots().root(1).base().resolve("a.jar");
		setup.source().read(setup.manifest(), 0, 0, 1);

		Files.writeString(file, "bbb");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(setup.manifest(), 0, 1, 2));
		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
	}

	@Test
	void rejectsArtifactThatIsNotTheSelectedFile() throws Exception {
		Setup setup = setup();
		SyncManifest other = new SyncManifest(setup.manifest().sessionId(), Fixtures.SERVER, Fixtures.WORLD,
			"0.1.0", "26.3", 1, 1, "coworld-v1", 1,
			new RuntimeArtifact("other.jar", 8, ManifestBuilderTest.sha256("artifact")),
			setup.manifest().manifest());

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(other, other.manifest().size(), 0, 1));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsEntryIndexOutOfRange() throws Exception {
		Setup setup = setup();

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(setup.manifest(), 99, 0, 1));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	private record Setup(SelectedRoots roots, ExecutionSource source, SyncManifest manifest) {
	}

	private Setup setup() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		return new Setup(roots, new ExecutionSource(roots), manifest);
	}
}
