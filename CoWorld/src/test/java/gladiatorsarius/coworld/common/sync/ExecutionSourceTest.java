package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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
	void rejectsASymlinkedDirectoryInTheSelectedPath() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		Fixtures.write(roots.root(1).base(), "sub/b.jar", "bb");
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());
		Path sub = roots.root(1).base().resolve("sub");
		Path elsewhere = Files.createDirectories(temp.resolve("elsewhere"));
		Files.writeString(elsewhere.resolve("b.jar"), "bb");
		Files.delete(sub.resolve("b.jar"));
		Files.delete(sub);
		Files.createSymbolicLink(sub, elsewhere);

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> new ExecutionSource(roots).read(manifest, 1, 0, 1));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason(),
			"a directory in the path that became a symlink is refused even though the file behind it is right");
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

	/** Closing the frozen source closes its channel, so nothing can be read out of it afterwards. */
	@Test
	void refusesAReadAfterTheSourceIsClosed() throws Exception {
		Setup setup = setup();
		FrozenExecutionSource frozen = FrozenExecutionSource.capture(setup.roots(), setup.manifest());
		frozen.close();

		assertThrows(IOException.class, () -> frozen.read(setup.manifest(), 0, 0, 1));
	}

	/** An empty file is part of a revision and is frozen without reading a byte of it. */
	@Test
	void freezesAnEmptyEntry() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		Fixtures.write(roots.root(1).base(), "empty.jar", "");
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());

		try (FrozenExecutionSource frozen = FrozenExecutionSource.capture(roots, manifest)) {
			assertEquals("aaa", new String(frozen.read(manifest, 0, 0, 3), StandardCharsets.UTF_8));
		}
	}

	/** An entry larger than the copy buffer is written at its own offset across several writes. */
	@Test
	void freezesAnEntryLargerThanTheCopyBuffer() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		byte[] large = new byte[200_000];
		for (int index = 0; index < large.length; index++) large[index] = (byte) (index % 251);
		Files.write(roots.root(1).base().resolve("large.jar"), large);
		SyncManifest manifest = Fixtures.manifest(new ManifestBuilder().build(roots), UUID.randomUUID());

		try (FrozenExecutionSource frozen = FrozenExecutionSource.capture(roots, manifest)) {
			int largeIndex = manifest.manifest().size() - 1;
			assertArrayEquals(large, frozen.read(manifest, largeIndex, 0, large.length));
		}
	}

	/** A part that does not start at the beginning of the frozen file is bounded by its own start and end. */
	@Test
	void boundsAPartThatStartsInsideTheFrozenFile() throws Exception {
		Setup setup = setup();
		SyncManifest manifest = setup.manifest();
		int artifact = manifest.manifest().size();
		try (FrozenExecutionSource frozen = FrozenExecutionSource.capture(setup.roots(), manifest)) {
			assertEquals("artifact", new String(frozen.read(manifest, artifact, 0, 8), StandardCharsets.UTF_8));

			SyncFailure failure = assertThrows(SyncFailure.class,
				() -> frozen.read(manifest, artifact, 1, 8));
			assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
		}
	}

	/** The last byte of a part is inside it when the read ends exactly at the part's end. */
	@Test
	void readsTheLastByteAsAOneByteRead() throws Exception {
		Setup setup = setup();
		SyncManifest manifest = setup.manifest();

		try (FrozenExecutionSource frozen = FrozenExecutionSource.capture(setup.roots(), manifest)) {
			assertEquals("a", new String(frozen.read(manifest, 0, 2, 1), StandardCharsets.UTF_8),
				"a one-byte read that ends exactly at the part's end is inside the part");
		}
	}

	/** A part index past the last part is refused, not looked up. */
	@Test
	void refusesAPartIndexPastTheLastPartOnTheFrozenSource() throws Exception {
		Setup setup = setup();
		SyncManifest manifest = setup.manifest();
		int pastTheLast = manifest.manifest().size() + 1;

		try (FrozenExecutionSource frozen = FrozenExecutionSource.capture(setup.roots(), manifest)) {
			SyncFailure failure = assertThrows(SyncFailure.class,
				() -> frozen.read(manifest, pastTheLast, 0, 1));
			assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
		}
	}

	/** A read that starts at a part's end is outside it, even when only one byte would be read. */
	@Test
	void refusesAReadThatStartsAtAPartsEnd() throws Exception {
		Setup setup = setup();

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> setup.source().read(setup.manifest(), 0, 3, 1));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}
}
