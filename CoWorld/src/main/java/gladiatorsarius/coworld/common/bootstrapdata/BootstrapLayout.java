package gladiatorsarius.coworld.common.bootstrapdata;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.Normalizer;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtAccounterException;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.ReportedNbtException;

/** Vanilla 26.3 bootstrap inputs, never region files, backups, locks, or mod databases. */
final class BootstrapLayout {
	private static final Pattern UUID = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
	private static final Map<String, String> PLAYER_DIRS = Map.of(
		"players/data", ".dat", "players/advancements", ".json", "players/stats", ".json");
	private static final Set<String> LEGACY = Set.of("playerdata", "advancements", "stats");
	static final Set<String> REQUIRED = Set.of("level.dat", "data/minecraft/world_gen_settings.dat");
	private static final Set<String> OPTIONAL = Set.of("data/minecraft/game_rules.dat",
		"data/minecraft/world_clocks.dat", "data/minecraft/weather.dat",
		"dimensions/minecraft/overworld/data/minecraft/world_border.dat");

	private BootstrapLayout() {
	}

	static void validateFile(String path) {
		validatePath(path);
		if (REQUIRED.contains(path) || OPTIONAL.contains(path)) return;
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

	static Map<String, BasicFileAttributes> scan(Path world) throws IOException {
		requirePlainAncestors(world);
		Map<String, BasicFileAttributes> files = new TreeMap<>();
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
			for (String name : OPTIONAL) {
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
						String name = child.getFileName().toString();
						if (playerFile(name, directory.getValue())) add(files, directory.getKey() + '/' + name, child);
					}
				}
			}
			Path packs = world.resolve("datapacks");
			if (!Files.notExists(packs, LinkOption.NOFOLLOW_LINKS)) scanPacks(files, packs, "datapacks", 0);
		} catch (IllegalArgumentException invalidPath) {
			throw new IOException("unsafe world bootstrap source path", invalidPath);
		}
		return files;
	}

	private static void scanPacks(Map<String, BasicFileAttributes> files, Path dir, String relative, int depth)
		throws IOException {
		if (depth > 64) throw new IOException("world datapack directory is too deep");
		requirePlainDirectory(dir);
		try (var stream = Files.newDirectoryStream(dir)) {
			for (Path child : stream) {
				String name = relative + '/' + child.getFileName();
				validatePath(name);
				var attributes = Files.readAttributes(child, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
				if (attributes.isDirectory()) {
					scanPacks(files, child, name, depth + 1);
				} else if (depth != 0 || name.endsWith(".zip")) {
					add(files, name, attributes);
				} else if (!attributes.isRegularFile()) {
					throw new IOException("non-regular file in world datapacks");
				}
			}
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

	static void validateRequiredMetadata(Path tree) throws IOException {
		for (String name : REQUIRED) {
			try (var file = Files.newInputStream(tree.resolve(name), LinkOption.NOFOLLOW_LINKS);
				 var input = new DataInputStream(new GZIPInputStream(file))) {
				var tag = NbtIo.read(input, NbtAccounter.create(16L * 1024 * 1024));
				String dataKey = name.equals("level.dat") ? "Data" : "data";
				if (tag.getCompound(dataKey).isEmpty() || input.read() != -1) {
					throw new IOException("invalid required world bootstrap metadata");
				}
			} catch (NbtAccounterException | ReportedNbtException invalid) {
				throw new IOException("invalid or oversized required world bootstrap metadata", invalid);
			}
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
