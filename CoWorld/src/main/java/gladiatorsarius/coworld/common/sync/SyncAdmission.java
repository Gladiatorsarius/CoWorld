package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

/**
 * Server side admission state for one accepted session. It only ever describes and sends the
 * execution-file revision: it never starts a sub-server, transfers world or player data, or grants
 * chunk ownership.
 */
public final class SyncAdmission {
	/** Maximum time without progress, whether waiting on preparation, an offer or file data. */
	public static final long IDLE_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(120);

	public enum Phase {
		AWAITING_MANIFEST,
		SENDING,
		ADMITTED,
		ABORTED
	}

	public interface PartSource {
		/** Releases any resource a source holds for an entry, called when the session ends. */
		default void close() {
		}

		byte[] read(SyncManifest manifest, int entryIndex, long offset, int length)
			throws IOException, SyncFailure;
	}

	private final UUID sessionId;
	private final PartSource source;
	private final int maxPartBytes;
	private volatile Phase phase = Phase.AWAITING_MANIFEST;
	private SyncManifest manifest;
	private int ordinal;
	private int[] order;
	private long offset;

	public SyncAdmission(UUID sessionId, PartSource source) {
		this(sessionId, source, SyncPackets.MAX_PART_BYTES);
	}

	public SyncAdmission(UUID sessionId, PartSource source, int maxPartBytes) {
		if (sessionId == null || source == null || maxPartBytes < 1
			|| maxPartBytes > SyncPackets.MAX_PART_BYTES) {
			throw new IllegalArgumentException("invalid admission");
		}
		this.sessionId = sessionId;
		this.source = source;
		this.maxPartBytes = maxPartBytes;
	}

	public UUID sessionId() {
		return sessionId;
	}

	public Phase phase() {
		return phase;
	}

	public SyncManifest manifest() {
		return manifest;
	}

	public void begin(SyncManifest incoming) throws SyncFailure {
		if (phase != Phase.AWAITING_MANIFEST) {
			throw SyncFailure.protocolViolation("sync manifest already admitted for this session");
		}
		if (!sessionId.equals(incoming.sessionId())) {
			throw SyncFailure.protocolViolation("sync manifest belongs to another session");
		}
		manifest = incoming;
		order = ExecutionRoot.transferOrder(incoming.manifest());
		ordinal = 0;
		offset = 0;
		phase = Phase.SENDING;
	}

	public SyncFilePart nextPart() throws IOException, SyncFailure {
		if (phase != Phase.SENDING) {
			return null;
		}
		if (ordinal == order.length) {
			return null;
		}
		int entryIndex = order[ordinal];
		long total = lengthOf(entryIndex);
		int want = (int) Math.min(total - offset, (long) maxPartBytes);
		byte[] data = source.read(manifest, entryIndex, offset, want);
		if (data.length != want) {
			throw SyncFailure.revisionChanged("source returned a short part");
		}
		SyncFilePart part = new SyncFilePart(sessionId, manifest.revisionId(), entryIndex, offset, total, data);
		offset += data.length;
		if (offset == total) {
			ordinal++;
			offset = 0;
			while (ordinal < order.length && lengthOf(order[ordinal]) == 0) {
				ordinal++;
			}
			if (ordinal == order.length) {
				source.close();
			}
		}
		return part;
	}

	public boolean sendingComplete() {
		return phase == Phase.SENDING && ordinal == order.length;
	}

	public void onResult(SyncAdmissionResult result) throws SyncFailure {
		if (manifest == null || !result.sessionId().equals(sessionId)
			|| !Arrays.equals(result.revisionId(), manifest.revisionId())) {
			throw SyncFailure.protocolViolation("sync admission result does not match the session");
		}
		if (result.accepted() && !sendingComplete()) {
			throw SyncFailure.protocolViolation("sync admission accepted before the revision was sent");
		}
		phase = result.accepted() ? Phase.ADMITTED : Phase.ABORTED;
	}

	public void abort() {
		if (phase != Phase.ADMITTED) {
			phase = Phase.ABORTED;
		}
		source.close();
	}

	private long lengthOf(int index) {
		if (index < manifest.manifest().size()) {
			return manifest.manifest().get(index).storedLength();
		}
		return manifest.runtimeArtifact().storedLength();
	}
}
