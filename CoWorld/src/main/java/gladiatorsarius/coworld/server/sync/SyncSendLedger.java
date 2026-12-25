package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;

/**
 * Tracks what a session has actually put on the wire and decides what a client result may do. It is
 * the tick's own account of the final extent, so a premature acceptance can never be buffered and
 * promoted to success later, and a decline is applied the moment it arrives.
 */
final class SyncSendLedger {
	/** What the coordinator does with a result that just arrived. */
	enum Decision {
		APPLY,
		ABORT_PROTOCOL_VIOLATION
	}

	private long sentBytes;
	private long artifactLength;
	private boolean lastPartSent;

	void artifactLength(long length) {
		artifactLength = length;
	}

	/** Counts a part the tick has just handed to the connection. */
	void sent(SyncFilePart part) {
		sentBytes += part.length();
	}

	/**
	 * The last part counts as sent only once production has finished, nothing is queued and the
	 * bytes on the wire cover the artifact the manifest promised.
	 */
	boolean updateLastPartSent(boolean producerDone, boolean outboundEmpty) {
		lastPartSent = producerDone && outboundEmpty && sentBytes >= artifactLength;
		return lastPartSent;
	}

	boolean lastPartSent() {
		return lastPartSent;
	}

	long sentBytes() {
		return sentBytes;
	}

	Decision decide(SyncAdmissionResult result) {
		if (result.accepted() && !lastPartSent) {
			return Decision.ABORT_PROTOCOL_VIOLATION;
		}
		return Decision.APPLY;
	}

	/** Parts may never exceed the bucket's one-second capacity, or a packet could never be paid for. */
	static int maxPartBytes(long syncSpeedLimit) {
		if (syncSpeedLimit <= 0) {
			return SyncPackets.MAX_PART_BYTES;
		}
		return (int) Math.max(1, Math.min((long) SyncPackets.MAX_PART_BYTES, syncSpeedLimit));
	}
}
