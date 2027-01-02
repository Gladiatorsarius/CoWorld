package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.function.BooleanSupplier;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

/**
 * Client side of execution-file admission: verifies one session-bound revision into staging and
 * publishes it atomically only when every declared file matches. Nothing is executed or loaded.
 */
public final class ClientSyncReceiver {
	private final CachePublisher publisher;
	private final SyncAllowance allowance;
	private SyncManifest manifest;
	private int[] order;
	private int nextEntry;
	private long nextOffset;
	private long reservedBytes;
	private FileChannel channel;

	public ClientSyncReceiver(CachePublisher publisher, SyncAllowance allowance) {
		this.publisher = publisher;
		this.allowance = allowance;
	}

	public void onManifest(SyncManifest incoming) throws IOException, SyncFailure {
		if (manifest != null) {
			throw SyncFailure.protocolViolation("duplicate sync manifest");
		}
		long total = incoming.runtimeArtifact().storedLength();
		for (ManifestEntry entry : incoming.manifest()) {
			total = Math.addExact(total, entry.storedLength());
		}
		allowance.reserve(total);
		reservedBytes = total;
		try {
			publisher.beginRevision(incoming.revisionId());
		} catch (IOException | SyncFailure exception) {
			allowance.release(total);
			reservedBytes = 0;
			throw exception;
		}
		manifest = incoming;
		order = ExecutionRoot.transferOrder(incoming.manifest());
		nextEntry = 0;
		nextOffset = 0;
		// No call to advanceEmptyEntries here: transfer order puts the runtime artifact first, the protocol refuses a
		// zero-length artifact, so the first entry in order is never empty and the loop could not advance. It runs
		// after each completed entry, which is where an empty entry can actually come up.
	}

	public void onPart(SyncFilePart part) throws IOException, SyncFailure {
		if (manifest == null) {
			throw SyncFailure.protocolViolation("sync part before manifest");
		}
		if (!part.sessionId().equals(manifest.sessionId())
			|| !Arrays.equals(part.revisionId(), manifest.revisionId())) {
			throw SyncFailure.protocolViolation("sync part does not match the admitted revision");
		}
		if (nextEntry == order.length || part.entryIndex() != order[nextEntry] || part.offset() != nextOffset) {
			throw SyncFailure.protocolViolation("sync part is out of order");
		}
		long expected = lengthOf(part.entryIndex());
		if (part.totalLength() != expected) {
			throw SyncFailure.protocolViolation("sync part declares the wrong length");
		}
		write(part);
		nextOffset += part.data().length;
		if (nextOffset == expected) {
			verify(part.entryIndex());
			closeChannel();
			nextEntry++;
			nextOffset = 0;
			advanceEmptyEntries();
		}
	}

	public Path finish() throws IOException, SyncFailure {
		return finishIf(() -> true);
	}

	Path finishIf(BooleanSupplier claimPublication) throws IOException, SyncFailure {
		if (manifest == null) {
			throw SyncFailure.protocolViolation("no admitted revision");
		}
		if (nextEntry != order.length) {
			throw SyncFailure.protocolViolation("revision is incomplete");
		}
		Path published = publisher.publishIf(manifest.revisionId(), manifest.manifest(),
			manifest.runtimeArtifact(), claimPublication);
		if (published != null) {
			allowance.commit(reservedBytes);
			reservedBytes = 0;
		}
		return published;
	}

	public void abort() throws IOException {
		closeChannel();
		if (manifest != null) {
			publisher.discard(manifest.revisionId());
			allowance.release(reservedBytes);
			reservedBytes = 0;
			manifest = null;
		}
	}

	public boolean isComplete() {
		return manifest != null && nextEntry == order.length;
	}

	public SyncManifest manifest() {
		return manifest;
	}

	private void advanceEmptyEntries() throws IOException, SyncFailure {
		while (nextEntry < order.length && lengthOf(order[nextEntry]) == 0) {
			Path path = pathOf(order[nextEntry]);
			Files.createDirectories(path.getParent());
			Files.write(path, new byte[0], StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
			verify(order[nextEntry]);
			nextEntry++;
			nextOffset = 0;
		}
	}

	private long lengthOf(int entryIndex) {
		if (entryIndex < manifest.manifest().size()) {
			return manifest.manifest().get(entryIndex).storedLength();
		}
		return manifest.runtimeArtifact().storedLength();
	}

	private void write(SyncFilePart part) throws IOException, SyncFailure {
		Path path = pathOf(part.entryIndex());
		Files.createDirectories(path.getParent());
		if (channel == null) {
			channel = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
		}
		channel.position(part.offset());
		ByteBuffer buffer = ByteBuffer.wrap(part.data());
		while (buffer.hasRemaining()) {
			channel.write(buffer);
		}
	}

	private void verify(int entryIndex) throws IOException, SyncFailure {
		Path path = pathOf(entryIndex);
		byte[] expected = entryIndex < manifest.manifest().size()
			? manifest.manifest().get(entryIndex).sha256()
			: manifest.runtimeArtifact().sha256();
		long expectedLength = lengthOf(entryIndex);
		if (Files.size(path) != expectedLength || !MessageDigest.isEqual(CachePublisher.digest(path), expected)) {
			throw SyncFailure.hashMismatch("staged file does not match the manifest");
		}
	}

	private Path pathOf(int entryIndex) throws SyncFailure {
		if (entryIndex < manifest.manifest().size()) {
			return publisher.entryPath(manifest.revisionId(), manifest.manifest().get(entryIndex));
		}
		RuntimeArtifact artifact = manifest.runtimeArtifact();
		return publisher.artifactPath(manifest.revisionId(), artifact);
	}

	private void closeChannel() throws IOException {
		if (channel != null) {
			channel.close();
			channel = null;
		}
	}
}
