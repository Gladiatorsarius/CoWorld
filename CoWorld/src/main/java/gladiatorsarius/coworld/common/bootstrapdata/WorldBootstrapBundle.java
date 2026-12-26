package gladiatorsarius.coworld.common.bootstrapdata;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import gladiatorsarius.coworld.common.sync.SyncIdentity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.levelgen.WorldGenSettings;

/** One private, byte-exact copy of the mandatory world bootstrap files. No game runtime is started. */
public final class WorldBootstrapBundle implements AutoCloseable {
	private static final int BUFFER_BYTES = 64 * 1024;
	private final BootstrapManifest manifest;
	private final Path ready;

	private WorldBootstrapBundle(BootstrapManifest manifest, Path ready) {
		this.manifest = manifest;
		this.ready = ready;
	}

	@FunctionalInterface
	public interface EntrySource {
		/** Opens exactly the offered file, with EOF at its declared end. The apply operation closes the stream. */
		InputStream open(String relativePath) throws IOException;
	}

	@FunctionalInterface
	public interface SaveBoundary {
		/** Returns the current completed save generation, or a negative value while any save is in progress. */
		long generation() throws IOException;
	}

	/**
	 * The caller owns the save boundary: capture a quiescent save or a frozen export, never an
	 * uncoordinated live directory. The generation must invalidate before any selected bytes or
	 * entries can change and cannot be reused. The two inventories are an additional change check,
	 * not a substitute for that boundary. The bundle root is dedicated, private and outside the save.
	 */
	public static WorldBootstrapBundle capture(Path world, SyncIdentity identity, SaveBoundary boundary,
		Path bundleRoot, long allowanceBytes) throws IOException {
		return capture(world, identity, boundary, Set.of(), bundleRoot, allowanceBytes);
	}

	/** In addition to saved dimensions, include the supplied active registry dimensions. */
	public static WorldBootstrapBundle capture(Path world, SyncIdentity identity, SaveBoundary boundary,
		Set<String> loadedDimensions, Path bundleRoot, long allowanceBytes) throws IOException {
		world = world.toAbsolutePath().normalize();
		bundleRoot = bundleRoot.toAbsolutePath().normalize();
		if (bundleRoot.startsWith(world)) throw new IOException("cannot stage a bundle in the live world");
		long generation = boundary.generation();
		if (generation < 0) throw new IOException("world bootstrap source is not at a completed save");
		var savedDimensions = BootstrapLayout.readDimensions(world);
		var dimensions = new HashSet<>(loadedDimensions);
		dimensions.addAll(savedDimensions);
		if (dimensions.size() > BootstrapManifest.MAX_ENTRIES) throw new IOException("too many world dimensions");
		var before = BootstrapLayout.scan(world, dimensions);
		long remaining = allowanceBytes;
		for (var file : before.values()) remaining = reserve(remaining, file.size());
		byte[] buffer = new byte[BUFFER_BYTES];
		var entries = new ArrayList<BootstrapManifest.Entry>(before.size());
		try (var stage = new Stage(bundleRoot, allowanceBytes - remaining)) {
			var checkedParents = new HashSet<Path>();
			for (var file : before.entrySet()) {
				String name = file.getKey();
				long length = file.getValue().size();
				Path input = world.resolve(name);
				if (checkedParents.add(input.getParent())) BootstrapLayout.requirePlainAncestors(input.getParent());
				try (var stream = Files.newInputStream(input, LinkOption.NOFOLLOW_LINKS)) {
					String hash = copy(stream, stage.pending.resolve(name), length, buffer);
					entries.add(new BootstrapManifest.Entry(name, length, hash));
				}
			}
			var manifest = new BootstrapManifest(identity, generation, entries);
			if (!BootstrapLayout.validateRequiredMetadata(stage.pending).equals(savedDimensions)
				|| !unchanged(before, BootstrapLayout.scan(world, dimensions)) || boundary.generation() != generation) {
				throw new IOException("world bootstrap save changed during capture");
			}
			return new WorldBootstrapBundle(manifest, stage.publish());
		} catch (IllegalArgumentException invalidSource) {
			throw new IOException("invalid world bootstrap source", invalidSource);
		}
	}

	public BootstrapManifest manifest() {
		return manifest;
	}

	/** Read-only stream over the captured copy. Keep the bundle alive until all opened streams close. */
	public InputStream open(String relativePath) throws IOException {
		BootstrapLayout.validateFile(relativePath);
		int low = 0;
		int high = manifest.entries().size() - 1;
		while (low <= high) {
			int mid = (low + high) >>> 1;
			int order = manifest.entries().get(mid).path().compareTo(relativePath);
			if (order == 0) return Files.newInputStream(ready.resolve(relativePath), LinkOption.NOFOLLOW_LINKS);
			if (order < 0) low = mid + 1;
			else high = mid - 1;
		}
		throw new IOException("world bootstrap file is not in the frozen offer");
	}

