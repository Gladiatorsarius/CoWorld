package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * The client's side of one world transfer: what it already holds, the parts it receives, and the install that follows.
 *
 * <p>Three steps, in this order and no other. {@link #haveList(Path)} says which entries the child's level directory
 * already holds unchanged, which is what the client answers the manifest with. {@link #accept} takes the parts that
 * come back. {@link #install()} verifies every entry against the manifest and only then writes the level directory,
 * all of it or none of it, and reports whether the world is now staged.
 *
 * <p>The staging directory is the client's own and is emptied by a successful install; a level directory that already
 * holds anything is refused by the install rather than merged. Nothing here starts a child, declares a chunk or
 * publishes a world: it answers the one question the launch depends on, which is whether this client now holds the
 * server's world.
 */
public final class WorldTransferClient {
	private final WorldManifest manifest;
	private final byte[] revisionId;
	private final Path stagingDirectory;
	private WorldTransferReceiver receiver;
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
	 * @param existingLevel the directory the child would run, which need not exist
	 */
	public int[] haveList(Path existingLevel) {
		Objects.requireNonNull(existingLevel, "existing level directory");
		return WorldHaveList.compute(manifest, existingLevel);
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
			receiver = new WorldTransferReceiver(manifest, revisionId, stagingDirectory);
		}
		receiver.accept(entryIndex, offset, data);
	}

	/** Whether every entry's recorded bytes are here. Being complete is not the same as being verified. */
	public boolean complete() {
		return receiver != null && receiver.complete();
	}

	/** The entry indexes still missing, ascending. */
	public int[] missing() {
		return receiver == null ? allIndexes() : receiver.missing();
	}

	/**
	 * Verify the received entries and write them into {@code levelDirectory}, the directory the child will run.
	 *
	 * @return whether the world is now staged
	 * @throws IOException when the staging cannot be read
	 * @throws SyncFailure when an entry is missing, does not match its hash, or the level directory is not empty
	 */
	public boolean install(Path levelDirectory) throws IOException, SyncFailure {
		Objects.requireNonNull(levelDirectory, "level directory");
		Path target = levelDirectory.toAbsolutePath().normalize();
		if (installed) return true;
		if (receiver == null) {
			// A client that already holds every entry in the level directory is running exactly this world: there is
			// nothing to receive and nothing to write, and the check is the same hash check the transfer would apply.
			if (WorldHaveList.compute(manifest, target).length == manifest.entryCount()) {
				installed = true;
				return true;
			}
			receiver = new WorldTransferReceiver(manifest, revisionId, stagingDirectory);
		}
		receiver.verify();
		WorldBootstrapInstall.write(manifest, stagingDirectory, target);
		installed = true;
		deleteStaging();
		return true;
	}

	public boolean installed() {
		return installed;
	}

	private int[] allIndexes() {
		// An empty entry needs no bytes, so it is never something the client has to ask for.
		int[] indexes = new int[manifest.entryCount()];
		int count = 0;
		for (int i = 0; i < manifest.entryCount(); i++) {
			if (manifest.entries().get(i).storedLength() > 0) indexes[count++] = i;
		}
		return java.util.Arrays.copyOf(indexes, count);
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
