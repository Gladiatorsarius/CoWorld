package gladiatorsarius.coworld.common.bootstrapdata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import gladiatorsarius.coworld.common.sync.SyncIdentity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldBootstrapBundleTest {
	private static final String FIRST = "a1111111-1111-4111-8111-111111111111";
	private static final String SECOND = "b2222222-2222-4222-8222-222222222222";
	private static final String STATS = "players/stats/" + SECOND + ".json";
	private static final SyncIdentity ID = new SyncIdentity(UUID.fromString(FIRST), UUID.fromString(SECOND));
	private static final SyncIdentity OTHER = new SyncIdentity(UUID.fromString(SECOND), UUID.fromString(FIRST));
	private static final long LIMIT = 10_000L;

	@TempDir Path temporary;

	@Test
	void publishesExactBootstrapFilesForAllPlayers() throws IOException {
		Path world = world();
		put(world, "data/minecraft/game_rules.dat", "rules");
		put(world, "data/minecraft/world_gen_settings.dat", "generator");
		put(world, "dimensions/minecraft/overworld/data/minecraft/world_border.dat", "border");
		put(world, "players/data/" + FIRST + ".dat", "player one");
		put(world, "players/data/" + SECOND + ".dat", "player two");
		put(world, "players/advancements/" + FIRST + ".json", "advancements");
		put(world, STATS, "statistics");
		put(world, "datapacks/example/data/example/dimension/testing.json", "dimension");
		put(world, "region/r.0.0.mca", "not part of bootstrap");
		put(world, "data/example/private.dat", "not part of bootstrap");
		put(world, "level.dat_old", "not part of bootstrap");
		try (WorldBootstrapBundle source = capture(world)) {
			Path published = apply(source);
			assertEquals(List.of("data/minecraft/game_rules.dat", "data/minecraft/world_gen_settings.dat",
				"datapacks/example/data/example/dimension/testing.json",
				"dimensions/minecraft/overworld/data/minecraft/world_border.dat", "level.dat",
				"players/advancements/" + FIRST + ".json", "players/data/" + FIRST + ".dat",
				"players/data/" + SECOND + ".dat", STATS), files(published));
			assertEquals("player two", readMetadata(published.resolve("players/data/" + SECOND + ".dat")));
			assertEquals("statistics", Files.readString(published.resolve(STATS)));
		}
	}

	@Test
	void keepsOneFrozenRevisionAfterTheSourceMovesOn() throws IOException {
		Path world = world();
		put(world, STATS, "before");
		try (WorldBootstrapBundle source = capture(world)) {
			put(world, "level.dat", "later level");
			put(world, STATS, "later statistics");
			Path published = apply(source);
			assertEquals(42L, source.manifest().generation());
			assertEquals("level", readMetadata(published.resolve("level.dat")));
			assertEquals("before", Files.readString(published.resolve(STATS)));
		}
	}

	@Test
	void refusesWhenTheSourceLeavesItsCompletedSaveGeneration() throws IOException {
		Path world = world();
		AtomicLong generation = new AtomicLong(42L);
		Path bundles = Files.createDirectory(temporary.resolve("bundles"));
		assertThrows(IOException.class, () -> WorldBootstrapBundle.capture(
			world, ID, generation::getAndIncrement, bundles, LIMIT));
		assertEquals(List.of(), files(bundles));
	}

	@Test
	void requiresLevelMetadata() throws IOException {
		Path world = world();
		Files.delete(world.resolve("level.dat"));
		assertThrows(IOException.class, () -> capture(world));
	}

	@Test
	void refusesMissingWorldGenInsteadOfLettingVanillaChooseADifferentSeed() throws IOException {
		Path world = world();
		Files.delete(world.resolve("data/minecraft/world_gen_settings.dat"));
		assertThrows(IOException.class, () -> capture(world));
	}

	@Test
	void refusesMalformedCoreMetadataEvenWhenItCanBeHashed() throws IOException {
		Path world = world();
		Files.writeString(world.resolve("level.dat"), "not an NBT save");
		assertThrows(IOException.class, () -> capture(world));
	}

	@Test
	void refusesAForeignIdentityBeforeOpeningAnySeparatelyProvidedBytes() throws IOException {
		try (WorldBootstrapBundle source = capture(world())) {
			Path destination = Files.createDirectory(temporary.resolve("applied"));
			assertThrows(IOException.class, () -> WorldBootstrapBundle.apply(source.manifest(), OTHER, destination,
				LIMIT, path -> { throw new AssertionError("opened data before verifying identity"); }));
			assertEquals(List.of(), files(destination));
		}
	}

	@Test
	void refusesTruncatedSecondEntryWithoutTouchingOlderPublication() throws IOException {
		Path world = world();
		put(world, STATS, "statistics");
		try (WorldBootstrapBundle source = capture(world)) {
			Path existing = apply(source);
			Path destination = existing.getParent().getParent();
			assertThrows(IOException.class, () -> WorldBootstrapBundle.apply(source.manifest(), ID, destination,
				LIMIT, path -> path.equals(STATS) ? bytes("short") : source.open(path)));
			assertEquals("statistics", Files.readString(existing.resolve(STATS)));
			assertEquals(3, files(destination).size());
		}
	}

	@Test
	void refusesBitDifferentOrExtraData() throws IOException {
		Path world = world();
		put(world, STATS, "statistics");
		try (WorldBootstrapBundle source = capture(world)) {
			Path destination = Files.createDirectory(temporary.resolve("applied"));
			assertThrows(IOException.class, () -> WorldBootstrapBundle.apply(source.manifest(), ID, destination,
				LIMIT, path -> path.equals(STATS) ? bytes("STATISTICS") : source.open(path)));
			assertThrows(IOException.class, () -> WorldBootstrapBundle.apply(source.manifest(), ID, destination,
				LIMIT, path -> path.equals(STATS) ? bytes("statistics!") : source.open(path)));
			assertEquals(List.of(), files(destination));
		}
	}

	@Test
	void rejectsOutOfScopePathsAndDirectoryAliasesBeforeWriting() {
		assertThrows(IllegalArgumentException.class, () -> entry("datapacks/../server.properties"));
		assertThrows(IllegalArgumentException.class, () -> entry("datapacks/pack/COM1.zip"));
		assertThrows(IllegalArgumentException.class, () -> entry("data/example/private.dat"));
		assertThrows(IllegalArgumentException.class, () -> entry("players/stats/notes.json"));
		assertThrows(IllegalArgumentException.class, () -> new BootstrapManifest(ID, 42L,
			List.of(entry("level.dat"), entry("data/minecraft/world_gen_settings.dat"),
				entry("datapacks/Pack/a.txt"), entry("datapacks/pack/b.txt"))));
		assertThrows(IllegalArgumentException.class, () -> new BootstrapManifest(ID, 42L,
			List.of(entry("level.dat"), entry("data/minecraft/world_gen_settings.dat"),
				entry("datapacks/pack.zip"), entry("datapacks/pack.zip/a.txt"))));
	}

	@Test
	void rejectsASymlinkAtAnInScopeDirectory() throws IOException {
		Path world = world();
		Path outside = Files.createDirectory(temporary.resolve("outside"));
		Files.createSymbolicLink(world.resolve("players"), outside);
		assertThrows(IOException.class, () -> capture(world));
	}

	@Test
	void checksAllowanceAndNeverStagesInsideTheLiveSave() throws IOException {
		Path world = world();
		Path bundles = Files.createDirectory(temporary.resolve("bundles"));
		assertThrows(IOException.class, () -> WorldBootstrapBundle.capture(world, ID, () -> 42L, bundles, 4L));
		assertThrows(IOException.class, () -> WorldBootstrapBundle.capture(world, ID, () -> 42L, world, LIMIT));
		assertEquals(List.of(), files(bundles));
		assertFalse(Files.exists(world.resolve("ready")));
		assertTrue(Files.exists(world.resolve("level.dat")));
	}

	private Path world() throws IOException {
		Path path = Files.createDirectory(temporary.resolve("world"));
		put(path, "level.dat", "level");
		put(path, "data/minecraft/world_gen_settings.dat", "generator");
		return path;
	}

	private WorldBootstrapBundle capture(Path world) throws IOException {
		return WorldBootstrapBundle.capture(world, ID, () -> 42L, temporary.resolve("bundles"), LIMIT);
	}

	private Path apply(WorldBootstrapBundle source) throws IOException {
		return WorldBootstrapBundle.apply(source.manifest(), ID, temporary.resolve("applied"), LIMIT, source::open);
	}

	private static BootstrapManifest.Entry entry(String path) {
		return new BootstrapManifest.Entry(path, 1L, "00".repeat(32));
	}

	private static ByteArrayInputStream bytes(String text) {
		return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
	}

	private static void put(Path root, String name, String text) throws IOException {
		Path path = root.resolve(name);
		Files.createDirectories(path.getParent());
		if (name.endsWith(".dat")) {
			CompoundTag rootTag = new CompoundTag();
			CompoundTag data = new CompoundTag();
			data.putString("fixture", text);
			rootTag.put(name.equals("level.dat") ? "Data" : "data", data);
			NbtIo.writeCompressed(rootTag, path);
		} else {
			Files.writeString(path, text);
		}
	}

	private static String readMetadata(Path path) throws IOException {
		String key = path.getFileName().toString().equals("level.dat") ? "Data" : "data";
		return NbtIo.readCompressed(path, NbtAccounter.create(4096))
			.getCompoundOrEmpty(key).getStringOr("fixture", "");
	}

	private static List<String> files(Path root) throws IOException {
		try (var paths = Files.walk(root)) {
			return paths.filter(Files::isRegularFile).map(root::relativize)
				.map(path -> path.toString().replace('\\', '/')).sorted().toList();
		}
	}
}
