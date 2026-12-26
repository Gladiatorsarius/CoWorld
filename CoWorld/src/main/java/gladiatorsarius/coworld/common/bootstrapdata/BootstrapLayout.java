package gladiatorsarius.coworld.common.bootstrapdata;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtAccounterException;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.ReportedNbtException;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Vanilla 26.3 bootstrap inputs, never region files, backups, locks, or mod databases. */
final class BootstrapLayout {
	private static final Pattern UUID = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
	private static final Map<String, String> PLAYER_DIRS = Map.of(
		"players/data", ".dat", "players/advancements", ".json", "players/stats", ".json");
	private static final Set<String> LEGACY = Set.of("playerdata", "advancements", "stats");
	static final String WORLD_GEN = "data/minecraft/world_gen_settings.dat";
	private static final String BORDER = "/data/minecraft/world_border.dat";
	private static final Pattern DIMENSION = Pattern.compile("([a-z0-9_.-]+):([a-z0-9_.-]+(?:/[a-z0-9_.-]+)*)");
	private static final Pattern BORDER_PATH = Pattern.compile("dimensions/[a-z0-9_.-]+(?:/[a-z0-9_.-]+)+"
		+ "/data/minecraft/world_border\\.dat");
	static final Set<String> REQUIRED = Set.of("level.dat", WORLD_GEN);
	private static final Set<String> OPTIONAL = Set.of("data/minecraft/game_rules.dat",
		"data/minecraft/world_clocks.dat", "data/minecraft/weather.dat");

	private BootstrapLayout() {
	}

	static void validateFile(String path) {
		validatePath(path);
		if (REQUIRED.contains(path) || OPTIONAL.contains(path) || BORDER_PATH.matcher(path).matches()) return;
		int slash = path.lastIndexOf('/');
		if (slash >= 0 && playerFile(path.substring(slash + 1), PLAYER_DIRS.get(path.substring(0, slash)))) return;
		if (path.startsWith("datapacks/") && (slash > "datapacks".length() || path.endsWith(".zip"))) return;
		throw new IllegalArgumentException("file is not part of the world bootstrap layout");
	}

	private static void validatePath(String path) {
		CoWorldPackets.validateManifestPath(path);
		String[] segments = path.split("/");
		if (segments.length > 66) throw new IllegalArgumentException("world bootstrap path is too deep");
		for (String segment : segments) {
			String normalized = Normalizer.normalize(segment, Normalizer.Form.NFKC);
			if (normalized.indexOf('/') >= 0 || normalized.codePoints().anyMatch(code ->
				Character.isISOControl(code) || Character.getType(code) == Character.SURROGATE)) {
				throw new IllegalArgumentException("unsafe world bootstrap path component");
			}
			CoWorldPackets.validateManifestPath(normalized);
		}
	}

	private static boolean playerFile(String filename, String extension) {
		return extension != null && filename.endsWith(extension)
			&& UUID.matcher(filename.substring(0, filename.length() - extension.length())).matches();
	}

	static Map<String, BasicFileAttributes> scan(Path world, Set<String> dimensions) throws IOException {
		requirePlainAncestors(world);
		Map<String, BasicFileAttributes> files = new TreeMap<>();
		var budget = new ScanBudget();
		try {
			for (String dir : LEGACY) {
				if (!Files.notExists(world.resolve(dir), LinkOption.NOFOLLOW_LINKS)) {
					throw new IOException("unsupported legacy player save layout; finish vanilla migration first");
				}
			}
			for (String name : REQUIRED) {
				Path file = world.resolve(name);
				requirePlainAncestors(file.getParent());
				add(files, name, file);
			}
			var optional = new HashSet<>(OPTIONAL);
			for (String dimension : dimensions) optional.add(borderPath(dimension));
			for (String name : optional) {
				Path file = world.resolve(name);
				requirePlainAncestors(file.getParent());
				if (!Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) {
					add(files, name, file);
				}
			}
			for (var directory : PLAYER_DIRS.entrySet()) {
				Path dir = world.resolve(directory.getKey());
				requirePlainAncestors(dir);
				if (Files.notExists(dir, LinkOption.NOFOLLOW_LINKS)) continue;
				try (var stream = Files.newDirectoryStream(dir)) {
					for (Path child : stream) {
						budget.visit();
						String name = child.getFileName().toString();
						if (playerFile(name, directory.getValue())) add(files, directory.getKey() + '/' + name, child);
					}
				}
			}
			Path packs = world.resolve("datapacks");
			if (!Files.notExists(packs, LinkOption.NOFOLLOW_LINKS)) scanPacks(files, packs, "datapacks", 0, budget);
		} catch (IllegalArgumentException invalidPath) {
			throw new IOException("unsafe world bootstrap source path", invalidPath);
		}
		return files;
	}

