package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import gladiatorsarius.coworld.common.protocol.SyncPackets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorldManifestTest {
	@TempDir
	Path temp;

	@Test
	void buildsCanonicalManifestWithHashes() throws Exception {
		WorldManifest manifest = new ManifestBuilder().buildWorld(WorldRoots.forSave(save()));

		assertEquals(List.of(WorldRoot.WORLD, WorldRoot.WORLD, WorldRoot.DATAPACKS, WorldRoot.PLAYERS,
			WorldRoot.ADVANCEMENTS, WorldRoot.STATISTICS), kinds(manifest));
		assertEquals(List.of("data/raids.dat", "level.dat", "pack.zip", "player.dat", "player.json",
			"player.json"), paths(manifest));
		assertArrayEquals(ManifestBuilderTest.sha256("level"), manifest.entries().get(1).sha256());
		assertEquals(5L, manifest.entries().get(1).storedLength());
		assertEquals(6, manifest.entryCount());
	}

	@Test
	void selectsOnlyNamedEntriesOfTheWorldRoot() throws Exception {
		Path save = save();
		Fixtures.write(save.resolve("region"), "r.0.0.mca", "region");
		Files.writeString(save.resolve("session.lock"), "lock");

		WorldManifest manifest = new ManifestBuilder().buildWorld(WorldRoots.forSave(save));

		assertEquals(List.of("data/raids.dat", "level.dat", "pack.zip", "player.dat", "player.json",
			"player.json"), paths(manifest));
	}

	@Test
	void ordersWorldRootKindsBeforePaths() throws Exception {
		Path save = save();
		Fixtures.write(save.resolve("stats"), "a.json", "stat");
		Fixtures.write(save.resolve("advancements"), "z.json", "advancement");

		WorldManifest manifest = new ManifestBuilder().buildWorld(WorldRoots.forSave(save));

		assertEquals(List.of(WorldRoot.ADVANCEMENTS, WorldRoot.ADVANCEMENTS, WorldRoot.STATISTICS,
			WorldRoot.STATISTICS), kinds(manifest).subList(4, 8));
		assertEquals(List.of("player.json", "z.json", "a.json", "player.json"),
			paths(manifest).subList(4, 8));
	}

	@Test
	void recordsAnAbsentOptionalRoot() throws Exception {
		Path save = save();
		delete(save.resolve("stats"));

		WorldManifest manifest = new ManifestBuilder().buildWorld(WorldRoots.forSave(save));

		assertEquals(List.of(WorldRoot.STATISTICS), manifest.absentRoots());
		assertEquals(5, manifest.entryCount());
	}

	@Test
	void rejectsAWireRootKind() {
		assertThrows(IllegalArgumentException.class,
			() -> new WorldManifestEntry(4, "a.txt", 1L, new byte[SyncPackets.HASH_BYTES]));
	}

	@Test
	void distinguishesAnEmptyOptionalRootFromAnAbsentOne() throws Exception {
		Path save = save();
		delete(save.resolve("stats"));
		Files.createDirectories(save.resolve("stats"));

		WorldManifest manifest = new ManifestBuilder().buildWorld(WorldRoots.forSave(save));

		assertEquals(List.of(), manifest.absentRoots());
		assertEquals(5, manifest.entryCount());
	}

	@Test
	void rejectsAMissingRequiredRoot() throws Exception {
		WorldRoots roots = WorldRoots.forSave(save());
		delete(roots.root(WorldRoot.PLAYERS).base());

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().buildWorld(roots));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsAMissingSelectedEntry() throws Exception {
		Path save = save();
		WorldRoots roots = new WorldRoots(List.of(
			WorldRoot.entries(WorldRoot.WORLD, save, List.of("level.dat", "data"), true),
			WorldRoot.whole(WorldRoot.DATAPACKS, save.resolve("datapacks"), false),
			WorldRoot.whole(WorldRoot.PLAYERS, save.resolve("players"), true),
			WorldRoot.whole(WorldRoot.ADVANCEMENTS, save.resolve("advancements"), false),
			WorldRoot.whole(WorldRoot.STATISTICS, save.resolve("stats"), false)));
		delete(save.resolve("data"));

		SyncFailure failure = assertThrows(SyncFailure.class, () -> new ManifestBuilder().buildWorld(roots));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsSymlinkedWorldFile() throws Exception {
		Path save = save();
		Path target = temp.resolve("outside.dat");
		Files.writeString(target, "outside");
		Files.createSymbolicLink(save.resolve("players").resolve("link.dat"), target);

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> new ManifestBuilder().buildWorld(WorldRoots.forSave(save)));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsPlatformAliasCollisionWithinAWorldRoot() throws Exception {
		Path save = save();
		Fixtures.write(save.resolve("stats"), "A.json", "1");
		Fixtures.write(save.resolve("stats"), "a.json", "2");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> new ManifestBuilder().buildWorld(WorldRoots.forSave(save)));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void rejectsChangeDuringBuild() throws Exception {
		Path save = save();
		Path file = save.resolve("level.dat");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> new ManifestBuilder().buildWorld(WorldRoots.forSave(save), () -> append(file, "more")));

		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
	}

	@Test
	void rejectsAnEntryOutsideTheRemainingPayloadBudgetBeforeHashingIt() throws Exception {
		ManifestBuilder builder = new ManifestBuilder((file, size) -> {
			throw new AssertionError("an entry outside the budget must not be hashed");
		});

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> builder.buildWorld(WorldRoots.forSave(save()), 49));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void countsStoredBytesAcrossWorldRoots() throws Exception {
		WorldManifest manifest = new ManifestBuilder().buildWorld(WorldRoots.forSave(save()));

		assertEquals(5 + 5 + 4 + 6 + 11 + 4, manifest.totalStoredBytes());
	}

	@Test
	void treatsManifestsOfTheSameSaveContentAsEqual() throws Exception {
		Path save = save();

		WorldManifest first = new ManifestBuilder().buildWorld(WorldRoots.forSave(save));
		WorldManifest second = new ManifestBuilder().buildWorld(WorldRoots.forSave(save));

		assertEquals(first, second);
		assertEquals(first.hashCode(), second.hashCode());
	}

	@Test
	void distinguishesManifestsWhoseFileContentDiffersAtTheSameLength() throws Exception {
		Path save = save();
		WorldManifest first = new ManifestBuilder().buildWorld(WorldRoots.forSave(save));
		Files.writeString(save.resolve("level.dat"), "LEVEL");

		WorldManifest second = new ManifestBuilder().buildWorld(WorldRoots.forSave(save));

		assertEquals(first.entryCount(), second.entryCount());
		assertNotEquals(first, second);
	}

	@Test
	void treatsEntriesWithTheSameStoredHashAsEqual() {
		byte[] digest = new byte[SyncPackets.HASH_BYTES];
		digest[0] = 1;

		WorldManifestEntry first = new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 5L, digest.clone());
		WorldManifestEntry second = new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 5L, digest.clone());

		assertEquals(first, second);
		assertEquals(first.hashCode(), second.hashCode());
	}

	@Test
	void keepsOneEntryPerStoredFileInASet() {
		byte[] digest = new byte[SyncPackets.HASH_BYTES];
		digest[0] = 1;

		Set<WorldManifestEntry> entries = new HashSet<>(List.of(
			new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 5L, digest.clone()),
			new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 5L, digest.clone())));

		assertEquals(1, entries.size());
	}

	@Test
	void distinguishesEntriesOfDifferentWorldRootKinds() {
		byte[] digest = new byte[SyncPackets.HASH_BYTES];

		WorldManifestEntry world = new WorldManifestEntry(WorldRoot.WORLD, "player.dat", 5L, digest.clone());
		WorldManifestEntry players = new WorldManifestEntry(WorldRoot.PLAYERS, "player.dat", 5L, digest.clone());

		assertNotEquals(world, players);
	}

	@Test
	void distinguishesEntriesOfDifferentPaths() {
		byte[] digest = new byte[SyncPackets.HASH_BYTES];

		WorldManifestEntry level = new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 5L, digest.clone());
		WorldManifestEntry raids = new WorldManifestEntry(WorldRoot.WORLD, "data/raids.dat", 5L, digest.clone());

		assertNotEquals(level, raids);
	}

	@Test
	void distinguishesEntriesOfDifferentStoredLengths() {
		byte[] digest = new byte[SyncPackets.HASH_BYTES];

		WorldManifestEntry shorter = new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 5L, digest.clone());
		WorldManifestEntry longer = new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 6L, digest.clone());

		assertNotEquals(shorter, longer);
	}

	@Test
	void distinguishesEntriesOfDifferentStoredHashes() {
		byte[] digest = new byte[SyncPackets.HASH_BYTES];
		byte[] other = new byte[SyncPackets.HASH_BYTES];
		other[0] = 1;

		WorldManifestEntry first = new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 5L, digest);
		WorldManifestEntry second = new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 5L, other);

		assertNotEquals(first, second);
	}

	@Test
	void keepsAnEntryEqualAfterTheSuppliedDigestChanges() {
		byte[] digest = new byte[SyncPackets.HASH_BYTES];
		WorldManifestEntry entry = new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 5L, digest);
		WorldManifestEntry equal = new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 5L, digest.clone());

		digest[0] = 1;

		assertEquals(equal, entry);
		assertEquals(equal.hashCode(), entry.hashCode());
	}

	private Path save() throws IOException {
		Path save = Files.createDirectories(temp.resolve("world"));
		Files.writeString(save.resolve("level.dat"), "level");
		Fixtures.write(save.resolve("data"), "raids.dat", "raids");
		Fixtures.write(save.resolve("datapacks"), "pack.zip", "pack");
		Fixtures.write(save.resolve("players"), "player.dat", "player");
		Fixtures.write(save.resolve("advancements"), "player.json", "advancement");
		Fixtures.write(save.resolve("stats"), "player.json", "stat");
		return save;
	}

	private static void delete(Path directory) throws IOException {
		try (java.util.stream.Stream<Path> paths = Files.walk(directory)) {
			for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
				Files.delete(path);
			}
		}
	}

	private static void append(Path file, String extra) {
		try {
			Files.writeString(file, extra, StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);
		} catch (IOException exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static List<Integer> kinds(WorldManifest manifest) {
		List<Integer> kinds = new ArrayList<>();
		for (WorldManifestEntry entry : manifest.entries()) {
			kinds.add(entry.rootKind());
		}
		return kinds;
	}

	private static List<String> paths(WorldManifest manifest) {
		List<String> paths = new ArrayList<>();
		for (WorldManifestEntry entry : manifest.entries()) {
			paths.add(entry.path());
		}
		return paths;
	}

	@Test
	void aManifestOfNoStoredBytesIsStillAValidManifest() {
		var manifest = new WorldManifest(List.of(), List.of(), 0L);

		assertEquals(0, manifest.entryCount());
		assertEquals(0L, manifest.totalStoredBytes(), "an empty world stores no bytes and is not a negative total");
	}

}
