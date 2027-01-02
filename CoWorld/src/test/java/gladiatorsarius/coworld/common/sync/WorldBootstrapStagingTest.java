package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import gladiatorsarius.coworld.common.protocol.SyncPackets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldBootstrapStagingTest {
	private static final SyncIdentity IDENTITY = new SyncIdentity(
		UUID.fromString("a1111111-1111-4111-8111-111111111111"),
		UUID.fromString("b2222222-2222-4222-8222-222222222222"));
	private static final long LIMIT = 1_000_000L;
	private static final int BUFFER_BYTES = 64 * 1024;

	@TempDir
	Path temp;

	@Test
	void publishesEverySelectedWorldFileOfOneGeneration() throws Exception {
		Path save = save();

		try (WorldBootstrapStaging staging = capture(save)) {
			assertEquals(List.of(WorldRoot.WORLD, WorldRoot.WORLD, WorldRoot.DATAPACKS, WorldRoot.PLAYERS,
				WorldRoot.ADVANCEMENTS, WorldRoot.STATISTICS), kinds(staging.manifest()));
			assertEquals(List.of("data/raids.dat", "level.dat", "pack.zip", "player.dat", "player.json",
				"player.json"), paths(staging.manifest()));
			assertEquals(List.of("advancements/player.json", "datapacks/pack.zip", "players/player.dat",
				"statistics/player.json", "world/data/raids.dat", "world/level.dat"), files(staging.root()));
			assertEquals("level", read(staging, 1));
		}
	}

	@Test
	void keepsTheFrozenCopyAfterTheSaveChanges() throws Exception {
		Path save = save();
		try (WorldBootstrapStaging staging = capture(save)) {
			Fixtures.write(save, "level.dat", "later");
			Fixtures.write(save, "players/player.dat", "later player");

			assertEquals("level", read(staging, 1));
			assertEquals("player", read(staging, 3));
			assertEquals("later", Files.readString(save.resolve("level.dat")));
		}
	}

	@Test
	void recordsAnAbsentOptionalRootAndStagesTheRest() throws Exception {
		Path save = save();
		delete(save.resolve("datapacks"));
		delete(save.resolve("advancements"));
		delete(save.resolve("stats"));

		try (WorldBootstrapStaging staging = capture(save)) {
			assertEquals(List.of(WorldRoot.DATAPACKS, WorldRoot.ADVANCEMENTS, WorldRoot.STATISTICS),
				staging.manifest().absentRoots());
			assertEquals(List.of("players/player.dat", "world/data/raids.dat", "world/level.dat"),
				files(staging.root()));
		}
	}

	@Test
	void stagesThePlayerdataSpellingUnderThePlayerKind() throws Exception {
		Path save = save();
		delete(save.resolve("players"));
		Fixtures.write(save, "playerdata/player.dat", "player");

		try (WorldBootstrapStaging staging = capture(save)) {
			assertEquals(List.of("advancements/player.json", "datapacks/pack.zip", "players/player.dat",
				"statistics/player.json", "world/data/raids.dat", "world/level.dat"), files(staging.root()));
			assertEquals("player", read(staging, 3));
		}
	}

	@Test
	void carriesTheAcceptedIdentityAndGeneration() throws Exception {
		try (WorldBootstrapStaging staging = capture(save())) {
			assertEquals(IDENTITY, staging.identity());
			assertEquals(42L, staging.generation());
		}
	}

	@Test
	void rejectsACaptureWithoutItsInputs() throws Exception {
		WorldRoots roots = WorldRoots.forSave(save());

		assertThrows(IllegalArgumentException.class,
			() -> WorldBootstrapStaging.capture(null, IDENTITY, () -> 42L, store(), LIMIT));
		assertThrows(IllegalArgumentException.class,
			() -> WorldBootstrapStaging.capture(roots, null, () -> 42L, store(), LIMIT));
		assertThrows(IllegalArgumentException.class,
			() -> WorldBootstrapStaging.capture(roots, IDENTITY, null, store(), LIMIT));
	}

	@Test
	void rejectsARelativeStore() throws Exception {
		WorldRoots roots = WorldRoots.forSave(save());

		assertThrows(IllegalArgumentException.class,
			() -> WorldBootstrapStaging.capture(roots, IDENTITY, () -> 42L, Path.of("store"), LIMIT));
	}

	@Test
	void rejectsANegativeAllowance() throws Exception {
		WorldRoots roots = WorldRoots.forSave(save());

		assertThrows(IllegalArgumentException.class,
			() -> WorldBootstrapStaging.capture(roots, IDENTITY, () -> 42L, store(), -1L));
	}


	@Test
	void aZeroAllowanceIsRefusedByTheAllowanceRuleNotTheArgumentRule() throws Exception {
		WorldRoots roots = WorldRoots.forSave(save());

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> WorldBootstrapStaging.capture(roots, IDENTITY, () -> 42L, store(), 0L));

		assertEquals(SyncPackets.REJECT_INSUFFICIENT_ALLOWANCE, failure.reason(),
			"a zero allowance is a valid argument that the data does not fit");
	}

	@Test
	void aZeroSaveGenerationIsACompletedOne() throws Exception {
		try (WorldBootstrapStaging staging = WorldBootstrapStaging.capture(
				WorldRoots.forSave(save()), IDENTITY, () -> 0L, store(), LIMIT)) {
			assertEquals(0L, staging.generation(), "generation zero is completed like any other");
		}
	}

	@Test
	void anAllowanceEqualToTheStoredBytesIsEnough() throws Exception {
		Path save = save();
		long bytes = new ManifestBuilder().buildWorld(WorldRoots.forSave(save)).totalStoredBytes();

		try (WorldBootstrapStaging staging = WorldBootstrapStaging.capture(
				WorldRoots.forSave(save), IDENTITY, () -> 42L, store(), bytes)) {
			assertEquals(bytes, staging.manifest().totalStoredBytes(),
				"an allowance exactly equal to the stored bytes is enough");
		}
	}

	/** A capture that fails after its container exists leaves the store as it found it. */
	@Test
	void aFailedCaptureLeavesNothingInTheStore() throws Exception {
		Path save = save();
		Path store = store();

		assertThrows(SyncFailure.class,
			() -> capture(save, store, () -> Fixtures.write(save, "level.dat", "LEVEL")));

		assertTrue(Files.exists(store), "the store was used");
		try (var entries = Files.list(store)) {
			assertEquals(0, entries.count(), "a failed capture leaves no container behind");
		}
	}

	@Test
	void refusesACaptureWithoutACompletedSaveGeneration() throws Exception {
		Path store = store();

		SyncFailure failure = assertThrows(SyncFailure.class, () -> WorldBootstrapStaging.capture(
			WorldRoots.forSave(save()), IDENTITY, () -> -1L, store, LIMIT));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
		assertEmpty(store);
	}

	@Test
	void refusesWhenTheSaveGenerationMovesDuringTheCapture() throws Exception {
		Path store = store();
		AtomicLong generation = new AtomicLong(42L);

		SyncFailure failure = assertThrows(SyncFailure.class, () -> WorldBootstrapStaging.capture(
			WorldRoots.forSave(save()), IDENTITY, generation::getAndIncrement, store, LIMIT));

		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
		assertEmpty(store);
	}

	@Test
	void refusesAFileThatChangedAfterItsManifest() throws Exception {
		Path save = save();
		Path store = store();

		SyncFailure failure = assertThrows(SyncFailure.class, () -> capture(save, store,
			() -> Fixtures.write(save, "level.dat", "LEVE1")));

		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
		assertEmpty(store);
	}

	@Test
	void refusesAnEntryThatAppearedAfterItsManifest() throws Exception {
		Path save = save();
		Path store = store();

		SyncFailure failure = assertThrows(SyncFailure.class, () -> capture(save, store,
			() -> Fixtures.write(save, "stats/extra.json", "extra")));

		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
		assertEmpty(store);
	}

	@Test
	void refusesAnEntryThatVanishedAfterItsManifest() throws Exception {
		Path save = save();
		Path store = store();

		SyncFailure failure = assertThrows(SyncFailure.class, () -> capture(save, store,
			() -> Files.delete(save.resolve("stats/player.json"))));

		assertEquals(SyncPackets.REJECT_REVISION_CHANGED, failure.reason());
		assertEmpty(store);
	}

	@Test
	void refusesAStoreInsideTheLiveSave() throws Exception {
		Path save = save();
		Path store = save.resolve("bootstrap");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> WorldBootstrapStaging.capture(WorldRoots.forSave(save), IDENTITY, () -> 42L, store, LIMIT));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
		assertFalse(Files.exists(store));
	}

	@Test
	void refusesAnAllowanceBelowTheBootstrapBytes() throws Exception {
		Path store = store();

		SyncFailure failure = assertThrows(SyncFailure.class, () -> WorldBootstrapStaging.capture(
			WorldRoots.forSave(save()), IDENTITY, () -> 42L, store, 1L));

		assertEquals(SyncPackets.REJECT_INSUFFICIENT_ALLOWANCE, failure.reason());
		assertEmpty(store);
	}

	@Test
	void refusesAStoreBelowASymlinkedDirectory() throws Exception {
		Path save = save();
		Path outside = Files.createDirectory(temp.resolve("outside"));
		Files.createSymbolicLink(temp.resolve("link"), outside);
		Path store = temp.resolve("link").resolve("store");

		assertThrows(IOException.class, () -> WorldBootstrapStaging.capture(
			WorldRoots.forSave(save), IDENTITY, () -> 42L, store, LIMIT));
		assertFalse(Files.exists(outside.resolve("store")));
	}

	@Test
	void rejectsAnEntryIndexOutsideTheManifest() throws Exception {
		try (WorldBootstrapStaging staging = capture(save())) {
			int count = staging.manifest().entryCount();

			assertThrows(IllegalArgumentException.class, () -> staging.open(-1));
			assertThrows(IllegalArgumentException.class, () -> staging.open(count));
		}
	}

	@Test
	void refusesToReadAfterClose() throws Exception {
		WorldBootstrapStaging staging = capture(save());
		staging.close();

		assertThrows(IOException.class, () -> staging.open(0));
	}

	@Test
	void removesItsPrivateCopyOnClose() throws Exception {
		Path store = store();
		WorldBootstrapStaging staging = capture(save(), store, () -> { });
		assertTrue(Files.isDirectory(staging.root()));

		staging.close();

		assertFalse(Files.exists(staging.root()));
		assertEmpty(store);
	}

	@Test
	void refusesASourceFileReplacedByASymlinkAfterItsManifest() throws Exception {
		Path save = save();
		Path store = store();
		Path target = Files.writeString(temp.resolve("outside.dat"), "level");

		SyncFailure failure = assertThrows(SyncFailure.class, () -> capture(save, store, () -> {
			Files.delete(save.resolve("level.dat"));
			Files.createSymbolicLink(save.resolve("level.dat"), target);
		}));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
		assertEmpty(store);
	}

	@Test
	void refusesAStagedCopyWhoseBytesDifferFromItsManifest() throws Exception {
		try (WorldBootstrapStaging staging = capture(save())) {
			Fixtures.write(staging.root().resolve("world"), "level.dat", "LEVE1");

			SyncFailure failure = assertThrows(SyncFailure.class,
				() -> WorldBootstrapStaging.verifyCopy(staging.root(), staging.manifest(), new byte[BUFFER_BYTES]));

			assertEquals(SyncPackets.REJECT_HASH_MISMATCH, failure.reason());
		}
	}

	@Test
	void refusesAStagedCopyThatIsMissingAnEntry() throws Exception {
		try (WorldBootstrapStaging staging = capture(save())) {
			Files.delete(staging.root().resolve("world").resolve("level.dat"));

			SyncFailure failure = assertThrows(SyncFailure.class,
				() -> WorldBootstrapStaging.verifyCopy(staging.root(), staging.manifest(), new byte[BUFFER_BYTES]));

			assertEquals(SyncPackets.REJECT_WRITE_FAILURE, failure.reason());
		}
	}

	@Test
	void refusesAStagedCopyWithAnUnexpectedFile() throws Exception {
		try (WorldBootstrapStaging staging = capture(save())) {
			Fixtures.write(staging.root(), "extra.dat", "extra");

			SyncFailure failure = assertThrows(SyncFailure.class,
				() -> WorldBootstrapStaging.verifyCopy(staging.root(), staging.manifest(), new byte[BUFFER_BYTES]));

			assertEquals(SyncPackets.REJECT_WRITE_FAILURE, failure.reason());
		}
	}

	@Test
	void refusesToOpenATruncatedPublishedFile() throws Exception {
		try (WorldBootstrapStaging staging = capture(save())) {
			Fixtures.write(staging.root().resolve("world"), "level.dat", "leve");

			assertThrows(IOException.class, () -> staging.open(1));
		}
	}

	@Test
	void opensAPublishedFileOfTheRecordedLengthWithoutRehashingIt() throws Exception {
		try (WorldBootstrapStaging staging = capture(save())) {
			Fixtures.write(staging.root().resolve("world"), "level.dat", "LEVE1");

			assertEquals("LEVE1", read(staging, 1));
		}
	}

	private Path save() throws IOException {
		Path save = Files.createDirectories(temp.resolve("world"));
		Fixtures.write(save, "level.dat", "level");
		Fixtures.write(save, "data/raids.dat", "raids");
		Fixtures.write(save, "datapacks/pack.zip", "pack");
		Fixtures.write(save, "players/player.dat", "player");
		Fixtures.write(save, "advancements/player.json", "advancement");
		Fixtures.write(save, "stats/player.json", "stat");
		return save;
	}

	private Path store() {
		return temp.resolve("store");
	}

	private WorldBootstrapStaging capture(Path save) throws IOException, SyncFailure {
		return WorldBootstrapStaging.capture(WorldRoots.forSave(save), IDENTITY, () -> 42L, store(), LIMIT);
	}

	private WorldBootstrapStaging capture(Path save, Path store,
			WorldBootstrapStaging.AfterManifest afterManifest)
		throws IOException, SyncFailure {
		return WorldBootstrapStaging.capture(WorldRoots.forSave(save), IDENTITY, () -> 42L, store, LIMIT,
			afterManifest);
	}

	private static String read(WorldBootstrapStaging staging, int entryIndex) throws IOException {
		try (InputStream input = staging.open(entryIndex)) {
			return new String(input.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private static List<String> files(Path root) throws IOException {
		if (Files.notExists(root)) {
			return List.of();
		}
		try (Stream<Path> paths = Files.walk(root)) {
			return paths.filter(Files::isRegularFile).map(root::relativize)
				.map(path -> path.toString().replace('\\', '/')).sorted().toList();
		}
	}

	private static void assertEmpty(Path root) throws IOException {
		assertEquals(List.of(), files(root));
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

	private static void delete(Path directory) throws IOException {
		try (Stream<Path> paths = Files.walk(directory)) {
			for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
				Files.delete(path);
			}
		}
	}
}
