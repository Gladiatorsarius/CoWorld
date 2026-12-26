package gladiatorsarius.coworld.common.bootstrapdata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import gladiatorsarius.coworld.common.sync.SyncIdentity;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldBootstrapBundleTest {
	private static final String FIRST = "a1111111-1111-4111-8111-111111111111";
	private static final String SECOND = "b2222222-2222-4222-8222-222222222222";
	private static final String STATS = "players/stats/" + SECOND + ".json";
	private static final SyncIdentity ID = new SyncIdentity(UUID.fromString(FIRST), UUID.fromString(SECOND));
	private static final SyncIdentity OTHER = new SyncIdentity(UUID.fromString(SECOND), UUID.fromString(FIRST));
	private static final long LIMIT = 10_000L;
	private static final String SETTINGS = "data/minecraft/world_gen_settings.dat";

	@TempDir Path temporary;

	@BeforeAll
	static void bootstrapVanilla() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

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
		put(world, "datapacks/example/pack.mcmeta", "{\"pack\":{\"description\":\"example\"}}");
		put(world, "datapacks/example/data/example/dimension/testing.json", "dimension");
		put(world, "datapacks/notes/private.txt", "not a directory datapack");
		put(world, "region/r.0.0.mca", "not part of bootstrap");
		put(world, "data/example/private.dat", "not part of bootstrap");
		put(world, "level.dat_old", "not part of bootstrap");
		try (WorldBootstrapBundle source = capture(world)) {
			Path published = apply(source);
			assertEquals(List.of("data/minecraft/game_rules.dat", "data/minecraft/world_gen_settings.dat",
				"datapacks/example/data/example/dimension/testing.json", "datapacks/example/pack.mcmeta",
				"dimensions/minecraft/overworld/data/minecraft/world_border.dat", "level.dat",
				"players/advancements/" + FIRST + ".json", "players/data/" + FIRST + ".dat",
				"players/data/" + SECOND + ".dat", STATS), files(published));
			assertEquals("player two", readMetadata(published.resolve("players/data/" + SECOND + ".dat")));
			assertEquals("statistics", Files.readString(published.resolve(STATS)));
		}
	}

	@Test
	void preservesExactBorderLeavesForSavedAndActiveNestedDimensions() throws IOException {
		Path world = world();
		put(world, "dimensions/minecraft/the_nether/data/minecraft/world_border.dat", "Nether border");
		put(world, "dimensions/example/deep/caves/data/minecraft/world_border.dat", "custom border");
		put(world, "dimensions/example/deep/caves/data/example/private.dat", "not a border");
		try (WorldBootstrapBundle source = WorldBootstrapBundle.capture(world, ID, () -> 42L,
			Set.of("example:deep/caves"), temporary.resolve("bundles"), LIMIT)) {
			Path published = apply(source);
			assertEquals("Nether border", readMetadata(published.resolve(
				"dimensions/minecraft/the_nether/data/minecraft/world_border.dat")));
			assertEquals("custom border", readMetadata(published.resolve(
				"dimensions/example/deep/caves/data/minecraft/world_border.dat")));
			assertFalse(Files.exists(published.resolve("dimensions/example/deep/caves/data/example/private.dat")));
		}
	}

	@Test
	void rejectsADirectoryPackOfferWithoutItsMetadata() {
		assertThrows(IllegalArgumentException.class, () -> new BootstrapManifest(ID, 42L, List.of(entry("level.dat"),
			entry("data/minecraft/world_gen_settings.dat"), entry("datapacks/notes/private.txt"))));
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
	void vanillaSavedDataAndStrictLoaderUseTheSameCurrentSeed() throws IOException {
		Path world = world();
		var registries = VanillaRegistries.createWorldLookup();
		var fixer = DataFixers.getDataFixer();
		var worldGen = WorldBootstrapBundle.loadWorldGenerationStrict(world, registries);
		try (var storage = new SavedDataStorage(world.resolve("data"), fixer, registries)) {
			storage.set(WorldGenSettings.TYPE, worldGen);
		}
		try (var source = capture(world)) {
			Path applied = apply(source);
			try (var storage = new SavedDataStorage(applied.resolve("data"), fixer, registries)) {
				assertEquals(42L, WorldBootstrapBundle.loadWorldGenerationStrict(applied, registries).options().seed());
				assertEquals(42L, storage.get(WorldGenSettings.TYPE).options().seed());
			}
		}
	}

	@Test
	void strictLoadRefusesMissingRegistryLookupsWithACheckedFailure() throws IOException {
		Path world = world();
		var registries = HolderLookup.Provider.create(Stream.empty());
		IOException failure = assertThrows(IOException.class,
			() -> WorldBootstrapBundle.loadWorldGenerationStrict(world, registries));
		assertInstanceOf(IllegalStateException.class, failure.getCause());
	}

	@Test
	void refusesWorldGenerationWithoutASeedOrDimensionsEvenWithMatchingDigest() throws Exception {
		CompoundTag root = new CompoundTag();
		root.put("data", new CompoundTag());
		root.putInt("DataVersion", dataVersion());
		refusesHashMatchingSettings(world(), root);
	}

	@Test
	void refusesUntaggedWorldGenerationBeforeVanillaCouldRunALegacyFixer() throws IOException {
		Path world = world();
		Path file = world.resolve("data/minecraft/world_gen_settings.dat");
		var root = NbtIo.readCompressed(file, NbtAccounter.create(16_384));
		root.remove("DataVersion");
		NbtIo.writeCompressed(root, file);
		assertThrows(IOException.class, () -> capture(world));
		assertThrows(IOException.class, () -> BootstrapLayout.readWorldGeneration(world));
	}

	@Test
	void refusesHashMatchingWorldGenerationFromAnOlderVersion() throws Exception {
		Path world = world();
		var root = NbtIo.readCompressed(world.resolve(SETTINGS), NbtAccounter.create(16_384));
		root.putInt("DataVersion", dataVersion() - 1);
		refusesHashMatchingSettings(world, root);
	}

	private void refusesHashMatchingSettings(Path world, CompoundTag root) throws Exception {
		try (var source = capture(world)) {
			var output = new ByteArrayOutputStream();
			NbtIo.writeCompressed(root, output);
			byte[] bytes = output.toByteArray();
			String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
			var manifest = new BootstrapManifest(ID, 42L, List.of(source.manifest().entries().getLast(),
				new BootstrapManifest.Entry(SETTINGS, bytes.length, hash)));
			Path destination = Files.createDirectory(temporary.resolve("applied"));
			assertThrows(IOException.class, () -> WorldBootstrapBundle.apply(manifest, ID, destination, LIMIT,
				path -> path.equals(SETTINGS) ? new ByteArrayInputStream(bytes) : source.open(path)));
			assertEquals(List.of(), files(destination));
		}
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
			if (name.equals("data/minecraft/world_gen_settings.dat")) {
				rootTag.putInt("DataVersion", dataVersion());
				data.putLong("seed", 42L);
				CompoundTag dimensions = new CompoundTag();
				dimensions.put("minecraft:overworld", noiseDimension("overworld", "overworld", "overworld"));
				dimensions.put("minecraft:the_nether", noiseDimension("the_nether", "nether", "nether"));
				data.put("dimensions", dimensions);
			} else {
				data.putString("fixture", text);
			}
			if (name.equals("level.dat")) data.putInt("DataVersion", dataVersion());
			rootTag.put(name.equals("level.dat") ? "Data" : "data", data);
			NbtIo.writeCompressed(rootTag, path);
		} else {
			Files.writeString(path, text);
		}
	}

	private static int dataVersion() {
		return SharedConstants.getCurrentVersion().dataVersion().version();
	}

	private static CompoundTag noiseDimension(String dimensionType, String settings, String preset) {
		CompoundTag biomes = new CompoundTag();
		biomes.putString("type", "minecraft:multi_noise");
		biomes.putString("preset", "minecraft:" + preset);
		CompoundTag generator = new CompoundTag();
		generator.putString("type", "minecraft:noise");
		generator.putString("settings", "minecraft:" + settings);
		generator.put("biome_source", biomes);
		CompoundTag dimension = new CompoundTag();
		dimension.putString("type", "minecraft:" + dimensionType);
		dimension.put("generator", generator);
		return dimension;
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
