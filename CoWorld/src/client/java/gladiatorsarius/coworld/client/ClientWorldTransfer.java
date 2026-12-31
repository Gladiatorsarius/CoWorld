package gladiatorsarius.coworld.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.IdentityStore;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.WorldHave;
import gladiatorsarius.coworld.common.sync.WorldManifest;
import gladiatorsarius.coworld.common.sync.WorldManifestWire;
import gladiatorsarius.coworld.common.sync.WorldTransferClient;

/**
 * This client's one world transfer: the manifest it was offered, the parts that come back, and the install the child's
 * launch depends on.
 *
 * <p>It holds state and does the work; it does not decide when to run, which is the launch path's business. A manifest
 * opens a transfer for its revision and replaces any earlier one, a part is taken only when it names the revision this
 * client was offered, and the install writes the level directory only after every entry has verified.
 *
 * <p>{@link #status()} is what the launch asks: a launch may proceed on {@code INSTALLED}, must wait on
 * {@code RECEIVING}, and is refused on {@code REFUSED}. A client that was offered no manifest is {@code NONE} and keeps
 * the behaviour it has today.
 *
 * <p>Every method here is synchronized, because the parts are written on the client's sync worker while the launch
 * gate, the repeated have-list and a refusal run on the client thread: a part that lands while the launch reads the
 * transfer is ordered against that read instead of writing the state it reads. The install holds the same lock for as
 * long as it runs, so a part that arrives during an install waits and then finds the transfer installed.
 */
public final class ClientWorldTransfer {
	/** Where this transfer is. */
	public enum Status {
		/** No manifest was offered, so nothing about the world is known and nothing is refused. */
		NONE,
		/** A manifest was offered and its parts are still arriving. */
		RECEIVING,
		/** Every entry verified and the world is in the level directory. */
		INSTALLED,
		/** The transfer or the install failed; the launch may not proceed on this world. */
		REFUSED
	}

	private final Path stagingRoot;
	private SyncPackets.WorldManifest wire;
	private WorldTransferClient transfer;
	private Status status = Status.NONE;
	private String reason;

	public ClientWorldTransfer(Path stagingRoot) {
		this.stagingRoot = Objects.requireNonNull(stagingRoot, "staging root").toAbsolutePath().normalize();
	}

	/** The manifest this client was offered, or null when none was. */
	public synchronized SyncPackets.WorldManifest manifest() {
		return wire;
	}

	public synchronized Status status() {
		return status;
	}

	/** The same status as the launch gate reads it. */
	public synchronized gladiatorsarius.coworld.common.sync.ClientTransferStatus gateStatus() {
		return switch (status) {
			case NONE -> gladiatorsarius.coworld.common.sync.ClientTransferStatus.NONE;
			case RECEIVING -> gladiatorsarius.coworld.common.sync.ClientTransferStatus.RECEIVING;
			case INSTALLED -> gladiatorsarius.coworld.common.sync.ClientTransferStatus.INSTALLED;
			case REFUSED -> gladiatorsarius.coworld.common.sync.ClientTransferStatus.REFUSED;
		};
	}

	/** Why the transfer was refused, or null. */
	public synchronized String reason() {
		return reason;
	}

	/**
	 * Take the manifest the server offered, opening a transfer for its revision.
	 *
	 * @throws IOException when the staging directory cannot be created
	 * @throws SyncFailure when the manifest cannot be read as a captured one
	 */
	public synchronized void onManifest(SyncPackets.WorldManifest manifest) throws IOException, SyncFailure {
		Objects.requireNonNull(manifest, "manifest");
		if (wire != null && Arrays.equals(wire.revisionId(), manifest.revisionId())
			&& (status == Status.RECEIVING || status == Status.INSTALLED)) {
			// The same revision again changes nothing: a transfer under way keeps its parts, and an installed world
			// stays installed instead of going back to waiting for a transfer that already finished.
			return;
		}
		WorldManifest captured = WorldManifestWire.fromWire(manifest);
		if (transfer != null) {
			// The parts of a revision that is no longer offered are of no use to this one, so they do not stay on disk.
			transfer.discard();
		}
		this.wire = manifest;
		this.transfer = new WorldTransferClient(captured, manifest.revisionId(),
			stagingRoot.resolve(revisionName(manifest.revisionId())));
		this.status = Status.RECEIVING;
		this.reason = null;
	}

	/** What this client already holds in {@code levelDirectory}, for its answer to the manifest. */
	public synchronized WorldHave haveList(Path levelDirectory) {
		if (transfer == null) return WorldHave.none();
		return transfer.haveList(levelDirectory);
	}

	/** Record what the answer said this client holds, so those entries are neither asked for nor waited on. */
	public synchronized void reuse(WorldHave held) {
		if (transfer == null) return;
		transfer.reuse(held);
	}

	/**
	 * What this client holds now: what it already had plus what has arrived since, entry by entry and byte by byte, so
	 * a repeated answer resumes an entry the answer budget cut instead of restarting it.
	 */
	public synchronized WorldHave haveNow() {
		return transfer == null ? WorldHave.none() : transfer.haveNow();
	}

	/** Whether the install removed a level directory that held nothing of this revision rather than completing one. */
	public synchronized boolean replacedLevelDirectory() {
		return transfer != null && transfer.replacedLevelDirectory();
	}

