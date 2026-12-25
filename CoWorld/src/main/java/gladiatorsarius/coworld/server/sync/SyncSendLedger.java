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
	private long totalLength;

	void totalLength(long length) {
		totalLength = length;
	}

	/** Counts a part the tick has just handed to the connection. */
	void sent(SyncFilePart part) {
		sentBytes += part.length();
	}

	/** Only bytes already handed to the connection count, including the final part. */
	boolean lastPartSent() {
		return totalLength > 0 && sentBytes == totalLength;
	}

	long sentBytes() {
		return sentBytes;
	}

	Decision decide(SyncAdmissionResult result) {
		if (result.accepted() && !lastPartSent()) {
			return Decision.ABORT_PROTOCOL_VIOLATION;
		}
		return Decision.APPLY;
	}

	/** Parts may never exceed the bucket's one-second capacity, or a packet could never be paid for. */
	static int maxPartBytes(long syncSpeedLimit) {
		if (syncSpeedLimit <= 0) {
			return SyncPackets.MAX_PART_BYTES;
		}
		return (int) Math.max(0, Math.min((long) SyncPackets.MAX_PART_BYTES,
			syncSpeedLimit - SyncPackets.PART_HEADER_BYTES));
	}
}
