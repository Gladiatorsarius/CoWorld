package gladiatorsarius.coworld.client.cache;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.sync.CachePublisher;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.SyncAllowance;
import gladiatorsarius.coworld.common.sync.SyncFailure;

/**
 * The cache directory's own record of what it holds, and the check that the record still describes
 * the files there.
 *
 * <p>A record is written only after a revision was published and verified, so it stands for
 * completed content. Finding one by address is cheap because the file starts with everything a
 * lookup needs; confirming it checks each declared file's presence and stored length, which is a
 * stat per file rather than a second hash pass. The hashes are still checked wherever the bytes are
 * about to be used, by the revision verification the sync and launch paths already run.
 */
public final class ManifestValidator {
	public static final String FILE = CachePublisher.RECORD;
	public static final String PENDING = CachePublisher.RECORD_PENDING;

	/** Why a cached revision can or cannot be declared. */
	public enum Reason {
		INTACT,
		NO_RECORD,
		UNREADABLE,
		OTHER_DIRECTORY,
		MISSING_FILE,
		WRONG_LENGTH
	}

	public record Verdict(Reason reason) {
		public Verdict {
			if (reason == null) throw new IllegalArgumentException("a verdict needs a reason");
		}

		public boolean intact() {
			return reason == Reason.INTACT;
		}
	}

	private ManifestValidator() {
	}

	/**
	 * The record for one address, or empty when there is none, more than one, or it cannot be read.
	 * An address that names two cached worlds is ambiguous: declaring neither costs a full sync,
	 * declaring the wrong one would claim a world this server may not be running.
	 */
	public static Optional<CacheMetadata> find(Path cacheRoot, String address) throws IOException {
		String key = CacheMetadata.normalizeAddress(address);
		CacheMetadata found = null;
		for (Path world : worldDirectories(cacheRoot)) {
			Optional<CacheMetadata.Header> header = readHeader(world);
			if (header.isEmpty() || !key.equals(header.get().serverAddress())) continue;
			Optional<CacheMetadata> record = read(world);
			if (record.isEmpty()) continue;
			if (found != null) return Optional.empty();
			found = record.get();
		}
		return Optional.ofNullable(found);
	}

	/** The whole record of one cache directory, or empty when it is absent or unreadable. */
	public static Optional<CacheMetadata> read(Path worldDirectory) throws IOException {
		Path file = worldDirectory.resolve(FILE);
		if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return Optional.empty();
		try (var input = new DataInputStream(new BufferedInputStream(Files.newInputStream(file,
			LinkOption.NOFOLLOW_LINKS)))) {
			return Optional.of(CacheMetadata.read(input));
		} catch (IOException | IllegalArgumentException invalid) {
			return Optional.empty();
		}
	}

	/** The lookup part of a record, without reading its manifest. */
	public static Optional<CacheMetadata.Header> readHeader(Path worldDirectory) throws IOException {
		Path file = worldDirectory.resolve(FILE);
		if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return Optional.empty();
		try (var input = new DataInputStream(new BufferedInputStream(Files.newInputStream(file,
			LinkOption.NOFOLLOW_LINKS)))) {
			return Optional.of(CacheMetadata.readHeader(input));
		} catch (IOException | IllegalArgumentException invalid) {
			return Optional.empty();
		}
	}

	/**
	 * Checks that the record still describes this directory and that every file it declares is
	 * present with its recorded length. Content hashes are left to the revision verification that
	 * runs before any of these bytes are used.
	 */
	public static Verdict validate(Path worldDirectory, CacheMetadata metadata) {
		Path directory = worldDirectory.toAbsolutePath().normalize();
		if (!directory.endsWith(Path.of(metadata.identity().serverId().toString(),
			metadata.identity().worldId().toString()))) {
			return new Verdict(Reason.OTHER_DIRECTORY);
		}
		Path revision;
		try {
			revision = new CachePublisher(directory).revisionPath(metadata.revisionId());
		} catch (IOException unusable) {
			return new Verdict(Reason.UNREADABLE);
		}
		if (!Files.isDirectory(revision, LinkOption.NOFOLLOW_LINKS)) {
			return new Verdict(Reason.MISSING_FILE);
		}
		for (ManifestEntry entry : metadata.entries()) {
			Path file = revision;
			for (String segment : rootAndPath(entry)) {
				file = file.resolve(segment);
			}
			Verdict verdict = checkFile(file, entry.storedLength());
			if (!verdict.intact()) return verdict;
		}
		Path artifact = revision.resolve(CachePublisher.RUNTIME).resolve(metadata.artifact().name());
		return checkFile(artifact, metadata.artifact().storedLength());
	}