	/** The entry indexes still missing, ascending. */
	public synchronized int[] missing() {
		return transfer == null ? new int[0] : transfer.missing();
	}

	/**
	 * Take one part of the offered revision.
	 *
	 * @return whether the part belonged to this transfer and was written
	 * @throws IOException when the part cannot be written
	 * @throws SyncFailure when the part does not belong where it says it does
	 */
	public synchronized boolean onPart(SyncPackets.SyncWorldPart part) throws IOException, SyncFailure {
		Objects.requireNonNull(part, "part");
		if (wire == null || status != Status.RECEIVING) return false;
		if (!Arrays.equals(wire.revisionId(), part.revisionId())) return false;
		transfer.accept(part.entryIndex(), part.offset(), part.data());
		return true;
	}

	/** Whether every entry's bytes are here. Being complete is not the same as verified. */
	public synchronized boolean complete() {
		return transfer != null && transfer.complete();
	}

	/**
	 * Install into the level directory the child will run, which is what makes the launch allowed.
	 *
	 * @return whether the world is now installed
	 */
	public synchronized boolean installInto(Path levelDirectory) {
		Objects.requireNonNull(levelDirectory, "level directory");
		if (transfer == null) return false;
		try {
			// The world this transfer carries is the only world whose chunk state may be kept: a directory that names
			// another world (or none) is replaced whole, because its region files are not this world's chunks.
			boolean carried = carriesThisWorld(levelDirectory);
			// Which world the directory claimed, and which world the transfer carries, at the moment the decision is
			// taken. A replace of a directory that names this world is the whole cost of a rejoin: it drops the chunk
			// partitions and the identity record the session before left, so the child can no longer hash what it holds.
			CoWorldLog.debug("[rejoin] world install record={} manifest={} carried={}",
				recordedWorld(levelDirectory), offeredWorld(), carried);
			transfer.install(levelDirectory, carried);
			status = Status.INSTALLED;
			recordWorld(levelDirectory);
			return true;
		} catch (IOException | SyncFailure failed) {
			status = Status.REFUSED;
			reason = failed.getMessage();
			// A refused transfer will not be installed, so its staged bytes are not kept: a retry of the same revision
			// needs an empty staging directory, and nothing else deletes this one.
			transfer.discard();
			return false;
		}
	}

	/** Refuse this transfer for a reason the install did not produce, such as a launch that ran out of time. */
	public synchronized void refuse(String why) {
		status = Status.REFUSED;
		reason = why;
		// A refused transfer will not be installed, so its staged bytes are not kept on disk for nothing.
		if (transfer != null) transfer.discard();
	}

	/** Forget everything, which is what a disconnect does. */
	public synchronized void clear() {
		if (transfer != null) transfer.discard();
		wire = null;
		transfer = null;
		status = Status.NONE;
		reason = null;
	}

	/**
	 * Record which world this install put in the level directory, so the next session can tell that the chunk state it
	 * finds there is this world's. The child's own server never builds a world manifest, so it writes no identity of
	 * its own: without this record a rejoin would find an unidentifiable directory and keep nothing, which is the one
	 * case the carry exists for.
	 */
	private void recordWorld(Path levelDirectory) {
		SyncPackets.WorldManifest offered = wire;
		if (offered == null) return;
		Path record = levelDirectory.resolve(IdentityStore.WORLD_FILE);
		try {
			if (Files.exists(record, LinkOption.NOFOLLOW_LINKS)) return;
			Files.writeString(record, offered.worldUuid().toString(), StandardCharsets.UTF_8);
		} catch (IOException unwritable) {
			// A world without its record keeps nothing on a later replace, which is the safe direction: no chunk of
			// another world is ever carried into this one.
		}
	}

	/** The world the level directory names in its record, or {@code absent} when it names none. */
	private static String recordedWorld(Path levelDirectory) {
		Path record = levelDirectory.resolve(IdentityStore.WORLD_FILE);
		try {
			if (!Files.isRegularFile(record, LinkOption.NOFOLLOW_LINKS)) return "absent";
			return Files.readString(record, StandardCharsets.UTF_8).trim();
		} catch (IOException unreadable) {
			return "unreadable";
		}
	}

	/** The world this transfer carries, or {@code none} when no manifest has arrived. */
	private String offeredWorld() {
		SyncPackets.WorldManifest offered = wire;
		return offered == null ? "none" : offered.worldUuid().toString();
	}

	/**
	 * Whether the level directory at this path already holds this transfer's world, by the identity record the install
	 * writes into it. A directory without one was never installed as this world here, so nothing in it is kept.
	 */
	private boolean carriesThisWorld(Path levelDirectory) {
		SyncPackets.WorldManifest offered = wire;
		if (offered == null) return false;
		Path record = levelDirectory.resolve(IdentityStore.WORLD_FILE);
		try {
			if (!Files.isRegularFile(record, LinkOption.NOFOLLOW_LINKS)) return false;
			return UUID.fromString(Files.readString(record, StandardCharsets.UTF_8).trim()).equals(offered.worldUuid());
		} catch (IOException | IllegalArgumentException unreadable) {
			// An unreadable or malformed record names no world, and an unidentified directory is never kept.
			return false;
		}
	}

	private static String revisionName(byte[] revision) {
		StringBuilder name = new StringBuilder(revision.length * 2);
		for (byte value : revision) {
			name.append(String.format("%02x", value));
		}
		return name.toString();
	}
}