	/**
	 * Apply an offer for the caller's current attempt to a dedicated private store. The caller
	 * reserves allowance across cache writers and checks that the attempt is current at use.
	 * Returns a fresh verified tree, never overlays a previous publication or a live save, and
	 * never returns a staging path. No room check, input bytes, or path can authorize world startup.
	 */
	public static Path apply(BootstrapManifest manifest, SyncIdentity expectedIdentity, Path store,
		long allowanceBytes, EntrySource source) throws IOException {
		if (!manifest.identity().equals(expectedIdentity)) throw new IOException("world bootstrap identity differs");
		long remaining = allowanceBytes;
		for (var entry : manifest.entries()) remaining = reserve(remaining, entry.bytes());
		byte[] buffer = new byte[BUFFER_BYTES];
		try (var stage = new Stage(store.toAbsolutePath().normalize(), allowanceBytes - remaining)) {
			for (var entry : manifest.entries()) {
				try (var stream = source.open(entry.path())) {
					String hash = copy(stream, stage.pending.resolve(entry.path()), entry.bytes(), buffer);
					if (!hash.equals(entry.sha256())) throw new IOException("world bootstrap entry digest differs");
				}
			}
			BootstrapLayout.validateRequiredMetadata(stage.pending);
			return stage.publish();
		}
	}

	/**
	 * The future boot flow must call this with the selected runtime and datapack registries before
	 * opening the world. Unlike vanilla's world-open helper, this never substitutes default settings
	 * or a new seed on a registry, codec or world generation error.
	 */
	public static WorldGenSettings loadWorldGenerationStrict(Path publishedWorld, HolderLookup.Provider registries)
		throws IOException {
		var settings = BootstrapLayout.readWorldGeneration(publishedWorld);
		try {
			var result = WorldGenSettings.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, registries), settings);
			return result.result().orElseThrow(() -> new IOException(
				result.error().map(error -> error.message()).orElse("invalid world generation settings")));
		} catch (IllegalStateException | IllegalArgumentException failure) {
			throw new IOException("world generation is incompatible with the selected registries", failure);
		}
	}

	@Override
	public void close() throws IOException {
		deleteTree(ready.getParent());
	}

	private static long reserve(long remaining, long length) throws IOException {
		if (length > remaining) throw new IOException("world bootstrap bundle exceeds its storage allowance");
		return remaining - length;
	}

	private static String copy(InputStream in, Path target, long length, byte[] buffer) throws IOException {
		MessageDigest digest;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
		Files.createDirectories(target.getParent());
		try (OutputStream out = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
			long remaining = length;
			while (remaining > 0) {
				int size = (int) Math.min(remaining, buffer.length);
				int read = in.readNBytes(buffer, 0, size);
				if (read != size) throw new IOException("truncated world bootstrap entry");
				out.write(buffer, 0, read);
				digest.update(buffer, 0, read);
				remaining -= read;
			}
			if (in.read() != -1) throw new IOException("world bootstrap entry exceeds its declared length");
		}
		return HexFormat.of().formatHex(digest.digest());
	}

	private static boolean unchanged(Map<String, BasicFileAttributes> first, Map<String, BasicFileAttributes> second) {
		if (!first.keySet().equals(second.keySet())) return false;
		for (var entry : first.entrySet()) {
			var before = entry.getValue();
			var after = second.get(entry.getKey());
			if (before.size() != after.size() || !before.lastModifiedTime().equals(after.lastModifiedTime())
				|| !Objects.equals(before.fileKey(), after.fileKey())) return false;
		}
		return true;
	}

	private static final class Stage implements AutoCloseable {
		private final Path container;
		private final Path pending;
		private boolean published;

		Stage(Path store, long bytes) throws IOException {
			BootstrapLayout.requirePlainAncestors(store);
			Files.createDirectories(store);
			if (Files.getFileStore(store).getUsableSpace() < bytes) {
				throw new IOException("not enough free space for world bootstrap data");
			}
			container = Files.createTempDirectory(store, "bootstrap-");
			pending = container.resolve("pending");
		}

		Path publish() throws IOException {
			// The new private container reserves the name; there is no competing destination to replace.
			Path ready = container.resolve("ready");
			Files.move(pending, ready, StandardCopyOption.ATOMIC_MOVE);
			published = true;
			return ready;
		}

		@Override
		public void close() throws IOException {
			if (!published) deleteTree(container);
		}
	}

	private static void deleteTree(Path root) throws IOException {
		if (Files.notExists(root, LinkOption.NOFOLLOW_LINKS)) return;
		Files.walkFileTree(root, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path path, BasicFileAttributes attributes) throws IOException {
				Files.delete(path);
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult postVisitDirectory(Path path, IOException failure) throws IOException {
				if (failure != null) throw failure;
				Files.delete(path);
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
