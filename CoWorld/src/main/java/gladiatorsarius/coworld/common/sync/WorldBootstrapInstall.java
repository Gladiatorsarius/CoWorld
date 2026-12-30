package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Writes a staged world bootstrap into the level directory a child will run, all of it or none of it.
 *
 * <p>{@link WorldBootstrapStaging} captures the save and holds a verified private copy;
 * {@code docs/syncing-order.md} requires that copy in the child's world before authoritative ticking, and a child
 * started without it generates a fresh world, which the doc forbids reusing as synced data. This is the step in
 * between.
 *
 * <p>The whole install is atomic: every entry is written under a temporary directory beside the level directory,
 * checked against its recorded length and SHA-256 as it is written, and only a complete copy is moved into place. A
 * destination that already holds anything is refused rather than merged, because a level directory with content is
 * either a world from an earlier launch or one the child generated, and neither is this capture. A failure at any
 * point leaves no level directory behind.
 *
 * <p>{@link #complete} is the one exception, for a transfer that reused what the client already held: the entries that
 * did not travel are already in the level directory, verified by the hash the client answered with, and only the
 * entries that did arrive are written into it. The directory is completed, not replaced, so nothing of the world it
 * already holds is thrown away; a file that is not an entry of this revision is still not merged.
 *
 * <p>{@link #replace} is the other one, for a transfer that holds the whole world and found a directory holding
 * nothing of it: there is nothing to complete, so the directory is renamed beside the level directory once the new copy
 * is complete and verified, this revision takes its place, and only then is the old directory deleted. A publish that
 * fails puts the old directory back, so a move that cannot finish leaves the world the client had rather than neither.
 * What is replaced is this client's own copy under its cache, which the server can send again.
 *
 * <p>The kinds are placed where a vanilla server reads them: the world root at the level directory itself, datapacks
 * under {@code datapacks/}, players under {@code playerdata/}, advancements under {@code advancements/} and statistics
 * under {@code stats/}. An entry whose path would escape its directory is refused.
 *
 * <p>This copies verified bytes into a directory; it does not prove the capture is the save the real server owns, and
 * it starts nothing.
 */
public final class WorldBootstrapInstall {
	/** The lock a running server writes into its save; it names a session that is over by the time this installs. */
	private static final String SESSION_LOCK = "session.lock";
	/** What one install wrote: how many files and how many bytes. */
	public record Installed(int entries, long bytes) {
		public Installed {
			if (entries < 0 || bytes < 0) throw new IllegalArgumentException("negative install count");
		}
	}

	private static final int BUFFER_BYTES = 64 * 1024;

	private WorldBootstrapInstall() {
	}

	/**
	 * The path one staged entry takes inside a level directory.
	 *
	 * @throws SyncFailure when the entry's path would escape the directory it belongs in
	 */
	public static Path destination(Path levelDirectory, WorldManifestEntry entry) throws SyncFailure {
		Objects.requireNonNull(levelDirectory, "level directory");
		Objects.requireNonNull(entry, "entry");
		Path base = levelDirectory.normalize();
		Path resolved = base.resolve(directory(entry.rootKind()));
		for (String segment : entry.path().split("/")) {
			resolved = resolved.resolve(segment);
		}
		Path normalized = resolved.normalize();
		if (!normalized.startsWith(base)) {
			throw SyncFailure.unsupported("world bootstrap entry escapes the level directory: " + entry.path());
		}
		return normalized;
	}

	/**
	 * Write every entry of this staging into {@code levelDirectory}, which must not exist or be empty.
	 *
	 * @throws SyncFailure when the destination is not empty, an entry does not match its recorded bytes, or the
	 * 	install could not be completed
	 */
	public static Installed write(WorldBootstrapStaging staging, Path levelDirectory)
		throws IOException, SyncFailure {
		Objects.requireNonNull(staging, "staging");
		return install(staging.manifest(), staging::open, levelDirectory, false);
	}

	/**
	 * Write a staging directory that arrived as a transfer into {@code levelDirectory}, which must not exist or be
	 * empty.
	 *
	 * <p>This is the same install as a captured save takes, from a directory instead of a capture: every entry is
	 * read from where {@link #destination} puts it under {@code stagingDirectory}, checked against its recorded length
	 * and SHA-256 as it is written, and the whole thing is moved into place only when all of it matched. A caller that
	 * received the entries itself does not have to trust that it verified them, because this verifies them again.
	 *
	 * @throws SyncFailure when the destination is not empty, an entry is missing or does not match its recorded bytes,
	 * 	or the install could not be completed
	 */
	public static Installed write(WorldManifest manifest, Path stagingDirectory, Path levelDirectory)
		throws IOException, SyncFailure {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(stagingDirectory, "staging directory");
		return install(manifest, source(stagingDirectory, manifest), levelDirectory, false);
	}

	/**
	 * Write a staged transfer into {@code levelDirectory}, replacing a directory that holds nothing of this revision.
	 *
	 * <p>This is the recovery for a level directory that cannot be completed: the client answered the manifest with an
	 * empty have-list, so nothing in the directory is a file of this revision, and completing it would keep a world that
	 * is not this one beside the files that are. A directory that holds an earlier revision of this world, or one the
	 * child generated itself, is therefore removed and this revision written in its place, all of it or none of it.
	 *
	 * <p>Only a caller that verified every entry and holds the whole world may ask for this: the directory is this
	 * client's own copy under its cache, so what is removed is a copy the server can send again, and the removal happens
	 * after the new copy is complete and verified, so a failure leaves the old directory untouched.
	 *
	 * @throws SyncFailure when an entry does not match its recorded bytes, or the install could not be completed
	 */
	public static Installed replace(WorldManifest manifest, Path stagingDirectory, Path levelDirectory)
		throws IOException, SyncFailure {
		return replace(manifest, stagingDirectory, levelDirectory, false);
	}

	/**
	 * The same replace, keeping the level directory's chunk state when the caller says it belongs to this world.
	 *
	 * <p>{@code docs/syncing-order.md} keeps chunk state out of the world transfer - it travels as snapshots and deltas
	 * - so the entries this manifest does not select are the child's own world: its region files, its entities and its
	 * per-dimension folders. They are also the only thing a rejoin can reuse, and a replace that dropped them would
	 * leave every later session with nothing to declare and the whole view square to send again. What is kept is only
	 * what the new copy does not have and the manifest does not select, and the caller asks for it only for a directory
	 * that carries this same world's identity, so a copy of another world never contributes a chunk. The rejoin's own
	 * hash exchange still decides per chunk whether the kept state is reused or replaced.
	 *
	 * @param keepChunkState whether the entries this revision does not select are this world's own chunk state
	 */
	public static Installed replace(WorldManifest manifest, Path stagingDirectory, Path levelDirectory,
			boolean keepChunkState) throws IOException, SyncFailure {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(stagingDirectory, "staging directory");
		return install(manifest, source(stagingDirectory, manifest), levelDirectory, true, keepChunkState);
	}

	private static EntrySource source(Path stagingDirectory, WorldManifest manifest) {
		Path source = stagingDirectory.toAbsolutePath().normalize();
		return index -> Files.newInputStream(destination(source, manifest.entries().get(index)));
	}

	/**
	 * Complete a level directory that already holds verified entries of this revision, writing only the entries that
	 * did not travel.
	 *
	 * <p>The held entries are not in the staging directory and are not written here: their hash was the answer that
	 * kept them from travelling, and this only confirms that the file the answer named is still there with the length
	 * the manifest records. Every other entry is copied from the staging directory into the level directory, checked
	 * against its recorded length and SHA-256 as it is written, so a changed entry replaces the stale copy it had.
	 *
	 * @throws SyncFailure when a held entry is gone or no longer the recorded length, an entry does not match its
	 * 	recorded bytes, or the destination is not a level directory this revision can be completed in
	 */
	public static Installed complete(WorldManifest manifest, Path stagingDirectory, Path levelDirectory, int[] held)
		throws IOException, SyncFailure {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(stagingDirectory, "staging directory");
		Objects.requireNonNull(levelDirectory, "level directory");
		Objects.requireNonNull(held, "held entries");
		Path source = stagingDirectory.toAbsolutePath().normalize();
		Path target = levelDirectory.toAbsolutePath().normalize();
		if (!Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("level directory is not a plain directory: " + target);
		}
		boolean[] reuse = new boolean[manifest.entryCount()];
		int previous = -1;
		for (int index : held) {
			if (index < 0 || index >= manifest.entryCount() || index <= previous) {
				throw SyncFailure.protocolViolation("invalid held world entry index");
			}
			reuse[index] = true;
			previous = index;
		}
		int entries = 0;
		long bytes = 0;
		byte[] buffer = new byte[BUFFER_BYTES];
		for (int index = 0; index < manifest.entryCount(); index++) {
			WorldManifestEntry entry = manifest.entries().get(index);
			Path destination = destination(target, entry);
			if (reuse[index]) {
				if (!Files.isRegularFile(destination, LinkOption.NOFOLLOW_LINKS)
					|| Files.size(destination) != entry.storedLength()) {
					throw SyncFailure.revisionChanged("level directory lost the held entry " + entry.path());
				}
				continue;
			}
			Files.createDirectories(destination.getParent());
			MessageDigest digest = ManifestBuilder.digest();
			long copied = 0;
			try (InputStream input = Files.newInputStream(destination(source, entry));
				 OutputStream output = Files.newOutputStream(destination, StandardOpenOption.CREATE,
					 StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
				int read;
				while ((read = input.read(buffer)) >= 0) {
					digest.update(buffer, 0, read);
					output.write(buffer, 0, read);
					copied += read;
				}
			}
			if (copied != entry.storedLength() || !Arrays.equals(digest.digest(), entry.sha256())) {
				throw SyncFailure.hashMismatch("world bootstrap entry does not match its capture: " + entry.path());
			}
			entries++;
			bytes += copied;
		}
		return new Installed(entries, bytes);
	}

	/** Where one install reads an entry's bytes from. */
	@FunctionalInterface
	private interface EntrySource {
		InputStream open(int index) throws IOException, SyncFailure;
	}

	private static Installed install(WorldManifest manifest, EntrySource source, Path levelDirectory, boolean replace)
		throws IOException, SyncFailure {
		return install(manifest, source, levelDirectory, replace, false);
	}

	private static Installed install(WorldManifest manifest, EntrySource source, Path levelDirectory, boolean replace,
			boolean keepChunkState) throws IOException, SyncFailure {
		Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(source, "entry source");
		Objects.requireNonNull(levelDirectory, "level directory");
		Path target = levelDirectory.toAbsolutePath().normalize();
		if (!replace && Files.exists(target, LinkOption.NOFOLLOW_LINKS) && !isEmptyDirectory(target)) {
			throw SyncFailure.unsupported("level directory is not empty: " + target);
		}
		if (replace && Files.exists(target, LinkOption.NOFOLLOW_LINKS) && !Files.isDirectory(target,
			LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("level directory is not a plain directory: " + target);
		}
		Path parent = target.getParent();
		if (parent == null) throw SyncFailure.unsupported("level directory has no parent: " + target);
		Files.createDirectories(parent);
		Path stagingDirectory = parent.resolve(".coworld-world-" + UUID.randomUUID());
		Files.createDirectory(stagingDirectory);
		boolean published = false;
		try {
			int entries = 0;
			long bytes = 0;
			byte[] buffer = new byte[BUFFER_BYTES];
			for (int index = 0; index < manifest.entryCount(); index++) {
				WorldManifestEntry entry = manifest.entries().get(index);
				Path destination = destination(stagingDirectory, entry);
				Files.createDirectories(destination.getParent());
				MessageDigest digest = ManifestBuilder.digest();
				long copied = 0;
				try (InputStream input = source.open(index);
					 OutputStream output = Files.newOutputStream(destination, StandardOpenOption.CREATE_NEW,
						 StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
					int read;
					while ((read = input.read(buffer)) >= 0) {
						digest.update(buffer, 0, read);
						output.write(buffer, 0, read);
						copied += read;
					}
				}
				if (copied != entry.storedLength() || !Arrays.equals(digest.digest(), entry.sha256())) {
					throw SyncFailure.hashMismatch("world bootstrap entry does not match its capture: "
						+ entry.path());
				}
				entries++;
				bytes += copied;
			}
			// The entries this revision does not select are read before the publish moves the directory aside, because
			// after it the old copy is a renamed sibling and the new one is in place.
			Set<String> carryOver = keepChunkState && replace ? unselected(target, stagingDirectory, manifest) : Set.of();
			publish(stagingDirectory, target, carryOver);
			published = true;
			return new Installed(entries, bytes);
		} finally {
			if (!published) {
				try {
					deleteTree(stagingDirectory);
				} catch (IOException cleanup) {
					// A failed cleanup must not replace the failure that stopped the install: that one is what the
					// caller reports, and a temporary directory left behind is not part of it.
				}
			}
		}
	}

	/** The one directory each world root kind takes inside a level directory. */
	private static String directory(int rootKind) {
		return switch (rootKind) {
			case WorldRoot.WORLD -> "";
			case WorldRoot.DATAPACKS -> "datapacks";
			case WorldRoot.PLAYERS -> "playerdata";
			case WorldRoot.ADVANCEMENTS -> "advancements";
			case WorldRoot.STATISTICS -> "stats";
			default -> throw new IllegalArgumentException("invalid world root kind");
		};
	}

	private static boolean isEmptyDirectory(Path path) throws SyncFailure {
		if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("level directory is not a plain directory: " + path);
		}
		try (var entries = Files.list(path)) {
			return entries.findAny().isEmpty();
		} catch (IOException failure) {
			throw SyncFailure.writeFailure("level directory could not be read: " + path, failure);
		}
	}

	/**
	 * Publish the staged copy at {@code target}, keeping whatever {@code target} held until the new copy is there.
	 *
	 * <p>A directory already at the target is renamed beside it first and deleted only once the staged copy has taken
	 * its place, so a move that fails puts the old one back instead of leaving the caller with neither: the directory
	 * this replaces is this client's own copy under its cache, and losing it to a failed rename would lose the world
	 * the client had for a world it never received. A restore that also fails leaves the old directory beside the
	 * target, named {@code .coworld-previous-*}, rather than deleting it.
	 */
	static void publish(Path staged, Path target) throws SyncFailure {
		publish(staged, target, Set.of());
	}

	/**
	 * The same publish, moving the named entries of the directory it replaces into the new copy before deleting it.
	 *
	 * <p>They are moved rather than copied, and only after the new copy is in place, so the old world is intact until
	 * the new one has taken its name. A carry that cannot move fails the install instead of silently leaving the world
	 * without the state a rejoin reuses; the old copy is still beside the level directory as
	 * {@code .coworld-previous-*}, so nothing is lost by the refusal.
	 */
	static void publish(Path staged, Path target, Set<String> carryOver) throws SyncFailure {
		Path previous = target.resolveSibling(".coworld-previous-" + UUID.randomUUID());
		boolean moved = false;
		try {
			if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
				Files.move(target, previous, StandardCopyOption.ATOMIC_MOVE);
				moved = true;
			}
			Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException unsupported) {
			restore(previous, target, moved);
			throw SyncFailure.unsupported("level directory cannot be published atomically: " + target, unsupported);
		} catch (IOException failure) {
			restore(previous, target, moved);
			throw SyncFailure.writeFailure("level directory could not be published: " + target, failure);
		}
		if (moved && !carryOver.isEmpty()) {
			carry(previous, target, carryOver);
		}
		if (moved) removePrevious(previous);
	}

	/**
	 * The top-level entries of {@code target} this revision does not name and the new copy does not have: the world's
	 * own chunk state, which no manifest entry selects because it never travels as a file.
	 */
	private static Set<String> unselected(Path target, Path staged, WorldManifest manifest) throws IOException {
		if (!Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) return Set.of();
		Set<String> selected = new LinkedHashSet<>();
		for (WorldManifestEntry entry : manifest.entries()) {
			String path = entry.path();
			int slash = path.indexOf('/');
			selected.add(slash < 0 ? path : path.substring(0, slash));
		}
		Set<String> carry = new LinkedHashSet<>();
		try (var children = Files.list(target)) {
			for (Path child : children.toList()) {
				String name = child.getFileName().toString();
				// A session lock belongs to the process that wrote it, and the child this install prepares writes its
				// own: carrying a stale one over would name a session that no longer exists.
				if (selected.contains(name) || SESSION_LOCK.equals(name)) continue;
				if (Files.exists(staged.resolve(name), LinkOption.NOFOLLOW_LINKS)) continue;
				carry.add(name);
			}
		}
		return carry;
	}

	/** Move the kept entries of the replaced directory into the new copy. */
	private static void carry(Path previous, Path target, Set<String> carryOver) throws SyncFailure {
		for (String name : carryOver) {
			Path from = previous.resolve(name);
			if (!Files.exists(from, LinkOption.NOFOLLOW_LINKS)) continue;
			Path to = target.resolve(name);
			if (Files.exists(to, LinkOption.NOFOLLOW_LINKS)) continue;
			try {
				try {
					Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
				} catch (AtomicMoveNotSupportedException unsupported) {
					Files.move(from, to);
				}
			} catch (IOException failure) {
				throw SyncFailure.writeFailure("the level directory's own chunk state could not be kept: " + name,
					failure);
			}
		}
	}

	/**
	 * Put back the directory a failed publish moved aside, so the failure leaves the level directory it found.
	 *
	 * <p>This runs on the way out of a publish that has already failed, so it never throws: the failure that stopped
	 * the publish is what the caller reports. A restore that cannot move the directory back leaves it beside the
	 * target under its own name, which is recoverable; deleting it would not be.
	 */
	private static void restore(Path previous, Path target, boolean moved) {
		if (!moved) return;
		try {
			Files.move(previous, target, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException | RuntimeException unrecoverable) {
			// The old copy is still on disk beside the target, and the publish failure is the caller's report.
		}
	}

	/**
	 * Delete the directory a successful publish replaced.
	 *
	 * <p>The new world is published by the time this runs, so a delete that fails leaves the old copy beside it and
	 * costs nothing but the space: failing the install here would report a launch that succeeded as one that did not.
	 */
	private static void removePrevious(Path previous) {
		try {
			deleteTree(previous);
		} catch (IOException | RuntimeException leftover) {
			// The old copy stays beside the level directory rather than turning a published install into a failure.
		}
	}

	private static void deleteTree(Path root) throws IOException {
		if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) return;
		try (var walk = Files.walk(root)) {
			var paths = walk.sorted(java.util.Comparator.reverseOrder()).toList();
			for (Path path : paths) Files.deleteIfExists(path);
		}
	}
}