	private static void scanPacks(Map<String, BasicFileAttributes> files, Path dir, String relative, int depth, ScanBudget budget)
		throws IOException {
		if (depth > 64) throw new IOException("world datapack directory is too deep");
		requirePlainDirectory(dir);
		try (var stream = Files.newDirectoryStream(dir)) {
			for (Path child : stream) {
				budget.visit();
				String name = relative + '/' + child.getFileName();
				validatePath(name);
				var attributes = Files.readAttributes(child, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
				if (attributes.isDirectory()) {
					if (depth != 0 || hasPackMetadata(child)) scanPacks(files, child, name, depth + 1, budget);
				} else if (depth != 0 || name.endsWith(".zip") || attributes.isSymbolicLink()) {
					add(files, name, attributes);
				}
			}
		}
	}

	private static boolean hasPackMetadata(Path directory) throws IOException {
		Path metadata = directory.resolve("pack.mcmeta");
		if (Files.notExists(metadata, LinkOption.NOFOLLOW_LINKS)) return false;
		if (!Files.isRegularFile(metadata, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("directory datapack metadata is not a plain file");
		}
		return true;
	}

	private static final class ScanBudget {
		private int remaining = 2 * BootstrapManifest.MAX_ENTRIES;

		void visit() throws IOException {
			if (--remaining < 0) throw new IOException("world bootstrap scan visits too many entries");
		}
	}

	private static void add(Map<String, BasicFileAttributes> files, String name, Path file) throws IOException {
		add(files, name, Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS));
	}

	private static void add(Map<String, BasicFileAttributes> files, String name, BasicFileAttributes attrs)
		throws IOException {
		validateFile(name);
		if (!attrs.isRegularFile() || files.size() == BootstrapManifest.MAX_ENTRIES) {
			throw new IOException("non-regular file or too many files in world bootstrap source");
		}
		files.put(name, attrs);
	}

	static String borderPath(String dimension) {
		var components = DIMENSION.matcher(dimension);
		if (!components.matches()) throw new IllegalArgumentException("invalid dimension identifier");
		String path = "dimensions/" + components.group(1) + '/' + components.group(2) + BORDER;
		validateFile(path);
		return path;
	}

	static Set<String> readDimensions(Path tree) throws IOException {
		var settings = readWorldGeneration(tree);
		var dimensions = settings.getCompound("dimensions")
			.orElseThrow(() -> new IOException("world generation is missing its dimensions"));
		if (!(settings.get("seed") instanceof LongTag) || !dimensions.contains("minecraft:overworld")) {
			throw new IOException("world generation is missing its seed or Overworld");
		}
		for (String id : dimensions.keySet()) {
			try {
				borderPath(id);
			} catch (IllegalArgumentException invalid) {
				throw new IOException("world generation contains an unsupported dimension path", invalid);
			}
			var stem = dimensions.getCompound(id).orElseThrow(() -> new IOException("invalid world dimension"));
			var type = stem.get("type");
			var generator = stem.getCompound("generator")
				.orElseThrow(() -> new IOException("world dimension is missing its generator"));
			String generatorType = generator.getStringOr("type", "");
			if (!referenceOrInline(type) || generatorType.isEmpty()) {
				throw new IOException("world dimension is missing its type or generator type");
			}
			if (generatorType.equals("minecraft:noise") && (!referenceOrInline(generator.get("settings"))
				|| generator.getCompoundOrEmpty("biome_source").getStringOr("type", "").isEmpty())) {
				throw new IOException("noise generator is missing its settings or biome source");
			}
			if (generatorType.equals("minecraft:flat") && generator.getCompound("settings").isEmpty()) {
				throw new IOException("flat generator is missing its settings");
			}
		}
		return Set.copyOf(dimensions.keySet());
	}

	private static boolean referenceOrInline(Tag value) {
		return value instanceof CompoundTag || value instanceof StringTag text && !text.value().isEmpty();
	}

	static CompoundTag readWorldGeneration(Path tree) throws IOException {
		var root = readRoot(tree.resolve(WORLD_GEN));
		// Vanilla's SavedDataStorage runs datafix using this outer tag. Refusing other versions
		// keeps the strict codec and vanilla's read of the same copy on an identical input.
		requireCurrentDataVersion(root);
		return requiredCompound(root, "data");
	}

	static Set<String> validateRequiredMetadata(Path tree) throws IOException {
		var level = requiredCompound(readRoot(tree.resolve("level.dat")), "Data");
		requireCurrentDataVersion(level);
		return readDimensions(tree);
	}

	private static void requireCurrentDataVersion(CompoundTag data) throws IOException {
		if (!(data.get("DataVersion") instanceof IntTag version)
			|| version.value() != SharedConstants.getCurrentVersion().dataVersion().version()) {
			throw new IOException("required world bootstrap metadata is not saved at the current data version");
		}
	}

	private static CompoundTag requiredCompound(CompoundTag root, String key) throws IOException {
		return root.getCompound(key).orElseThrow(() -> new IOException("invalid required world bootstrap metadata"));
	}

	private static CompoundTag readRoot(Path file) throws IOException {
		requirePlainAncestors(file.getParent());
		if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("required world bootstrap metadata is missing or not a plain file");
		}
		try (var stream = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS);
			 var input = new DataInputStream(new GZIPInputStream(stream))) {
			var tag = NbtIo.read(input, NbtAccounter.create(16L * 1024 * 1024));
			if (input.read() != -1) throw new IOException("required world bootstrap metadata has trailing data");
			return tag;
		} catch (NbtAccounterException | ReportedNbtException invalid) {
			throw new IOException("invalid or oversized required world bootstrap metadata", invalid);
		}
	}

	static void requirePlainAncestors(Path dir) throws IOException {
		for (Path component = dir; component != null; component = component.getParent()) {
			if (!Files.notExists(component, LinkOption.NOFOLLOW_LINKS)) requirePlainDirectory(component);
		}
	}

	private static void requirePlainDirectory(Path dir) throws IOException {
		if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("world bootstrap path component is not a plain directory");
		}
	}
}