	/**
	 * Publishes the record for a directory that already holds the verified revision. The pending
	 * file is replaced atomically, and the ledger is charged before the write and settled after it,
	 * so the bytes count even if the write fails.
	 */
	public static void record(Path worldDirectory, CacheMetadata metadata, SyncAllowance allowance)
		throws IOException, SyncFailure {
		record(worldDirectory, metadata, allowance, ManifestValidator::openPending);
	}

	/**
	 * The channel is a parameter so a test can supply one that records the durability request: the flush to disk has no
	 * other observable effect, and a mutant that dropped it would otherwise be invisible.
	 */
	static void record(Path worldDirectory, CacheMetadata metadata, SyncAllowance allowance, ChannelSource channels)
		throws IOException, SyncFailure {
		byte[] bytes = metadata.encoded();
		Path pending = worldDirectory.resolve(PENDING);
		Path file = worldDirectory.resolve(FILE);
		long oldBytes = Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) ? Files.size(file) : 0;
		allowance.reserveReplacement(bytes.length, oldBytes);
		try (var channel = channels.open(pending)) {
			var output = new DataOutputStream(new BufferedOutputStream(Channels.newOutputStream(channel)));
			output.write(bytes);
			output.flush();
			channel.force(true);
		}
		Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		allowance.commitReplacement(bytes.length, oldBytes);
	}

	/** Opens the pending record file for writing. */
	@FunctionalInterface
	interface ChannelSource {
		FileChannel open(Path path) throws IOException;
	}

	private static FileChannel openPending(Path path) throws IOException {
		return FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
			StandardOpenOption.TRUNCATE_EXISTING, LinkOption.NOFOLLOW_LINKS);
	}

	/** The revision directory layout: the root kind's directory name, then the manifest path. */
	private static List<String> rootAndPath(ManifestEntry entry) {
		var segments = new ArrayList<String>();
		segments.add(ExecutionRoot.name(entry.rootKind()));
		segments.addAll(List.of(entry.path().split("/")));
		return segments;
	}

	private static Verdict checkFile(Path file, long storedLength) {
		try {
			BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class,
				LinkOption.NOFOLLOW_LINKS);
			if (!attributes.isRegularFile()) return new Verdict(Reason.MISSING_FILE);
			return attributes.size() == storedLength
				? new Verdict(Reason.INTACT) : new Verdict(Reason.WRONG_LENGTH);
		} catch (IOException missing) {
			return new Verdict(Reason.MISSING_FILE);
		}
	}

	/** Every server/world directory below the cache root, by canonical UUID names. */
	private static List<Path> worldDirectories(Path cacheRoot) throws IOException {
		var worlds = new ArrayList<Path>();
		for (Path server : children(cacheRoot)) {
			if (!isDirectory(server)) continue;
			for (Path world : children(server)) {
				if (isDirectory(world)) worlds.add(world);
			}
		}
		return worlds;
	}

	private static List<Path> children(Path directory) throws IOException {
		if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) return List.of();
		try (var entries = Files.newDirectoryStream(directory)) {
			var children = new ArrayList<Path>();
			for (Path entry : entries) {
				children.add(entry);
			}
			return children;
		} catch (DirectoryIteratorException exception) {
			throw exception.getCause();
		}
	}

	private static boolean isDirectory(Path path) throws IOException {
		return Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) && canonicalId(path.getFileName()) != null;
	}

	private static UUID canonicalId(Path name) {
		String text = name.toString();
		if (text.length() != 36) return null;
		try {
			UUID id = UUID.fromString(text);
			return id.version() == 4 && id.toString().equals(text) ? id : null;
		} catch (IllegalArgumentException invalid) {
			return null;
		}
	}
}
