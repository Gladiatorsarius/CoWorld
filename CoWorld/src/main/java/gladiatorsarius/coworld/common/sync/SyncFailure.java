package gladiatorsarius.coworld.common.sync;

import gladiatorsarius.coworld.common.protocol.SyncPackets;

/** A fail-closed sync admission failure carrying the wire reason reported to the other side. */
public final class SyncFailure extends Exception {
	private final int reason;

	private SyncFailure(int reason, String message, Throwable cause) {
		super(message, cause);
		this.reason = reason;
	}

	public static SyncFailure unsupported(String message) {
		return new SyncFailure(SyncPackets.REJECT_UNSUPPORTED, message, null);
	}

	public static SyncFailure unsupported(String message, Throwable cause) {
		return new SyncFailure(SyncPackets.REJECT_UNSUPPORTED, message, cause);
	}

	public static SyncFailure revisionChanged(String message) {
		return new SyncFailure(SyncPackets.REJECT_REVISION_CHANGED, message, null);
	}

	public static SyncFailure protocolViolation(String message) {
		return new SyncFailure(SyncPackets.REJECT_PROTOCOL_VIOLATION, message, null);
	}

	public static SyncFailure insufficientAllowance(String message) {
		return new SyncFailure(SyncPackets.REJECT_INSUFFICIENT_ALLOWANCE, message, null);
	}

	public static SyncFailure writeFailure(String message, Throwable cause) {
		return new SyncFailure(SyncPackets.REJECT_WRITE_FAILURE, message, cause);
	}

	public static SyncFailure hashMismatch(String message) {
		return new SyncFailure(SyncPackets.REJECT_HASH_MISMATCH, message, null);
	}

	public int reason() {
		return reason;
	}
}
