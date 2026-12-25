package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.util.Arrays;
import java.util.UUID;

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
	public enum Phase {
		AWAITING_MANIFEST,
		SENDING,
		ADMITTED,
		ABORTED
	}

	public interface PartSource {
		byte[] read(SyncManifest manifest, int entryIndex, long offset, int length)
			throws IOException, SyncFailure;
	}

	private final UUID sessionId;
	private final PartSource source;
	private final TokenBucket bucket;
	private volatile Phase phase = Phase.AWAITING_MANIFEST;
	private SyncManifest manifest;
	private int entryIndex;
	private long offset;

	public SyncAdmission(UUID sessionId, PartSource source, TokenBucket bucket) {
		if (sessionId == null || source == null || bucket == null) {
			throw new IllegalArgumentException("invalid admission");
		}
		this.sessionId = sessionId;
		this.source = source;
		this.bucket = bucket;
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
		entryIndex = 0;
		offset = 0;
		phase = Phase.SENDING;
	}

	public SyncFilePart nextPart() throws IOException, SyncFailure {
		if (phase != Phase.SENDING) {
			return null;
		}
		int count = manifest.manifest().size() + 1;
		while (entryIndex < count) {
			long total = lengthOf(entryIndex);
			long remaining = total - offset;
			if (remaining == 0) {
				entryIndex++;
				offset = 0;
				continue;
			}
			int want = (int) Math.min(remaining, (long) SyncPackets.MAX_PART_BYTES);
			int granted = bucket.take(want);
			if (granted <= 0) {
				return null;
			}
			byte[] data = source.read(manifest, entryIndex, offset, granted);
			if (data.length != granted) {
				throw SyncFailure.revisionChanged("source returned a short part");
			}
			SyncFilePart part = new SyncFilePart(sessionId, manifest.revisionId(), entryIndex, offset, total, data);
			offset += data.length;
			if (offset == total) {
				entryIndex++;
				offset = 0;
			}
			return part;
		}
		return null;
	}

	public boolean sendingComplete() {
		return phase == Phase.SENDING && manifest != null && entryIndex >= manifest.manifest().size() + 1;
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
	}

	private long lengthOf(int index) {
		if (index < manifest.manifest().size()) {
			return manifest.manifest().get(index).storedLength();
		}
		return manifest.runtimeArtifact().storedLength();
	}
}
