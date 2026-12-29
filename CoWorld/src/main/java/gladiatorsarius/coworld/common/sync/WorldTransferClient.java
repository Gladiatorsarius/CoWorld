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
 * <p>Reuse is the same install with less to do: the entries the answer named are already in the level directory, so
 * only the entries that changed are written into it, each verified against its manifest hash as it is written, and a
 * level directory that holds anything which is not an entry of this revision is still refused rather than merged.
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
	private int[] held = new int[0];
	private boolean installed;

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
	 * The entry indexes the child's level directory already holds unchanged, for the manifest's answer.
	 *
	 * <p>The answer is also recorded here: those entries never travel, so they are not in the staging directory and
	 * the install must not wait for them.
	 *
	 * @param existingLevel the directory the child would run, which need not exist
	 */
	public int[] haveList(Path existingLevel) {
		Objects.requireNonNull(existingLevel, "existing level directory");
		int[] computed = WorldHaveList.compute(manifest, existingLevel);
		reuse(computed);
		return computed;
	}

	/**
	 * Record what this client's answer to the manifest said it holds.
	 *
	 * <p>An answer that arrives after parts have started does not change the set: the transfer it answers is already
	 * under way, and the server plans its send from the answer it received.
	 */
	public void reuse(int[] indexes) {
		Objects.requireNonNull(indexes, "held entries");
		if (receiver != null) return;
		this.held = indexes.clone();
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
	 * <p>An entry the answer named is not missing, and neither is an empty one: a zero-length file needs no part.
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
	 * The entry indexes this client holds now, which is what a repeated answer names: what it already had plus what
	 * has arrived since. Ascending.
	 */
	public int[] haveNow() {
		int[] missing = missing();
		boolean[] absent = new boolean[manifest.entryCount()];
		for (int index : missing) absent[index] = true;
		int[] have = new int[manifest.entryCount() - missing.length];
		int count = 0;
		for (int index = 0; index < manifest.entryCount(); index++) {
			if (!absent[index]) have[count++] = index;
		}
		return have;
	}

	/** Whether this client's answer said it already holds one entry. */
	public boolean isHeld(int index) {
		return java.util.Arrays.binarySearch(held, index) >= 0;
	}

	/**
	 * Verify the received entries and write them into {@code levelDirectory}, the directory the child will run.
	 *
	 * <p>Entries the answer named are not in the staging directory; they are already in the level directory, and the
	 * install completes that directory with the entries that did arrive instead of replacing it. A directory that
	 * holds nothing of this revision is written whole, and only then published by one atomic move.
	 *
	 * @return whether the world is now staged
	 * @throws IOException when the staging cannot be read
	 * @throws SyncFailure when an entry is missing, does not match its hash, or the level directory is not this world
	 */
	public boolean install(Path levelDirectory) throws IOException, SyncFailure {
		Objects.requireNonNull(levelDirectory, "level directory");
		Path target = levelDirectory.toAbsolutePath().normalize();
		if (installed) return true;
		if (receiver == null && held.length == 0) {
			// Nothing was answered, so what the level directory holds is what this client has: the same hash check the
			// have-list applies, made against the directory the child would run.
			held = WorldHaveList.compute(manifest, target);
		}
		if (receiver == null) {
			// A client that holds every entry still installs: the install confirms each held file is there with its
			// recorded length and writes nothing, which is the same answer with one path instead of two.
			receiver = new WorldTransferReceiver(manifest, revisionId, stagingDirectory);
		}
		receiver.verify(held);
		if (held.length == 0) {
			WorldBootstrapInstall.write(manifest, stagingDirectory, target);
		} else {
			WorldBootstrapInstall.complete(manifest, stagingDirectory, target, held);
		}
		installed = true;
		deleteStaging();
		return true;
	}

	public boolean installed() {
		return installed;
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
			needed += manifest.entries().get(index).storedLength();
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
