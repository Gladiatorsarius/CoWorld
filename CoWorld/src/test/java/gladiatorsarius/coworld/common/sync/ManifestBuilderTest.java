package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.redstone.ModSetIdentity;
import gladiatorsarius.coworld.common.protocol.SyncPackets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ManifestBuilderTest {
	@TempDir
	Path temp;

	@Test
	void buildsCanonicalManifestWithHashes() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		Fixtures.write(roots.root(1).base(), "sub/b.jar", "bb");
		Fixtures.write(roots.root(1).base(), ".hidden", "h");
		Fixtures.write(roots.root(2).base(), "x.txt", "x");

		ExecutionSnapshot snapshot = new ManifestBuilder().build(roots);

		assertEquals(List.of(".hidden", "a.jar", "sub/b.jar", "x.txt"), paths(snapshot));
		assertArrayEquals(sha256("h"), snapshot.manifest().get(0).sha256());
		assertArrayEquals(sha256("aaa"), snapshot.manifest().get(1).sha256());
		assertEquals(3L, snapshot.manifest().get(1).storedLength());
		assertEquals("server.jar", snapshot.artifact().name());
		assertArrayEquals(sha256("artifact"), snapshot.artifact().sha256());
		assertEquals(1 + 3 + 2 + 1 + 8, snapshot.totalStoredBytes());
	}

	@Test
	void ordersRootKindsBeforePaths() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(4).base(), "z.jar", "z");
		Fixtures.write(roots.root(2).base(), "a.txt", "a");

		ExecutionSnapshot snapshot = new ManifestBuilder().build(roots);

		assertEquals(List.of("a.txt", "z.jar"), paths(snapshot));
		assertEquals(2, snapshot.manifest().get(0).rootKind());
		assertEquals(4, snapshot.manifest().get(1).rootKind());
	}


	@Test
	void rootKindOrderWinsOverPathOrder() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(4).base(), "a.jar", "a");
		Fixtures.write(roots.root(2).base(), "z.txt", "z");

		ExecutionSnapshot snapshot = new ManifestBuilder().build(roots);

		assertEquals(List.of("z.txt", "a.jar"), paths(snapshot), "the root kind decides before the path does");
	}

	@Test
	void aSecondBuildReusesTheRememberedDigest() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(2).base(), "a.txt", "a");
		var cache = new ManifestHashCache();
		var hashes = new AtomicInteger();
		var first = new ManifestBuilder(counting(hashes), cache).build(roots);
		int hashedByFirst = hashes.get();

		var second = new ManifestBuilder(counting(hashes), cache).build(roots);

		assertTrue(hashedByFirst > 0, "the first build hashed the file");
		assertEquals(hashedByFirst, hashes.get(), "the second build hashes nothing and reuses the remembered digest");
		assertArrayEquals(first.manifest().getFirst().sha256(), second.manifest().getFirst().sha256(),
			"the remembered digest is the one the manifest carries");
	}

	private static ManifestBuilder.FileHasher counting(AtomicInteger hashes) {
		return (file, size) -> {
			hashes.incrementAndGet();
			return ManifestBuilder.digest().digest(Files.readAllBytes(file));
		};
	}

	@Test
	void allowsTheSameRelativePathInDifferentRoots() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(1).base(), "a.txt", "1");
		Fixtures.write(roots.root(2).base(), "a.txt", "2");

		ExecutionSnapshot snapshot = new ManifestBuilder().build(roots);

		assertEquals(2, snapshot.manifest().size());
	}

	@Test
	void rejectsMissingRoot() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Files.delete(roots.root(3).base());

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().build(roots));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void mapsARuntimeArtifactThatChangesWhileHashingToARevisionChange() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Path artifact = roots.runtimeArtifact();
		ManifestBuilder builder = new ManifestBuilder((file, size) -> {
			if (file.equals(artifact)) {
				throw new ManifestBuilder.ChangedDuringBuildException("file changed while hashing: " + file);
			}
			return new byte[32];
		});

		SyncFailure failure = assertThrows(SyncFailure.class, () -> builder.build(roots));

		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
	}

	@Test
	void rejectsAWindowsReservedRuntimeArtifactNameAsAnUnsupportedEntry() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Path artifact = temp.resolve("CON.jar");
		Files.writeString(artifact, "device name");
		SelectedRoots reserved = new SelectedRoots(roots.roots(), artifact);

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().build(reserved));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
		assertTrue(failure.getMessage().contains("CON.jar"), failure.getMessage());
	}

	@Test
	void rejectsAWindowsReservedNameAsAnUnsupportedEntry() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(1).base(), "CON.jar", "device name");
		Fixtures.write(roots.root(1).base(), "fine.jar", "ok");

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().build(roots));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
		assertTrue(failure.getMessage().contains("CON.jar"), failure.getMessage());
	}

	@Test
	void rejectsRootThatIsNotADirectory() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Files.delete(roots.root(3).base());
		Files.writeString(roots.root(3).base(), "not a directory");

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().build(roots));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsSymlinkedFile() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Path target = temp.resolve("outside.jar");
		Files.writeString(target, "outside");
		Files.createSymbolicLink(roots.root(1).base().resolve("link.jar"), target);

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().build(roots));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsSymlinkedDirectory() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Path target = Files.createDirectories(temp.resolve("outside-dir"));
		Files.createSymbolicLink(roots.root(1).base().resolve("linkdir"), target);

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().build(roots));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsPlatformAliasCollision() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(1).base(), "A.jar", "1");
		Fixtures.write(roots.root(1).base(), "a.jar", "2");

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().build(roots));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsSymlinkedRuntimeArtifact() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Path real = temp.resolve("real.jar");
		Files.writeString(real, "real");
		Files.delete(roots.runtimeArtifact());
		Files.createSymbolicLink(roots.runtimeArtifact(), real);

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().build(roots));
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsChangeDuringBuild() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Path file = roots.root(1).base().resolve("a.jar");
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().build(roots,
			() -> append(file, "more")));

		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
	}

	@Test
	void rejectsAnEntryOutsideTheRemainingPayloadBudgetBeforeHashingIt() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(1).base(), "a.txt", "fixture");
		ManifestBuilder builder = new ManifestBuilder((file, size) -> {
			throw new AssertionError("an entry outside the budget must not be hashed");
		});

		SyncFailure failure = assertThrows(SyncFailure.class, () -> builder.build(roots, 49));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void allowsAnEntryThatExactlyFitsTheRemainingBudget() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(1).base(), "a.txt", "fixture");

		ExecutionSnapshot snapshot = new ManifestBuilder().build(roots, 50);

		assertEquals(List.of("a.txt"), paths(snapshot));
	}

	@Test
	void countsRuntimeArtifactInTotalBytes() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);

		ExecutionSnapshot snapshot = new ManifestBuilder().build(roots);

		assertTrue(snapshot.manifest().isEmpty());
		assertEquals("artifact".length(), snapshot.totalStoredBytes());
		assertEquals(1, snapshot.entryCount());
	}

	@Test
	void hashesOneRootExactlyAsTheSessionManifestCarriesIt() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(ExecutionRoot.MODS).base(), "b.jar", "bb");
		Fixtures.write(roots.root(ExecutionRoot.MODS).base(), "a.jar", "aaa");
		Fixtures.write(roots.root(ExecutionRoot.CONFIG).base(), "x.txt", "x");

		ExecutionSnapshot snapshot = new ManifestBuilder().build(roots);
		List<ManifestEntry> mods = new ManifestBuilder().entries(roots.root(ExecutionRoot.MODS));

		assertEquals(snapshot.manifest().stream()
			.filter(entry -> entry.rootKind() == ExecutionRoot.MODS)
			.map(ManifestBuilderTest::stamp).toList(),
			mods.stream().map(ManifestBuilderTest::stamp).toList());
		assertEquals(ModSetIdentity.of(snapshot), ModSetIdentity.of(mods));
	}

	private static String stamp(ManifestEntry entry) {
		return entry.rootKind() + ":" + entry.path() + ":" + entry.storedLength() + ":"
			+ java.util.HexFormat.of().formatHex(entry.sha256());
	}

	private static List<String> paths(ExecutionSnapshot snapshot) {
		List<String> paths = new ArrayList<>();
		for (ManifestEntry entry : snapshot.manifest()) {
			paths.add(entry.path());
		}
		return paths;
	}

	static byte[] sha256(String content) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8));
		} catch (Exception exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static void append(Path file, String extra) {
		try {
			Files.writeString(file, extra, StandardCharsets.UTF_8,
				java.nio.file.StandardOpenOption.APPEND);
		} catch (IOException exception) {
			throw new IllegalStateException(exception);
		}
	}
}
