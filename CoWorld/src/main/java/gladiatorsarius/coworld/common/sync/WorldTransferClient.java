package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * The client's side of one world transfer: what it already holds, the parts it receives, and the install that follows.
 *
 * <p>Three steps, in this order and no other. {@link #haveList(Path)} says which entries the child's level directory
 * already holds unchanged, which is what the client answers the manifest with and what it is not sent again.
 * {@link #accept} takes the parts that come back. {@link #install(Path)} verifies every entry against the manifest and
 * only then writes the level directory, and reports whether the world is now staged.
 *
 * <p>{@link #haveNow()} is the answer a repeated have-list sends while a transfer is still owed parts. It names what
 * the client holds now, entry by entry, including the bytes of an entry that arrived only in part: one answer to a
 * have-list carries a bounded number of bytes, so an entry larger than that bound is cut inside the entry, and the
 * byte count is where the next answer starts. That is what makes the repeat a resume rather than a restart the
 * receiver would refuse.
 *
 * <p>Reuse is the same install with less to do: the entries the answer named are already in the level directory, so
 * only the entries that changed are written into it, each verified against its manifest hash as it is written. A
 * level directory that holds nothing of this revision cannot be completed at all, so the transfer that holds the whole
 * world replaces it instead of being refused forever; one that holds part of it is completed and a file that is not an
 * entry of this revision is still not merged.
 *
 * <p>The staging directory is the client's own and is emptied by a successful install. Nothing here starts a child,
 * declares a chunk or publishes a world: it answers the one question the launch depends on, which is whether this
 * client now holds the server's world.
 */
public final class WorldTransferClient {
	private final WorldManifest manifest;
	private final byte[] revisionId;
	private final Path stagingDirectory;
	private WorldTransferReceiver receiver;
	private WorldHave held = WorldHave.none();
	private boolean installed;
	private boolean replacedLevelDirectory;

	/**
	 * Open a transfer for one revision.
	 *
	 * <p>The level directory is not known yet: the parts arrive while the client is still being accepted, and the
	 * directory the child will run is decided when its launch is planned. So the staging directory is fixed here and
	 * the install takes the level directory as its argument.
	 *
	 * @param stagingDirectory where the parts are written; it is created and must be empty
	 */
	public WorldTransferClient(WorldManifest manifest, byte[] revisionId, Path stagingDirectory) {
		this.manifest = Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(revisionId, "revision");
		Objects.requireNonNull(stagingDirectory, "staging directory");
		if (revisionId.length != 32) throw new IllegalArgumentException("invalid world revision");
		this.revisionId = revisionId.clone();
		this.stagingDirectory = stagingDirectory.toAbsolutePath().normalize();
	}

	public WorldManifest manifest() {
		return manifest;
	}

	public byte[] revisionId() {
		return revisionId.clone();
	}

	/**
	 * What {@code levelDirectory} already holds of this manifest, for the answer to the manifest.
	 *
	 * <p>The answer is also recorded here: those entries never travel, so they are not in the staging directory and
	 * the install must not wait for them.
	 *
	 * @param existingLevel the directory the child would run, which need not exist
	 */
	public WorldHave haveList(Path existingLevel) {
		Objects.requireNonNull(existingLevel, "existing level directory");
		WorldHave computed = of(manifest, existingLevel);
		reuse(computed);
		return computed;
	}

	/** What a directory holds of a manifest, as the answer to that manifest carries it. */
	public static WorldHave of(WorldManifest manifest, Path levelDirectory) {
		Objects.requireNonNull(manifest, "manifest");
		int[] indexes = WorldHaveList.compute(manifest, levelDirectory);
		long[] bytes = new long[indexes.length];
		for (int position = 0; position < indexes.length; position++) {
			bytes[position] = manifest.entries().get(indexes[position]).storedLength();
		}
		return new WorldHave(indexes, bytes);
	}

	/**
	 * Record what this client's answer to the manifest said it holds.
	 *
	 * <p>An answer that arrives after parts have started does not change the set: the transfer it answers is already
	 * under way, and the server plans its send from the answer it received.
	 */
	public void reuse(WorldHave indexes) {
		Objects.requireNonNull(indexes, "held entries");
		if (receiver != null) return;
		this.held = indexes;
	}

	/** Whether a part of this transfer has already been taken. */
	public boolean started() {
		return receiver != null;
	}

	/**
	 * Take one part.
	 *
	 * @throws SyncFailure when the part does not belong where it says it does, or this transfer already installed
	 */
	public void accept(int entryIndex, long offset, byte[] data) throws IOException, SyncFailure {
		if (installed) throw SyncFailure.unsupported("world transfer is already installed");
		if (receiver == null) {
			requireRoomForTheMissing();
			receiver = new WorldTransferReceiver(manifest, revisionId, stagingDirectory);
		}
		receiver.accept(entryIndex, offset, data);
	}

	/** Whether every entry's recorded bytes are here, by arrival or by reuse. Being complete is not being verified. */
	public boolean complete() {
		return missing().length == 0;
	}

	/**
	 * The entry indexes whose bytes still have to arrive, ascending.
	 *
	 * <p>An entry the answer named in full is not missing, and neither is an empty one: a zero-length file needs no
	 * part.
	 */
	public int[] missing() {
		int[] missing = new int[manifest.entryCount()];
		int count = 0;
		for (int index = 0; index < manifest.entryCount(); index++) {
			if (manifest.entries().get(index).storedLength() == 0 || isHeld(index)) continue;
			if (receiver != null && receiver.holds(index)) continue;
			missing[count++] = index;
		}
		return java.util.Arrays.copyOf(missing, count);
	}

	/**
	 * What this client holds now, which is what a repeated answer names: what it already had plus what has arrived
	 * since, entry by entry and byte by byte.
	 *
	 * <p>A part-way entry is named with the bytes that arrived, so the server resumes it where it stopped instead of
	 * starting it again at its first byte.
	 */
	public WorldHave haveNow() {
		int entries = manifest.entryCount();
		int[] indexes = new int[entries];
		long[] bytes = new long[entries];
		int count = 0;
		for (int index = 0; index < entries; index++) {
			long heldBytes = Math.max(held.bytesOf(index), receiver == null ? 0L : receiver.received(index));
			if (heldBytes == 0) continue;
			indexes[count] = index;
			bytes[count] = heldBytes;
			count++;
		}
		return new WorldHave(java.util.Arrays.copyOf(indexes, count), java.util.Arrays.copyOf(bytes, count));
	}

	/** Whether this client's answer said it already holds one entry in full. */
	public boolean isHeld(int index) {
		return held.holdsAll(index, storedLength(index));
	}

	/**
	 * Verify the received entries and write them into {@code levelDirectory}, the directory the child will run.
	 *
	 * <p>Entries the answer named are not in the staging directory; they are already in the level directory, and the
	 * install completes that directory with the entries that did arrive instead of replacing it. A directory that
	 * holds nothing of this revision has nothing to complete and is replaced by the whole world instead, because the
	 * alternative is refusing the launch on a copy the server can simply send again. Only then is the world published,
	 * by one atomic move.
	 *
	 * @return whether the world is now staged
	 * @throws IOException when the staging cannot be read
	 * @throws SyncFailure when an entry is missing, does not match its hash, or the level directory cannot be written
	 */
	public boolean install(Path levelDirectory) throws IOException, SyncFailure {
		return install(levelDirectory, false);
	}

	/**
	 * The same install, keeping the level directory's own chunk state when the caller says that directory is this
	 * world. See {@link WorldBootstrapInstall#replace(WorldManifest, Path, Path, boolean)} for what is kept and why.
	 */
	public boolean install(Path levelDirectory, boolean keepChunkState) throws IOException, SyncFailure {
		Objects.requireNonNull(levelDirectory, "level directory");
		Path target = levelDirectory.toAbsolutePath().normalize();
		if (installed) return true;
		if (receiver == null && held.count() == 0) {
			// Nothing was answered, so what the level directory holds is what this client has: the same hash check the
			// have-list applies, made against the directory the child would run.
			held = of(manifest, target);
		}
		if (receiver == null) {
			// A client that holds every entry still installs: the install confirms each held file is there with its
			// recorded length and writes nothing, which is the same answer with one path instead of two.
			receiver = new WorldTransferReceiver(manifest, revisionId, stagingDirectory);
		}
		receiver.verify(fullEntries());
		if (held.count() == 0) {
			replacedLevelDirectory = holdsAnything(target);
			WorldBootstrapInstall.replace(manifest, stagingDirectory, target, keepChunkState);
		} else {
			WorldBootstrapInstall.complete(manifest, stagingDirectory, target, fullEntries());
		}
		installed = true;
		deleteStaging();
		return true;
	}

	public boolean installed() {
		return installed;
	}

	/** Whether the install removed a level directory that held nothing of this revision, rather than completing one. */
	public boolean replacedLevelDirectory() {
		return replacedLevelDirectory;
	}

	/** Whether a directory holds anything at all, which is what makes an install into it a replacement. */
	private static boolean holdsAnything(Path directory) {
		if (!Files.isDirectory(directory)) return false;
		try (var entries = Files.list(directory)) {
			return entries.findAny().isPresent();
		} catch (IOException unreadable) {
			// A directory that cannot be read is one that may hold anything, so it counts as replaced.
			return true;
		}
	}

	/** The entries this client holds in full, which are the ones the install neither writes nor waits for. */
	private int[] fullEntries() {
		int[] indexes = held.entryIndexes();
		long[] bytes = held.heldBytes();
		int[] full = new int[indexes.length];
		int count = 0;
		for (int position = 0; position < indexes.length; position++) {
			if (bytes[position] >= storedLength(indexes[position])) full[count++] = indexes[position];
		}
		return java.util.Arrays.copyOf(full, count);
	}

	private long storedLength(int index) {
		return index < 0 || index >= manifest.entryCount() ? 0L : manifest.entries().get(index).storedLength();
	}

	/**
	 * The bytes still to come have to fit where they are staged, or the transfer fills the disk before it ends.
	 *
	 * @throws IOException when the free space cannot be established
	 * @throws SyncFailure when the missing entries do not fit
	 */
	private void requireRoomForTheMissing() throws IOException, SyncFailure {
		long needed = 0;
		for (int index : missing()) {
			needed += manifest.entries().get(index).storedLength() - held.bytesOf(index);
		}
		long usable = CacheUsage.usableBytes(stagingDirectory);
		if (needed > usable) {
			throw SyncFailure.insufficientAllowance("world staging needs " + needed + " bytes, "
				+ usable + " free");
		}
	}

	/** Throw away the staged parts of a transfer that will not finish, so nothing is left on disk for it. */
	public void discard() {
		deleteStaging();
	}

	private void deleteStaging() {
		// The staged copy has been installed; keeping it would double the world's disk use for nothing.
		try (var walk = Files.walk(stagingDirectory)) {
			walk.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
				try {
					Files.deleteIfExists(path);
				} catch (IOException ignored) {
					// A staging directory that cannot be cleaned is harmless: it is empty of value after the install.
				}
			});
		} catch (IOException ignored) {
			// Same here: the install has succeeded, and cleaning up is not part of that success.
		}
	}
}
