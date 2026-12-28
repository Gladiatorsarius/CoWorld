package gladiatorsarius.coworld.common.protocol;

public final class ProtocolVersion {
	public static final int V1 = 1;
	/** A transfer unit names the entity groups it carries, and a group's state travels as its own payload. */
	public static final int V2 = 2;
	public static final int CURRENT = V2;
	public static final String V1_SCHEMA_ID = "coworld-v1";
	/**
	 * The version of the {@code coworld-v1} schema this build writes. It moves when a chunk's canonical bytes or their
	 * interpretation change: entity groups now travel in their own payload and are left out of a chunk's entity list.
	 */
	public static final int V1_SCHEMA_VERSION = 2;

	private ProtocolVersion() {
	}

	/**
	 * Whether this build speaks a peer's protocol. V1 peers are still accepted because a chunk-only session is
	 * unchanged by V2; a group transfer is only ever offered to a peer that announced V2.
	 */
	public static boolean isSupported(int protocolVersion) {
		return protocolVersion == V1 || protocolVersion == V2;
	}
}
