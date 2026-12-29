package gladiatorsarius.coworld.client;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.SyncFailure;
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
	public SyncPackets.WorldManifest manifest() {
		return wire;
	}

	public Status status() {
		return status;
	}

	/** The same status as the launch gate reads it. */
	public gladiatorsarius.coworld.common.sync.ClientTransferStatus gateStatus() {
		return switch (status) {
			case NONE -> gladiatorsarius.coworld.common.sync.ClientTransferStatus.NONE;
			case RECEIVING -> gladiatorsarius.coworld.common.sync.ClientTransferStatus.RECEIVING;
			case INSTALLED -> gladiatorsarius.coworld.common.sync.ClientTransferStatus.INSTALLED;
			case REFUSED -> gladiatorsarius.coworld.common.sync.ClientTransferStatus.REFUSED;
		};
	}

	/** Why the transfer was refused, or null. */
	public String reason() {
		return reason;
	}

	/**
	 * Take the manifest the server offered, opening a transfer for its revision.
	 *
	 * @throws IOException when the staging directory cannot be created
	 * @throws SyncFailure when the manifest cannot be read as a captured one
	 */
	public void onManifest(SyncPackets.WorldManifest manifest) throws IOException, SyncFailure {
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

	/** The entry indexes this client already holds in {@code levelDirectory}, for its answer to the manifest. */
	public int[] haveList(Path levelDirectory) {
		if (transfer == null) return new int[0];
		return transfer.haveList(levelDirectory);
	}

	/** Record what the answer said this client holds, so those entries are neither asked for nor waited on. */
	public void reuse(int[] held) {
		if (transfer == null) return;
		transfer.reuse(held);
	}

	/** The entry indexes this client holds now: what it already had plus what has arrived since. */
	public int[] haveNow() {
		return transfer == null ? new int[0] : transfer.haveNow();
	}

	/** The entry indexes still missing, ascending. */
	public int[] missing() {
		return transfer == null ? new int[0] : transfer.missing();
	}

	/**
	 * Take one part of the offered revision.
	 *
	 * @return whether the part belonged to this transfer and was written
	 * @throws IOException when the part cannot be written
	 * @throws SyncFailure when the part does not belong where it says it does
	 */
	public boolean onPart(SyncPackets.SyncWorldPart part) throws IOException, SyncFailure {
		Objects.requireNonNull(part, "part");
		if (wire == null || status != Status.RECEIVING) return false;
		if (!Arrays.equals(wire.revisionId(), part.revisionId())) return false;
		transfer.accept(part.entryIndex(), part.offset(), part.data());
		return true;
	}

	/** Whether every entry's bytes are here. Being complete is not the same as verified. */
	public boolean complete() {
		return transfer != null && transfer.complete();
	}

	/**
	 * Install into the level directory the child will run, which is what makes the launch allowed.
	 *
	 * @return whether the world is now installed
	 */
	public boolean installInto(Path levelDirectory) {
		Objects.requireNonNull(levelDirectory, "level directory");
		if (transfer == null) return false;
		try {
			transfer.install(levelDirectory);
			status = Status.INSTALLED;
			return true;
		} catch (IOException | SyncFailure failed) {
			status = Status.REFUSED;
			reason = failed.getMessage();
			return false;
		}
	}

	/** Refuse this transfer for a reason the install did not produce, such as a launch that ran out of time. */
	public void refuse(String why) {
		status = Status.REFUSED;
		reason = why;
		// A refused transfer will not be installed, so its staged bytes are not kept on disk for nothing.
		if (transfer != null) transfer.discard();
	}

	/** Forget everything, which is what a disconnect does. */
	public void clear() {
		if (transfer != null) transfer.discard();
		wire = null;
		transfer = null;
		status = Status.NONE;
		reason = null;
	}

	private static String revisionName(byte[] revision) {
		StringBuilder name = new StringBuilder(revision.length * 2);
		for (byte value : revision) {
			name.append(String.format("%02x", value));
		}
		return name.toString();
	}
}
