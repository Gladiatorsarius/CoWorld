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

	/** The first byte and the last byte of a part are inside it, and a one-byte read is a read. */
	@Test
	void readsTheFirstAndLastByteOfAPart() throws Exception {
		Setup setup = setup();

		assertEquals("a", new String(setup.source().read(setup.manifest(), 0, 0, 1), StandardCharsets.UTF_8));
		assertEquals("a", new String(setup.source().read(setup.manifest(), 0, 2, 1), StandardCharsets.UTF_8));
	}

	/** A read that ends exactly at the part's end is the whole part, not one byte past it. */
	@Test
	void readsAPartToItsLastByte() throws Exception {
		Setup setup = setup();

		assertEquals("aaa", new String(setup.source().read(setup.manifest(), 0, 0, 3), StandardCharsets.UTF_8));
	}

	/** The table's last entry is a sentinel, so the index one before it is the last part and the sentinel is not a part. */
	@Test
	void refusesTheIndexPastTheLastPart() throws Exception {
		Setup setup = setup();
		int pastTheLast = 2;

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(setup.manifest(), pastTheLast, 0, 1));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}
}
